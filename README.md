# LocalStock

Offline-first Android inventory and point-of-sale application for small retail shops.

> **Project status: development / testing.** The Android app source is under `LocalStock/`. The current cloud build and test results must be checked before installing. This is not yet a production-ready POS system; do not use it for live business transactions until the release checklist and real-device testing pass.

## Product principles

- Android-native app built with Kotlin and Jetpack Compose.
- Local SQLite persistence using Room.
- Barcode scanning using the device camera and on-device ML Kit.
- No cloud database, account, or mandatory login. Inventory, invoices, customers and settings remain on-device. An optional Render-hosted catalogue API is used only for barcode metadata lookup; core inventory and billing work offline.
- INR (₹) as the initial currency.
- Full local backup and manual export/import are required before production use.\n- Barcode lookup can suggest product name, brand, category, pack image and other catalogue metadata from Open Food Facts, Open Beauty Facts, Open Pet Food Facts and Open Products Facts. Users must confirm suggestions. Purchase cost, selling price, MRP, GST and stock are shop-specific and are never guessed.

## Repository layout

- `.github/workflows/android-build.yml` — cloud Android build and test workflow.
- `LocalStock/` — Android application source.
- `services/catalog_api/` — Render-hosted product metadata aggregator and API tests.
- `docs/` — architecture, requirements, testing/release, privacy, terms and security documentation.
- `.github/workflows/android-build.yml` — cloud Android build and test workflow.

The app sends only a barcode to the Render catalogue API after a scan or explicit lookup. The API checks Open Food Facts, Open Products Facts, Open Beauty Facts, Open Pet Food Facts and UPCitemdb Trial. Coverage and accuracy vary, especially for local Indian retail products. Catalogue suggestions must be reviewed; prices, GST, SKU and stock remain shop-controlled. The Render Free service may sleep while idle and the UPCitemdb trial endpoint has limited quota. Provider terms and attribution requirements apply.

## Build in the cloud

1. Open the **Actions** tab in this repository.
2. Select **Android Build**.
3. Open the latest run and inspect each step.
4. Download the `LocalStock-debug-apk` artifact when the build succeeds.
5. Extract the downloaded artifact on Android and install the APK. Android may ask you to allow installation from your browser or file manager.

The workflow runs Gradle build, unit tests, and Android lint. A successful debug build is not equivalent to a signed production release.

## Local development

Requirements: JDK 17, Android SDK 35, and Gradle 8.9 (the wrapper should be used once generated/committed).

From the Android project directory:

```bash
gradle --no-daemon :app:assembleDebug
gradle --no-daemon :app:testDebugUnitTest
gradle --no-daemon :app:lintDebug
```

## Production readiness

See:
- [Architecture](docs/ARCHITECTURE.md)
- [Product requirements](docs/PRODUCT_REQUIREMENTS.md)
- [Testing and release checklist](docs/TESTING_AND_RELEASE.md)
- [Privacy and data handling](docs/PRIVACY.md)

## Safety notice

A debug APK is for development and testing only. Before using LocalStock in a real shop, verify inventory accuracy, tax configuration, invoice requirements, backup/restore, device compatibility, and all test results. GST settings must be configured and reviewed by the business owner or a qualified tax professional.
