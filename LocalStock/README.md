# LocalStock — Android starter

Offline-first Android inventory and billing starter. No backend, no login, and no network permission.

## Included in this starter
- Room/SQLite local product database
- Product creation with optional barcode
- Internal SKU generation
- Camera barcode scanning with ML Kit + CameraX
- Local inventory search
- Basic POS cart and checkout
- Stock deduction during checkout
- Product CSV export to Downloads

## Build
1. Install Android Studio (latest stable) and Android SDK 35.
2. Open this folder in Android Studio.
3. Use JDK 17.
4. Allow Gradle sync.
5. Run on an Android device (camera permission required for scanning).

## Current MVP limitations
- Barcode scanning reads the code and opens the product form. It does not fetch online product data.
- CSV export currently exports products only; complete database backup/restore (including sales and invoices) is planned next.
- GST configuration, discounts, customer records, invoice PDF, sales detail, stock adjustment/editing, and restore flow are not implemented yet.
- This is source code, not a prebuilt APK. Build the APK from Android Studio.

## Data safety
Room stores data in the app's private local database. Android app uninstall/data clear can remove it. Export backups regularly. Android Auto Backup is disabled in this starter to keep data handling explicit.
