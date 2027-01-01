<p align="center">
  <img src="assets/logo.png" alt="PB Wallet Logo" width="140" />
</p>

<h1 align="center">PB Wallet</h1>

<p align="center">
  <strong>Offline-first Android Income, Expense & Loan Tracker with Automatic Sri Lankan Bank SMS Detection</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Offline-100%25%20Private-0E6B4F?style=for-the-badge" alt="100% Offline" />
</p>

---

## Overview

**PB Wallet** is a fast, lightweight, **100% offline** Android wallet app built with **Kotlin & Jetpack Compose**. It automatically reads SMS alerts from **18 major Sri Lankan banks and mobile wallets**, tracks your real-time bank balance, income, expenses, and pending loans (*Naya*), and protects your data with a salted **PBKDF2 PIN App Lock**.

No internet permission is requested — your financial data never leaves your device.

---

## Key Features

- **Automatic Bank SMS Tracking (18 Sri Lankan Banks & Wallets)**
  - Auto-detects incoming credit/debit SMS alerts and records them with the bank name, amount, category, and available balance (`Avail Bal`).
  - Scans existing inbox SMS without duplicates (`SHA-256` deduplication).
  - Automatically ignores OTPs, login alerts, and promotional messages.
- **Total Wallet Overview**
  - Displays current **Bank Balance** alongside **Pending Loans (*Enna Thiyana Naya*)** and **Total Wallet (`Bank + Pending Loans`)**.
  - Header shows the exact **Last Updated** timestamp.
- **Loans / Naya Manager**
  - Track money lent (*Given*) and borrowed (*Borrowed*) with due dates, notes, partial repayments, and progress bars.
  - Adding old/existing loans never auto-deducts from your current bank balance unless you choose to.
- **Custom Categories & Searchable History**
  - Multi-row wrapped category chips with `+ Custom` category add/remove.
  - Search and filter by `All`, `Income`, `Expense`, `SMS Auto`, and `Manual`.
- **Strong Local Security**
  - **4-digit PIN App Lock** hashed with **salted PBKDF2-HMAC-SHA256 (65,536 iterations)**.
  - Configurable **Auto-Lock timeout** (`Now`, `1`, `2`, `5`, `10`, `30 min`).
  - **Forgot PIN recovery** using your phone's Screen Lock (PIN / Pattern / Fingerprint).
  - Cloud backup disabled (`allowBackup="false"`).
- **Multi-Language Support**
  - Instant switching between **English**, **Singlish**, and **සිංහල (Sinhala)**.
- **6 Built-in Themes + Dark/Light Mode**
  - `Emerald` (default), `Ocean`, `Purple`, `Sunset`, `Gold`, and `Teal`.
  - Zero white/light flash on cold startup when Dark Mode is enabled.
- **Backup & Restore**
  - Full **JSON Backup & Restore** (transactions, loans, custom categories & settings) plus **CSV (Excel) export**.
- **Web Preview Included**
  - Phone-sized interactive UI preview in the [`web/`](web/) folder.

---

## Supported Sri Lankan Banks & Wallets

| Category | Supported Banks / Services |
| :--- | :--- |
| **State & Commercial Banks** | People's Bank, Bank of Ceylon (BOC), Commercial Bank, HNB, Sampath Bank, NSB, Seylan Bank, NDB Bank, NTB / FriMi, DFCC Bank, Pan Asia Bank, Union Bank, Amana Bank, Cargills Bank, SDB Bank, LOLC |
| **Mobile Wallets** | eZ Cash, mCash |

*You can also add extra sender IDs anytime under **Settings → Bank SMS Sender IDs**.*

---

## Build Instructions

Release builds can be signed by setting `PBW_STORE_FILE`,
`PBW_STORE_PASSWORD`, `PBW_KEY_PASSWORD`, and `PBW_KEY_ALIAS` in the
environment before running `./gradlew assembleRelease`. Keep the signing
key and passwords private and backed up. Android updates require the same
signing key as the installed version.

### Option 1: Android Studio (Recommended)
1. Open the project folder in **Android Studio**.
2. Wait for **Gradle Sync** to finish.
3. Click **Build → Generate App Bundles or APKs → Generate APKs**.
   *(For maximum speed on low-end phones, build a **Signed Release APK** via **Build → Generate Signed App Bundle or APK**.)*
4. Install the generated APK from `app/build/outputs/apk/debug/app-debug.apk`.

### Option 2: GitHub Actions (Auto Cloud Build)
1. Push this repository to GitHub.
2. Open the **Actions** tab → **Build Debug APK**.
3. Download **`PBWallet-debug-apk`** from **Artifacts**.

---

## First-Time Phone Setup
1. Open **PB Wallet** and tap **Allow Permissions** (SMS + Notifications).
   > **Android 13/14+ sideload note:** If SMS permission is restricted, go to **Phone Settings → Apps → PB Wallet → ⋮ (top right) → Allow restricted settings**, then allow **SMS**.
2. Existing bank SMS alerts will scan automatically.
3. (Optional) Enable **PIN App Lock** and pick your preferred **Language** & **Theme** inside **Settings**.

---

## Tech Stack
- **Language:** Kotlin 2.0.21
- **UI:** Jetpack Compose + Material 3
- **Database:** Room (with non-destructive v1 → v2 migration)
- **Preferences:** Jetpack DataStore + fast synchronous cache
- **Security:** `PBKDF2WithHmacSHA256` + `KeyguardManager` recovery
- **Min SDK:** 24 (Android 7.0) · **Target SDK:** 35 (Android 15)
