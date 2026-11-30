# LocalStock

Offline-first Android inventory and point-of-sale application for small retail shops.

## Product principles
- Shop data stays in the app's local SQLite database (Room).
- No backend, cloud database, account login, online product lookup or network permission.
- Barcode scanning is performed on-device using CameraX and ML Kit.
- Prices in transaction snapshots are stored as integer paise.
- A barcode identifies a product; it does not determine its price, stock or tax.

## Technology
- Kotlin, Jetpack Compose and Material 3
- Room / SQLite with explicit schema migrations
- CameraX + ML Kit barcode scanning
- Kotlin coroutines and Flow
- Android Storage Access Framework for user-selected backup and PDF destinations
- Android PdfDocument for invoice output

## Current implementation
- Product creation with SKU, optional barcode, brand, category, unit, purchase/selling price, MRP, opening stock, low-stock threshold, GST rate and description
- Inventory search and low-stock indication
- Product detail editing, archive (not destructive delete), and stock adjustment with movement audit
- Barcode scanning; existing local barcode is detected before opening the new-product form
- POS cart with stock checks, optional customer details, discount, configurable tax percentage and inclusive/exclusive tax mode
- Transactional checkout: invoice, line snapshots, payment record, legacy sales summary, stock deduction and movement entries commit together
- Invoice history, A4 and 80mm receipt PDF export, and audited void operation that restores stock
- Sales summaries by today / 7-day / 30-day period, payment method and top products
- Business profile, invoice prefix, default GST, tax mode and low-stock settings
- Daily app-private rolling database backups (last seven snapshots), plus full database ZIP export and restore with archive validation, SHA-256 verification, SQLite integrity check and a retained pre-restore safety copy
- Product CSV export
- Unit tests for currency conversion and tax rounding

## Build from the cloud
The repository includes `.github/workflows/android-build.yml`. Pushes to development branches run:
- JDK 17 and Android SDK setup
- Gradle debug APK build
- Unit tests and Android lint
- Debug APK artifact upload (14-day retention)

Open the repository's Actions tab to inspect the latest run and download the artifact when the workflow succeeds. The debug APK is suitable for device testing; a production release requires a deliberate signing-key setup and release validation.

## Local build
- JDK 17
- Android SDK 35
- Gradle 8.9
- Open the `LocalStock` directory in Android Studio and run the app.

## Backup and privacy
All shop records are stored locally. No INTERNET permission is declared. The full backup file contains the database and is not password-encrypted; store it in a trusted location. Export a backup before changing phones or reinstalling. App-private local storage alone does not protect against device loss or uninstall.

## Important limitations before production use
- No card/UPI payment processing is performed; payment method is only recorded after the shop receives payment separately.
- GST values are configurable, but the app does not determine tax eligibility, registration, HSN/SAC classification or legal invoice requirements. Verify these with a qualified accountant.
- Full refunds are not processed through payment providers. Voiding a sale records the action and restores stock; the operator must handle any money refund separately.
- Automatic rolling backups are app-private and cannot protect against device loss, factory reset or uninstall; use manual full backup export to another location.
- Product CSV is an export only, not a full restore format.
- PDF layout and receipt-width output need device/printer testing before production.
- UI automation, Room migration tests, backup/restore instrumentation tests, accessibility checks, real-device camera tests and end-to-end retail acceptance testing remain required.
- This development branch must pass its cloud build and be reviewed before merging to `main`.

## Development
Work on a feature branch. Do not commit signing keys, keystores, real customer data or production database backups to Git.