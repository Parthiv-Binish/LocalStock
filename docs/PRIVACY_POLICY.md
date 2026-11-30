# LocalStock Privacy Policy

**Effective date:** 30 November 2026  
**Product:** LocalStock Android inventory and billing application.

## 1. Data stored on your device
Inventory records, product barcodes, purchase and selling prices, stock movements, invoices, sales, customer details you choose to enter, shop settings and backups are stored in the app's local database and app-private storage. LocalStock does not require an account. The current local Room database is protected by Android app sandboxing but is not yet encrypted with SQLCipher; exported ZIP backups are also not password-encrypted.

## 2. Barcode catalogue lookup
When you request product details for a barcode, LocalStock sends only that barcode to the LocalStock Catalogue API hosted on Render. The API may query Open Food Facts, Open Products Facts, Open Beauty Facts, Open Pet Food Facts and UPCitemdb Trial. These providers receive the barcode and ordinary network metadata such as IP address. Do not send customer details, invoices or shop financial information through this lookup.

Catalogue results may be incomplete or incorrect. You must review product name, brand, category and quantity before saving. Prices, tax, stock and SKU are never inferred from catalogue results.

## 3. Server logs and retention
The catalogue service uses short-lived in-memory caching and basic IP-based rate limiting. It is designed not to persist barcode lookup histories or product/customer records. Render and upstream providers may maintain operational/security logs under their own policies. The service may be unavailable or rate-limited, particularly on free hosting.

## 4. Permissions
Camera permission is used for barcode scanning. Internet access is used only for optional catalogue lookup and related network operations. Core inventory and billing are designed to remain available offline.

## 5. Backups and sharing
Exports and backups may contain business and customer information. Store them securely and share them only with trusted recipients. App-private backups do not protect against device loss or uninstall; export a copy to a secure location.

## 6. Security
Use a device screen lock, keep Android updated, restrict access to exported backups, and do not install modified APKs from untrusted sources. LocalStock does not currently provide multi-user accounts or remote device management. A rooted or compromised device may expose local data.

## 7. Your choices
You can decline online lookup and enter product details manually. You can use inventory and billing offline. You can remove local records from within the app; deleting the app or its data may permanently remove records not backed up.

## 8. Children's privacy
LocalStock is a business utility and is not designed for children.

## 9. Changes and contact
This policy may be updated as features change. A production release must publish a verified support contact and final policy URL before distribution.

This document is an implementation draft, not legal advice or a substitute for a jurisdiction-specific compliance review.
