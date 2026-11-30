# LocalStock

Offline-first Android inventory and point-of-sale application for small retail shops.

> **Project status: early development.** The repository currently contains an Android starter archive and a cloud build workflow. This is not yet a production-ready POS system. Do not use it for live business transactions until the release checklist and test suite pass.

## Product principles

- Android-native app built with Kotlin and Jetpack Compose.
- Local SQLite persistence using Room.
- Barcode scanning using the device camera and on-device ML Kit.
- No application backend, cloud database, account, mandatory login, or mandatory internet connection.
- INR (₹) as the initial currency.
- Full local backup and manual export/import are required before production use.

## Repository layout

- `.github/workflows/android-build.yml` — cloud Android build and test workflow.
- `LocalStock/` — Android application source.
- `docs/` — architecture, requirements, testing/release, and privacy documentation.
- `.github/workflows/android-build.yml` — cloud Android build and test workflow.

The starter archive was extracted into the repository by the initial workflow run and is retained in Git history for traceability.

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
