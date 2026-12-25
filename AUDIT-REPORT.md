# HisabNest — Final Full-App Audit (M12, v1.0.0)

Date: 2026-12-21. Six parallel area audits (compile/API, money/logic,
data, UI wiring, security/privacy, performance/stability), then fixes.
The compile audit actually compiled all main sources with kotlinc
against the pinned classpath and ran the 146 unit tests: before fixes
there were 8 compile-error groups + 1 failing test; with the fixes
below applied to a scratch copy it compiled with 0 errors and
145/146 tests passed (the 1 failure is fixed in this tree).

## Critical / build-breakers found and FIXED

1. Missing `hilt-navigation-compose` dependency (47 call sites) — added
   1.2.0 to version catalog + app dependencies.
2. `Column.() -> Unit` invalid type in AiScreens/DataPortScreens —
   `@Composable ColumnScope.() -> Unit`.
3. Missing `Icons.Filled.Receipt` import (SettingsScreen).
4. ReceiptScanScreen used undefined `lifeViewModel` — parameter added.
5. `when (val fallback = ...)` subject out of scope (CloudRepository).
6. Type inference: `convertRow<Any?>`, `mutableListOf<List<String>>`.
7. @Composable `amountOpLabel` called from non-composable lambda —
   labels precomputed in composable scope.
8. AppLockTest expected USD, correct fallback is BDT — test fixed.
9. Account screen used plain `viewModel()` for a @HiltViewModel —
   would crash on open; now `hiltViewModel()`.
10. Pay & Track NotificationListenerService was `exported=false` —
    system could never bind it; now `true` with the bind permission.
11. Calculator DPS/goal labels showed literal `%1$s` — label strings
    added EN/BN and used.
12. Backup restore rejected the app's own backups: `reqString`
    required non-empty, but notes etc. legitimately hold `""`.
    Empty strings now accepted (id still non-empty); present-but-null
    optional fields now default instead of throwing. This also
    unblocked cloud sync apply.
13. Reset called blocking `clearAllTables()` on the main thread —
    now on Dispatchers.IO, also clears cached exports; delete-account
    no longer swallows reset failure.
14. Crafted backup could read/delete arbitrary app files via receipt
    `fileName` (`../../`) — validated on restore, canonical-path
    check at read/delete sites.
15. First-sync "Upload local" left cloud-only rows to resurrect —
    they are now tombstoned. Settings sync: local theme/cycle/
    profile/currency changes now bump the settings timestamp.

## High / medium found and FIXED

- Early-settlement quotes ignored overdue interest + unpaid fee
  (loan + EMI) — now included, prorated part capped at remaining
  scheduled interest; EMI reducing plans get rebate treatment.
- Card statement window was shifted a day and gross-expenses only —
  now `[prevBilling+1d, lastBilling+1d)` net of payments/transfers.
- Magic-rule category change left stale subcategory (budget/stats
  kept old category) — subcategory cleared. Goal splits could round
  past 100% of the record — cumulative minor clamp. Goal distribute
  could sum past the total — largest-remainder, sum-exact.
- Deleting a settled EMI plan left the source expense locked forever
  — `emiPlanId` cleared. Record amount magnitude cap (10^15 minor)
  against overflow. Forecast floor = spent + remaining planned;
  overdue planned bills included (Home + Stats).
- Overdue ASK planned payment re-armed an alarm every minute forever
  — overdue items no longer re-armed (handled on open/boot).
- Auto-backup ran JSON+PBKDF2+SAF write on main thread (ANR risk) —
  now Dispatchers.IO; bytes generated before creating the document,
  partial document deleted on failure; failure no longer suppresses
  retries for a whole interval (last-run stamped only on success).
- History: search debounce 300ms; load-more in-flight guard +
  de-duplication (double-tap could crash LazyColumn with dup keys).
- Receipt attach decoded full-size photo (OOM risk) — bounds+sample
  decode to 1600px. Planned-payment processing mutex (duplicate
  AUTO_CREATE records under concurrent calls).
- Startup gate could sit on a blank splash forever — spinner +
  loading text, slow-start explanation after 10s (EN/BN). It never
  falls through to unlocked content.
- Bengali/Arabic digits rejected in amount fields — normalized in
  CalculatorParser.
- Hide-balance leaks fixed: invoice/order editor totals, consumable
  unit price, group settle dialog. (Import preview / wallet-adjust
  preview show values the user just typed/picked; left visible.)
- Dark theme semantic colors (income/expense/primary/transfer/
  purple/warning) now switch to dark variants — was 2.4–3.2:1
  contrast, now AA-range on dark surfaces.
- Deep link replayed after rotation — consumed once.
- Secrets in saved-instance state (account/delete passwords, Gemini
  key, PIN entry) — plain `remember` now.
- Balance widget ignored app lock — masked when lock is enabled.

## Security section (dedicated deep-dive)

Checked: SQLCipher passphrase (32-byte random, Keystore AES-GCM
wrapped, allowBackup=false; write now `commit()` not `apply()`),
PIN (PBKDF2-HMAC-SHA256 120k, 16-byte salt, constant-time compare,
exponential lockout, never in backup/sync), Gemini key (Keystore
encrypted, header-only over HTTPS, masked UI, never in
backup/sync/logs), backup crypto (AES-256-GCM, PBKDF2 210k, random
salt/IV, full validation before touching DB, attachment traversal
checks), notification listener (default OFF, double opt-in,
allowlist — seeded apps now start **disabled** so the user ticks
each one; snippet cleared on confirm/dismiss; excluded from sync),
AI advisor (aggregates-only struct, consent gate in repository),
exported components (only launcher, boot receiver, widgets, and
now-correctly-exported listener with bind permission; FileProvider
scoped to cache/exports), no cleartext/WebView/custom trust
managers, Firestore rules (own-subtree only, deny-all wildcard),
no secrets/logs in tree, R8 minify+shrink on.

Fixed in this audit: Analytics/Crashlytics collection now disabled
in the manifest until opt-in (SDKs defaulted ON before consent was
applied); consent flags no longer travel in backups (restoring a
backup could silently enable analytics); CSV formula injection
neutralised in exports; JSON parser depth limit (100) against
stack-overflow DoS; XLSX entry decompression stream-capped at
32MB before allocation + column cap; receipt path traversal (above);
widget lock masking; secrets out of saved state.

Residual risks (honest): app lock is a UI gate — the DB passphrase
key has no user-auth requirement, so a rooted/forensic device can
read data (PIN entropy is also inherently low; lockout mitigates
guessing). Biometric uses BIOMETRIC_WEAK. Backup password minimum
is 6 chars (PBKDF2 210k; weak passwords are brute-forceable
offline). Notification bodies contain amounts (platform keeps them
private on lockscreen by default; hide-balance does not mask them).
Top category names are sent to Gemini as part of aggregates.
Firebase Analytics AAR merges AD_ID permission — declare in Play
Data Safety if Firebase is enabled. Exact-alarm and notification-
listener declarations needed in Play Console (see RELEASE.md).

## Checks that passed

- Migrations 1→9 vs entities exact (50 tables, 730 columns, indices)
  executed in SQLite; all 295 DAO queries EXPLAIN clean; no
  destructive fallback. Backup mapping covers all 50 tables; sync
  set 42 tables consistent; DataStore 53/53 keys consistent; seed
  idempotency verified.
- Money math re-derived: balances/transfers/splits, cycle/budget
  clamping incl. leap Feb, flat/reducing loan schedules to the
  minor unit, DPS simple/quarterly maturity, card min-due, invoice
  tax/discount, group settle, rule engine no-loop, AI parser
  fee/balance rejection, barcode checksums. 145/146 tests exact
  before fix, 146th fixed.
- UI: 73/73 routes registered, 0 dead clicks, 0 coming-soon/TODO,
  79/79 dialogs dismissible, onboarding cannot trap existing users,
  lock default off, strings EN=BN=1717 after audit additions,
  aapt2 resource compile passes after fixes.
- Performance: collectAsStateWithLifecycle everywhere, no
  GlobalScope/runBlocking/allowMainThreadQueries, paging in
  History, exact-alarm fallback correct, indices on hot tables.

## Remaining risks / only CI or device can confirm

- Full Gradle build incl. KSP (Room/Hilt processors) and R8 release
  build are CI-first; kotlinc compile + tests passed in audit, but
  AGP/KSP/R8 were not runnable in the audit sandbox.
- Not device-tested: M2–M12 behaviour, Pay & Track live listener,
  Firebase live sync/auth/FCM, Gemini live calls, widgets, alarms
  on the user's Xiaomi, R8 release APK smoke test (install once
  before Play upload).
- Known non-blocking items left for later: Home/Stats aggregation
  in composition (scale), alarm scheduling next-occurrence model,
  sync hard-delete tombstone heuristic under clock skew, import of
  own export transfer legs, entered card statement ageing, PIN
  verify on main thread (~100ms), double-tap guards beyond
  History, downloadable fonts. None block first build/test.

## Post-audit CI failure (2026-12-21)
The first CI build failed at compileDebugKotlin: the audit's own fix for `Column.() -> Unit` left a doubled `@Composable` annotation on two content parameters (AiCard, Card), cascading into 409 composable-context errors. Fixed to a single `@Composable ColumnScope.() -> Unit`; codebase-wide scan clean. Lesson: audit scratch-compile used a transformed copy, so this exact text was never compiled as-is.
