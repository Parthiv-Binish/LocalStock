# Privacy and data handling

LocalStock is intended to keep shop data on the Android device.

## Required privacy properties

- No backend, cloud database, mandatory account, analytics upload, advertising SDK, or telemetry.
- No internet permission unless a separately approved feature genuinely requires it.
- Product, customer, sale, and invoice information stays in app-private local storage by default.
- Do not write customer details, invoice contents, or payment data to logs.
- Ask for camera permission only when the user opens barcode scanning.
- Use Android Storage Access Framework for user-directed backup import/export and PDF sharing.
- Validate imported backup archives and reject unexpected paths or oversized/corrupt data.

## Backup warning

Automatic app-private backups are not a substitute for an exported backup. They can be lost when the app is uninstalled, app data is cleared, or the device is lost. Shop owners should periodically export a full backup to a safe location they control.

## Payment handling

The app may record a payment method and amount for bookkeeping. It must not collect card numbers, UPI PINs, passwords, or payment credentials, and must not claim that recording a payment is the same as processing it.

## Tax configuration

GST registration status and applicable tax rates depend on the business. LocalStock must make tax settings configurable and clearly indicate that the business owner is responsible for verifying applicable tax and invoice rules.
