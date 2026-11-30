# Testing and release checklist

## Required automated tests

### Unit tests
- Money parsing/formatting and paise conversion.
- Discount calculations and rounding boundaries.
- Tax-inclusive and tax-exclusive calculations.
- Invoice numbering and uniqueness.
- SKU/barcode normalization while preserving barcode leading zeros.
- Stock validation, adjustments, and low-stock thresholds.
- Profit estimates and refund/void treatment.
- CSV escaping and UTF-8 output.
- Backup manifest/checksum validation.

### Database/instrumentation tests
- SKU and barcode unique constraints.
- Foreign-key behavior and archive semantics.
- Checkout atomicity when any write fails.
- Insufficient stock rejection.
- Duplicate checkout protection.
- Historical line-item snapshots after product edits.
- Refund/void stock movement behavior.
- Schema migrations.
- Backup/restore round trip and corrupted archive rejection.
- Restore rollback after a simulated failure.

### UI tests
- First launch and empty inventory.
- Manual product creation and validation errors.
- Scanner permission and unknown barcode flow.
- Cart quantity changes and checkout.
- Invoice preview/PDF share.
- Backup export/import and permission handling.

## CI commands

The GitHub Actions workflow should run:

```bash
gradle --no-daemon :app:assembleDebug
gradle --no-daemon :app:testDebugUnitTest
gradle --no-daemon :app:lintDebug
```

Do not report a test as passed unless its command completed successfully. Record skipped tests and their reasons. Hardware-dependent camera tests require physical-device verification.

## Release gates

- [ ] Clean cloud build succeeds.
- [ ] Unit tests pass.
- [ ] Database/instrumentation tests pass on an emulator or device.
- [ ] Lint has no unresolved critical findings.
- [ ] Manual inventory, scanning, billing, and refund flows verified.
- [ ] Full backup export and restore verified on a second install/device.
- [ ] No unexpected network permissions or network requests.
- [ ] APK package ID, version, min/target SDK, and signing identity inspected.
- [ ] Release build is signed with a user-controlled key; never commit keystore files or passwords.
- [ ] User guide, privacy note, and known limitations published.

A debug artifact is not a production release.
