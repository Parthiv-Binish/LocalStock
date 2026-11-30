"""LocalStock public product-catalogue aggregator.

Only public product metadata is returned. Never use catalogue data for price,
tax, stock or accounting decisions. No shop/customer data is accepted or stored.
"""
from __future__ import annotations
import asyncio
import os
import re
import time
from collections import defaultdict, deque
from typing import Any

import httpx
from fastapi import FastAPI, HTTPException, Request, Query
from fastapi.responses import JSONResponse
from fastapi.middleware.trustedhost import TrustedHostMiddleware
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

APP_VERSION = "1.0.0"
BARCODE_RE = re.compile(r"^[0-9]{8,14}$")
CACHE_TTL = int(os.getenv("CACHE_TTL_SECONDS", "21600"))
RATE_LIMIT = int(os.getenv("RATE_LIMIT_PER_MINUTE", "15"))
MAX_CACHE = 1000
USER_AGENT = "LocalStock/1.0 (barcode metadata lookup)"
cache: dict[str, tuple[float, dict[str, Any] | None]] = {}
requests_by_ip: dict[str, deque[float]] = defaultdict(deque)
semaphore = asyncio.Semaphore(8)

app = FastAPI(title="LocalStock Catalogue API", version=APP_VERSION, docs_url=None, redoc_url=None)
# Restrict browser access to Vercel deployments and local Vite development.
app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:5173", "http://127.0.0.1:5173"],
    allow_origin_regex=r"https://[a-zA-Z0-9-]+(?:-[a-zA-Z0-9-]+)*\.vercel\.app",
    allow_methods=["GET"],
    allow_headers=["Accept", "Content-Type"],
)
allowed_hosts = os.getenv("ALLOWED_HOSTS", "").strip()
if allowed_hosts:
    app.add_middleware(TrustedHostMiddleware, allowed_hosts=[h.strip() for h in allowed_hosts.split(",") if h.strip()])

@app.middleware("http")
async def security_headers_and_limits(request: Request, call_next):
    now = time.monotonic()
    client_ip = request.client.host if request.client else "unknown"
    bucket = requests_by_ip[client_ip]
    while bucket and now - bucket[0] > 60:
        bucket.popleft()
    if request.url.path == "/v1/lookup" and len(bucket) >= RATE_LIMIT:
        return JSONResponse(status_code=429, content={"detail": "Lookup limit reached. Wait a minute and try again."})
    if request.url.path == "/v1/lookup":
        bucket.append(now)
    response = await call_next(request)
    response.headers["X-Content-Type-Options"] = "nosniff"
    response.headers["X-Frame-Options"] = "DENY"
    response.headers["Referrer-Policy"] = "no-referrer"
    response.headers["Cache-Control"] = "no-store"
    response.headers["Content-Security-Policy"] = "default-src 'none'; frame-ancestors 'none'"
    return response

class LookupResponse(BaseModel):
    found: bool
    barcode: str
    name: str | None = None
    brand: str | None = None
    category: str | None = None
    quantity: str | None = None
    image_url: str | None = None
    source: str | None = None
    confidence: str | None = None
    checked_sources: list[str] = Field(default_factory=list)

def clean(value: Any, limit: int = 180) -> str | None:
    if not isinstance(value, (str, int, float)):
        return None
    result = " ".join(str(value).strip().split())
    return result[:limit] or None

async def get_json(client: httpx.AsyncClient, url: str, params: dict[str, str] | None = None) -> dict[str, Any] | None:
    try:
        response = await client.get(url, params=params, headers={"User-Agent": USER_AGENT, "Accept": "application/json"})
        if response.status_code == 200:
            data = response.json()
            return data if isinstance(data, dict) else None
    except (httpx.HTTPError, ValueError):
        return None
    return None

def facts_product(data: dict[str, Any], source: str) -> dict[str, Any] | None:
    if data.get("status") != 1 or not isinstance(data.get("product"), dict):
        return None
    p = data["product"]
    name = clean(p.get("product_name") or p.get("product_name_en"))
    if not name:
        return None
    image = clean(p.get("image_front_url"), 500)
    if image and not image.startswith("https://"):
        image = None
    return {
        "name": name, "brand": clean(str(p.get("brands") or "").split(",")[0], 100),
        "category": clean(p.get("categories"), 160),
        "quantity": clean(p.get("quantity"), 80),
        "image_url": image, "source": source, "confidence": "catalogue-match"
    }

async def lookup_facts(client: httpx.AsyncClient, barcode: str, host: str, label: str):
    url = f"https://{host}/api/v2/product/{barcode}.json"
    data = await get_json(client, url, {"fields": "code,product_name,product_name_en,brands,categories,quantity,image_front_url"})
    return facts_product(data, label) if data else None

async def lookup_everything_facts(client: httpx.AsyncClient, barcode: str):
    # Universal endpoint redirects to the matching Open Facts database.
    url = f"https://world.openfoodfacts.org/api/v3/product/{barcode}"
    data = await get_json(client, url, {"product_type": "all", "fields": "product_name,product_name_en,brands,categories,quantity,image_front_url"})
    if not data:
        return None
    product = data.get("product") if isinstance(data.get("product"), dict) else None
    return facts_product({"status": 1, "product": product}, "Open Facts (universal)") if product else None

async def lookup_off_text(client: httpx.AsyncClient, query: str):
    data = await get_json(client, "https://world.openfoodfacts.org/cgi/search.pl", {
        "search_terms": query, "search_simple": "1", "action": "process",
        "json": "1", "page_size": "8",
        "fields": "product_name,brands,categories,quantity,image_front_url,code"
    })
    products = data.get("products") if data else None
    if not isinstance(products, list):
        return []
    results = []
    for p in products:
        item = facts_product({"status": 1, "product": p}, "Open Food Facts Search")
        if item:
            item["barcode"] = clean(p.get("code"), 32)
            results.append(item)
    return results

async def lookup_upcitemdb(client: httpx.AsyncClient, barcode: str):
    # Public trial endpoint: small daily quota and numeric UPC/EAN support.
    data = await get_json(client, "https://api.upcitemdb.com/prod/trial/lookup", {"upc": barcode})
    items = data.get("items") if data else None
    if not isinstance(items, list) or not items:
        return None
    p = items[0]
    name = clean(p.get("title"))
    if not name:
        return None
    image = None
    images = p.get("images")
    if isinstance(images, list) and images:
        candidate = clean(images[0], 500)
        image = candidate if candidate and candidate.startswith("https://") else None
    return {
        "name": name, "brand": clean(p.get("brand"), 100),
        "category": clean(p.get("category"), 160),
        "quantity": None, "image_url": image,
        "source": "UPCitemdb Trial", "confidence": "catalogue-match"
    }

@app.get("/health")
async def health():
    return {"status": "ok", "service": "localstock-catalogue", "version": APP_VERSION}

@app.get("/v1/search")
async def search_products(q: str = Query(..., min_length=2, max_length=80)):
    query = " ".join(q.split())
    timeout = httpx.Timeout(6.0, connect=3.0)
    async with semaphore:
        async with httpx.AsyncClient(timeout=timeout, follow_redirects=True) as client:
            results = await lookup_off_text(client, query)
    return {"query": query, "results": results, "source": "Open Food Facts Search"}


@app.get("/v1/lookup", response_model=LookupResponse)
async def lookup(barcode: str = Query(..., min_length=8, max_length=14)):
    code = barcode.strip()
    if not BARCODE_RE.fullmatch(code):
        raise HTTPException(status_code=422, detail="Barcode must contain 8–14 digits.")
    now = time.monotonic()
    if code in cache and now - cache[code][0] < CACHE_TTL:
        cached = cache[code][1]
        if cached is None:
            return LookupResponse(found=False, barcode=code, checked_sources=["cached"])
        return LookupResponse(found=True, barcode=code, checked_sources=["cached"], **cached)

    providers = [
        ("Open Food Facts", "world.openfoodfacts.org"),
        ("Open Products Facts", "world.openproductsfacts.org"),
        ("Open Beauty Facts", "world.openbeautyfacts.org"),
        ("Open Pet Food Facts", "world.openpetfoodfacts.org"),
    ]
    checked: list[str] = []
    result = None
    async with semaphore:
        timeout = httpx.Timeout(4.0, connect=2.5)
        async with httpx.AsyncClient(timeout=timeout, follow_redirects=True) as client:
            # Query independent public catalogues concurrently and follow cross-database redirects.
            jobs = [*(lookup_facts(client, code, host, label) for label, host in providers), lookup_everything_facts(client, code)]
            labels = [label for label, _ in providers] + ["Open Facts (universal)"]
            candidates = await asyncio.gather(*jobs, return_exceptions=True)
            result = next((candidate for candidate in candidates if isinstance(candidate, dict)), None)
            checked = [
                label + (": match" if isinstance(candidate, dict) else ": provider error" if isinstance(candidate, Exception) else ": no match")
                for label, candidate in zip(labels, candidates)
            ]
            if result is None:
                try:
                    result = await lookup_upcitemdb(client, code)
                    checked.append("UPCitemdb Trial: match" if result else "UPCitemdb Trial: no match")
                except Exception:
                    checked.append("UPCitemdb Trial: provider error")
    if len(cache) >= MAX_CACHE:
        oldest = min(cache, key=lambda k: cache[k][0])
        cache.pop(oldest, None)
    cache[code] = (now, result)
    if result is None:
        return LookupResponse(found=False, barcode=code, checked_sources=checked)
    return LookupResponse(found=True, barcode=code, checked_sources=checked, **result)
