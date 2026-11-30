# Product requirements

## Scope

Build a single-device retail inventory and billing app that works without an account, server, or internet connection. No product lookup service or analytics upload is permitted by default.

## Inventory

- Create, view, edit, search, filter, archive, and restore products.
- Required: product name, unique SKU, unit, selling price.
- Optional: barcode, brand, category, purchase price, MRP, tax rate/category, description, image, reorder threshold.
- Validate nonblank names, unique SKU/barcode, nonnegative prices and stock, sensible units, and valid tax rates.
- Products referenced by sales must be archived rather than hard-deleted.
- All stock corrections require a reason and create an audit movement.
- Negative stock must be prevented by default; if configurable, the policy must be explicit.

## Barcode discovery

- Support common retail formats: EAN-13, EAN-8, UPC-A, UPC-E, Code 128, Code 39, ITF, and QR where useful.
- Search local inventory first.
- If no product matches, open a new-product form with the scanned code prefilled.
- Provide manual barcode/SKU entry as a camera fallback.
- Handle camera permission denial, torch, duplicate frame detections, lifecycle cleanup, and analyzer frame closure.
- A barcode is an identifier only; it does not determine shop price, tax, or available quantity.
- Do not add network-based product lookup without explicit product-owner approval.

## Billing

- Search or scan products into a cart.
- Edit quantities, remove lines, apply permitted discounts, and show tax and totals clearly.
- Validate available stock before checkout.
- Record cash, UPI, or card as payment labels only; do not initiate or claim to process payments.
- Generate unique invoice numbers and preserve invoice line snapshots.
- Commit sale, line items, payments, and stock movements atomically.
- Prevent rapid double submission.
- Support invoice preview, PDF generation, reprint/share, and auditable void/refund handling.

## Reports and exports

- Current stock, low stock, out-of-stock, stock movements, and stock valuation.
- Sales by date, product, and recorded payment method.
- Discounts and tax summaries.
- Profit estimate only where cost data exists and returns/voids are accounted for.
- CSV exports must be UTF-8 and correctly escape commas, quotes, and newlines.

## Backups

- Automatic rolling app-private backups with visible last-success status.
- Manual full backup export/import through Android Storage Access Framework.
- Full backup includes database, metadata, schema/app versions, timestamp, and checksum.
- Restore validates archive contents and checksum, rejects path traversal, backs up current data first, validates database integrity, and rolls back on failure.
- Never describe a product CSV export as a full database backup.

## Settings

- Shop profile and invoice identity.
- INR default currency.
- Optional GST configuration; do not assume every shop is GST-registered.
- Invoice paper size options (A4 and 80 mm receipt where implemented).
- Low-stock threshold and negative-stock policy.
- Backup/restore and data export.
