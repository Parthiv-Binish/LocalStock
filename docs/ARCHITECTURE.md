# Architecture

## Target architecture

LocalStock is an offline-first, single-device Android application. The Android app is the system of record. There is no application server and no cloud database.

### Layers

- **Presentation:** Jetpack Compose screens, navigation, state holders/ViewModels.
- **Domain:** validated use cases for product maintenance, stock adjustment, checkout, refunds, invoice numbering, and backup/restore.
- **Data:** Room DAOs and repositories backed by SQLite.
- **Platform adapters:** CameraX + on-device ML Kit, Android Storage Access Framework, PDF generation, and Android share sheet.

UI code must not execute SQL directly. Business rules belong in domain/use-case code and must be testable without Android UI.

## Data model target

- Product: stable ID, SKU, optional barcode, name, category, unit, purchase price, selling price, MRP, tax configuration, quantity, reorder threshold, active/archive state, timestamps.
- Sale: immutable invoice identity, invoice date/time, totals, discount, tax totals, status, and optional customer snapshot.
- SaleLineItem: product reference plus immutable name/SKU/unit/price/tax/discount snapshots at sale time.
- Payment: method and amount recorded; no payment gateway processing.
- StockMovement: quantity delta, reason, linked sale/refund where applicable, timestamp.
- Customer: optional contact details, only if the user chooses to store them.
- ShopProfile/Settings: business details, invoice preferences, tax configuration, stock policy, currency.
- InvoiceCounter: transaction-safe numbering state.

Use foreign keys, indexes, and uniqueness constraints. Barcode and SKU uniqueness must be enforced in the database, not only in the UI. Preserve leading zeros in barcode values.

## Financial correctness

Store money as integer minor units (paise) or use an explicitly defined decimal strategy. Never use binary floating point for money. Define and test rounding rules. Persist tax and price snapshots with each invoice so later product edits do not rewrite historical bills.

Checkout must run in a single database transaction: validate cart and stock, create invoice and line snapshots, record payments, write stock movements, and decrement stock. Duplicate submission must not create duplicate invoices. Refunds/voids must be auditable and reverse stock only according to an explicit policy.

## Backup boundaries

App-private automatic backups protect against ordinary data corruption but are lost if the app is uninstalled or app data is cleared. User-initiated SAF export is required for a portable backup. A restore must validate the complete archive and database, create a pre-restore backup, and roll back if replacement fails.
