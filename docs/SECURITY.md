# LocalStock Security Baseline

## Android application
- Keep business data in Room/app-private storage; do not log customer data, invoices, tokens or prices.
- **Known gap:** current Room database and ZIP backup are not encrypted at rest. Android app sandboxing is not a substitute for database encryption on rooted/compromised devices. Add SQLCipher with Android Keystore-managed keys and authenticated encrypted backups before production deployment.
- Disable Android cloud backup for the database unless an explicit encrypted backup design is implemented.
- Use Android Keystore for any future encryption key; never hardcode secrets in APK or repository.
- Validate barcode input and all monetary/quantity values at both UI and persistence boundaries.
- Use parameterized Room queries and transactional checkout/refund operations.
- Use SAF for explicit backup export/import; validate archive paths, checksums and SQLite integrity before restore.
- Request camera permission only when scanning; explain why it is needed.
- Do not request location, contacts, microphone or unrelated permissions.
- Use HTTPS only for catalogue requests. Never allow arbitrary client-supplied URLs.

## Catalogue API
- Accept only 8–14 digit GTIN/UPC/EAN barcodes.
- Enforce per-IP rate limiting, upstream timeouts, bounded concurrency and short-lived in-memory caching.
- Query a fixed provider allowlist; redirects are disabled.
- Do not accept or store customer, invoice, shop or payment data.
- Return normalized metadata only; no price, GST or stock fields.
- Disable interactive API docs in production; send security headers.
- Keep API keys/secrets out of source control. Current public providers require no secret.
- The current in-memory rate limiter/cache are per-process and reset on restart; they are abuse friction, not enterprise-grade distributed controls. Add persistent shared rate limiting and monitoring before scaling.

## Release gates
- Add automated API tests for invalid barcodes, provider timeout, malformed provider responses, rate limiting, and not-found responses.
- Add Android tests for no-network fallback, lookup cancellation, permission denial and data validation.
- Review dependency vulnerabilities and privacy disclosures.
- Perform a real-device security review before production use.
