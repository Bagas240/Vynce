# Vynce Hardening & Audit Walkthrough

# Security Summary

- **Hardware-Backed Field Encryption (`VaultCrypto.kt`)**: Sensitive local profile and card metadata (`email`, `phone`, `taxResidency`, `lastActiveDate`, and wallet `card.number`) are encrypted at rest in Room using `AES/GCM/NoPadding` with 256-bit keys stored in `AndroidKeyStore` (`vynce_vault_aes256_v1`) and unique randomized 12-byte IVs prefixed as `enc:v1:<iv>:<ciphertext>`.
- **Salted PBKDF2 PIN Hashing & Constant-Time Check (`VaultCrypto.kt`)**: User PINs are never stored in plaintext. Each PIN generates a 16-byte `SecureRandom` salt and derives a 256-bit digest via `PBKDF2WithHmacSHA256` (10,000 iterations), verified via `MessageDigest.isEqual(...)` to mitigate timing side-channels.
- **Zero Sensitive Device Permissions (`AndroidManifest.xml`)**:
  - `android:allowBackup="false"` and `android:usesCleartextTraffic="false"` prevent unencrypted traffic and ADB/cloud backup extraction.
  - Only `android.permission.INTERNET` is requested (for lightweight GitHub Releases checks).
  - Location (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`), Bluetooth (`BLUETOOTH*`), `CAMERA`, `RECORD_AUDIO`, `READ_CONTACTS`, and external/media storage permissions (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`) are explicitly blocked using `tools:node="remove"`.
- **Spreadsheet Formula Injection & XML Safety (`ExcelWorkbookExporter.kt`)**: User-entered text values exported to `.xlsx` cells pass through `neutralizeFormula` (prefixing leading `=`, `+`, `-`, `@`, `\t`, `\r` with `'`) and `escapeXml` before streaming into `ZipOutputStream`.
- **Strict GitHub Release URL Validation (`GitHubReleaseChecker.kt`)**: Repository inputs are validated against `^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$`, requests are capped at 32 KB over HTTPS (`api.github.com`), and release links passed to external browser intents must pass `sanitizeGitHubReleaseUrl` (`https://github.com/<expectedRepo>/...`), preventing arbitrary URL redirection or dynamic code loading.
- **R8 Release Minification & Log Stripping (`app/build.gradle.kts`, `app/proguard-rules.pro`)**: `release` builds enable `isMinifyEnabled = true`, `isShrinkResources = true`, `-repackageclasses 'o'`, `-allowaccessmodification`, and `-assumenosideeffects` for `android.util.Log` calls.

## PoC Verification

Unit tests in `/app/src/test/java/com/example/VynceCoreTests.kt` verify all pure-JVM cryptographic, export, and update-validation controls directly:

1. **PIN Hash & Constant-Time Verification (`VaultCrypto`)**: Generates a 16-byte salt, computes `hashPin`, confirms `verifyPin` accepts the matching PIN and rejects wrong PINs or tampered hashes.
2. **Spreadsheet Injection Neutralization & OpenXML Integrity (`ExcelWorkbookExporter`)**: Exports a workbook containing a formula payload (`=CMD|' /C calc'!A0`) and XML special characters (`& < > "`), unzips the resulting `.xlsx` byte stream, asserts all required OpenXML parts (`[Content_Types].xml`, `xl/workbook.xml`, `xl/worksheets/sheet1..5.xml`), and verifies the cell content is safely prefixed with `'=CMD...` and XML-escaped.
3. **Version Comparison & URL Allowlist (`GitHubReleaseChecker`)**: Verifies `isNewerVersion("v1.1.1.2", "1.1.1.1") == true`, `isNewerVersion("v1.1.1.1", "1.1.1.1") == false`, `sanitizeGitHubReleaseUrl` accepts `https://github.com/Bagas240/hhhhhhhhhhhhhhh/releases/tag/v1.1.1.2`, and rejects `http://`, external hosts, or mismatched repository paths.
