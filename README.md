# Vynce

<p align="left">
  <strong>Offline-First Personal Wealth, Multi-Currency Wallet &amp; Financial Ledger for Android</strong><br/>
  Version <code>1.1.1.1</code> &middot; Kotlin &middot; Jetpack Compose &middot; Material Design 3 &middot; Room SQLite
</p>

Vynce is a native Android personal finance application engineered for offline speed, low-glare readability, smooth physics-based interactions, and strong local data protection. Every wallet, transaction, debt installment, and savings pot is persisted locally inside an Android Room database with hardware-backed field encryption.

---

## Core Capabilities

- **3-Step Onboarding & Local PIN Recovery**
  - Dedicated splash screen, **Full Name + Username** setup, and **4–6 digit PIN** creation.
  - Username-based local PIN recovery allows resetting a forgotten PIN offline without an external account server.
- **Dashboard & Ledger Overview**
  - Clean solid banking-blue net worth card, quick **Income / Expense / Transfer** entry sheets, balances snapshot, and recent transactions.
  - Integrated **Daily Activity Streak** modal tracking consecutive active days across visual tiers (`Ember`, `Blaze`, `Plasma`, `Obsidian`, `Nova`).
- **Interactive Card Wallet**
  - Layered card stack with pull-down fan expansion, swipe left/right shuffle-to-back, long-press drag reordering, double-tap 3D flip for per-card flow analytics, quick activity launch, and card freeze/unfreeze controls.
  - Inflow/outflow summaries and quick **Add income** / **Add expense** actions dynamically track whichever card is brought to the front.
- **Installment Debt Tracker (*Nyicil*)**
  - Separate **Receivables (*Piutang*)** and **Payables (*Hutang*)** tracking with partial/installment payments (*Pay installment*), progress bars, full settle/reopen actions, and record creation.
- **Savings Pots & Auto-Save**
  - Animated total saved hero card, goal progress bars with preset quick top-ups, custom pot creation, and monthly auto-save toggles.
- **Analytics & Multi-Currency Conversion**
  - Month / Quarter / Year timeframe filtering, spending cadence bar charts, category breakdown, savings insights, and instant display conversion (`USD`, `EUR`, `GBP`, `IDR`).
- **In-App Notifications & GitHub Release Updates**
  - Unified notification center covering debt & savings reminders, daily activity digest, and **App Update** alerts checked at most once every 12 hours against GitHub Releases, complete with **Update now** and **Later** actions.
- **Direct Excel (`.xlsx`) & JSON Backup Export**
  - Export complete financial books to a multi-sheet `.xlsx` workbook (`Summary`, `Wallets`, `Transactions`, `Savings Pots`, `Debts`) or structured `.json` backup via Android's Storage Access Framework (`CreateDocument`) with zero storage permissions required.
- **Low-Glare Blue Dark Mode**
  - Cohesive dark-navy palette designed to minimize eye strain (`#0E1621` → `#142131` background wash paired with matte navy-slate cards and high-contrast `#E4ECF5` typography).

---

## Security & Privacy Architecture

Vynce is built to operate offline-first with strict least-privilege defaults:

| Layer | Protection Implemented |
| :--- | :--- |
| **Field Encryption** | Sensitive profile & card account metadata (`email`, `phone`, `taxResidency`, `card.number`, `lastActiveDate`) are encrypted at rest with **AES-256-GCM** using hardware-backed keys from `AndroidKeyStore` (`VaultCrypto`). |
| **PIN Security** | PINs are salted with 128-bit `SecureRandom` bytes, derived via **PBKDF2-HMAC-SHA256** (10,000 iterations), and compared using constant-time `MessageDigest.isEqual`. |
| **Spreadsheet Export Safety** | `.xlsx` cells undergo strict XML entity escaping and formula-injection neutralization (`=`, `+`, `-`, `@`, `\t`, `\r` prefixing). |
| **Manifest & Permissions** | `android:allowBackup="false"`, `android:usesCleartextTraffic="false"`. Only `android.permission.INTERNET` is declared (strictly for optional HTTPS GitHub Release metadata checks). Location, Bluetooth, Camera, Microphone, Contacts, and External Storage/Media permissions are explicitly stripped via `tools:node="remove"`. |
| **Release Binary Hardening** | Release builds enable **R8 full shrinking, resource stripping, package repackaging (`-repackageclasses 'o'`), and `android.util.Log` stripping** (`isMinifyEnabled = true`, `isShrinkResources = true`). |
| **Network Validation** | `GitHubReleaseChecker` enforces `https://` to `api.github.com` / `github.com` only, validates repository slugs with strict regex, caps reads at 32 KB, and never downloads or loads `.dex`/`.jar`/`.so` code dynamically. |

> **Repository Visibility Note:** R8 obfuscates and shrinks the compiled release APK to deter binary reverse engineering. To keep raw Kotlin source files inaccessible to the public, keep your GitHub repository visibility set to **Private** in GitHub Repository Settings.

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge host, Compose theme & navigation
├── VynceApplication.kt              # App container & Room database lifecycle
├── model/
│   └── VynceModels.kt               # Domain models, enums, currencies & persisted schema
├── data/
│   ├── VynceDefaults.kt             # Clean initial empty-state configuration
│   ├── VynceRepository.kt           # Transactional state persistence & Room sync
│   ├── local/
│   │   ├── VynceEntities.kt         # Room tables (wallets, transactions, pots, debts, profile, settings, notifications)
│   │   ├── VynceDao.kt              # Reactive Flow queries & atomic state updates
│   │   └── VynceDatabase.kt         # Room v4 schema + explicit migrations
│   ├── security/
│   │   └── VaultCrypto.kt           # AndroidKeyStore AES-256-GCM & PBKDF2 PIN hashing
│   ├── export/
│   │   └── ExcelWorkbookExporter.kt # Multi-sheet OpenXML (.xlsx) generator
│   └── update/
│       └── GitHubReleaseChecker.kt  # 12h HTTPS GitHub Releases version checker
└── ui/
    ├── VynceViewModel.kt            # StateFlow UI state, currency formatting & actions
    ├── theme/                       # Color, Theme & Typography tokens
    ├── components/                  # AppShell, Icons, CommonComponents, Modals
    └── screens/                     # Auth, Dashboard, Wallet, Debts, Savings, Analytics, Settings
```

---

## Building Locally

### Prerequisites
- **JDK 21**
- **Gradle 9.3.1**
- **Android SDK** (`compileSdk = 36`, `minSdk = 26`)

### Commands
```bash
# Run JVM unit tests
gradle :app:testDebugUnitTest

# Build Debug APK
gradle :app:assembleDebug

# Build R8-minified Release APK
gradle :app:assembleRelease
```

Compiled APKs are generated under:
- `app/build/outputs/apk/debug/`
- `app/build/outputs/apk/release/`

---

## Automated GitHub Actions APK Builds

The workflow at `.github/workflows/build-apk.yml` automatically triggers on pushes or pull requests to `main` / `master`, version tags (`v*`), or manual dispatch:

1. Sets up **JDK 21** and **Gradle 9.3.1**.
2. Restores `debug.keystore` from `debug.keystore.base64` if needed.
3. Executes unit tests (`:app:testDebugUnitTest`).
4. Assembles both **Debug** and **R8-Hardened Release** APKs.
5. Uploads `vynce-debug-apk` and `vynce-release-apk` as downloadable workflow artifacts.

---

## Publishing Releases for Auto-Update

Vynce compares `BuildConfig.VERSION_NAME` (`1.1.1.1`) against the latest published GitHub Release tag (e.g., `v1.1.1.2` or `v1.2.0.0`):

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Push a matching Git tag (e.g., `git tag v1.1.1.2 && git push origin v1.1.1.2`) and publish a GitHub Release attaching the built APK.
3. Users with **Auto-check GitHub updates** enabled in **Settings** receive an in-app notification with **Update now** and **Later** controls.
