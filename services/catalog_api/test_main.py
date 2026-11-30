from fastapi.testclient import TestClient
import main

client = TestClient(main.app)

def test_health():
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "ok"

def test_rejects_non_numeric_barcode():
    response = client.get("/v1/lookup", params={"barcode": "ABC12345"})
    assert response.status_code == 422

def test_rejects_wrong_length():
    response = client.get("/v1/lookup", params={"barcode": "1234567"})
    assert response.status_code == 422

def test_facts_normalization():
    result = main.facts_product({
        "status": 1,
        "product": {
            "product_name": "Test Item",
            "brands": "Brand A, Brand B",
            "categories": "Food, Snacks",
            "quantity": "100 g",
            "image_front_url": "https://images.example/item.jpg"
        }
    }, "Test Catalogue")
    assert result["name"] == "Test Item"
    assert result["brand"] == "Brand A"
    assert result["image_url"].startswith("https://")

def test_facts_rejects_empty_product():
    assert main.facts_product({"status": 1, "product": {}}, "Test") is None
