# HisabNest

Offline-first personal finance app for Bangladesh and beyond: wallets
(bKash, Nagad, Rocket, bank, cash, card), records, budgets, goals,
DPS, loans, EMI, bills, reports, AI tools, backup and optional cloud
sync. English + Bangla, BDT by default, fully multi-currency.

Identity: app name **HisabNest**, package `com.hisabnest.app`,
developer Mahdi Imran, support imlab7877@gmail.com.

## Status: 1.0.0 (M12, final milestone)

All 12 APP BUILD KIT milestones are implemented. Per the owner's
decision (2026-12-21, same path as MHUSIQ) the app launches
**completely free with no ads and no locked features**; ads plus a
premium option that removes them may come in a later release. No
ads/billing SDK is in this build (`core/Monetization.kt` holds the
disabled abstraction). See `PROGRESS.md` for the full history and
`TEST-CHECKLIST.md` for the ordered device test.

Guides: `RELEASE.md` (signing + Play Store), `privacy-policy.md`
(ready to publish), `store-listing.md` (listing draft EN/BN),
`FIREBASE-SETUP.md` (optional account/sync), `AI-SETUP.md`
(optional Gemini key). The full specification is in
`docs/APP-BUILD-KIT.md`.

## Build with GitHub Actions (no Android Studio needed)

### Option A: one ZIP + one workflow file (recommended)

1. Put `HisabNestM12.zip` at the repository root (replace any older
   ZIP) and the separate `build.yml` at `.github/workflows/build.yml`
   in the repository (not at the root, or Actions will never run it).
2. Optional: `google-services.json` at the repository root turns
   Firebase on; without it the build is a fully offline guest app.
3. Optional release signing: add the four secrets from `RELEASE.md`;
   without them the release AAB is debug-signed (testing only).
4. Open **Actions**, run **Build APK**, wait for it to finish.
5. Download artifacts: `app-debug-apk` (install and test),
   `app-release-aab` (Play Console upload), `app-release-apk`
   (test the exact R8 release build), `build-log` (always uploaded,
   success or failure — send it back if anything fails).

### Option B: upload the extracted project

Extract the ZIP, upload all files/folders to the repository root
(including the hidden `.github` folder; if it does not upload,
create `.github/workflows/build.yml` by hand from the copy inside
the project), then run Actions as above.

## Tech

Kotlin, Jetpack Compose + Material 3, single Activity, type-safe
Navigation Compose, MVVM + repository, Hilt, Room + SQLCipher
(encrypted on-device database, migrations 1 to 9, no destructive
fallback), Preferences DataStore, AlarmManager reminders,
RemoteViews widgets, Firebase (BoM 33.5.1) optional at build time,
Gemini REST optional with the user's own key. Money is always
integer minor units + ISO currency code, never Float/Double.
Release builds run R8 minify + resource shrinking; versionCode 14, targetSdk 36,
versionName 1.0.0. System fonts (Inter/Hind Siliguri downloadable
fonts deferred: the offline fallback keeps first launch and the
build free of font downloads).
