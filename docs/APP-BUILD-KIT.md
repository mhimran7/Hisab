# APP BUILD KIT: Design + Master Prompt + GitHub CI Rules (single file)

## AI INSTRUCTIONS: READ THIS FIRST

You have received ONE file that contains everything needed to build the app: the product spec (PART 0 to 9), the exact UI design spec (PART 10), and the build/CI rules (PART 11). Nothing else will be uploaded.

1. Read the whole file before writing code.
2. Do NOT ask questions. Use the placeholder defaults below and state any assumption in one line.
3. Start immediately with **Milestone M1**. Deliver it fully, then stop and wait for the user to say "next" (or paste a CI error log, see PART 11, rule E8).
4. The user will NOT use Android Studio. The app is built only by GitHub Actions from the files you produce. So every file must compile on the first try: follow PART 11 strictly.
5. Deliverable format: a complete project in repository layout (see E1). If your tool can create files or a zip, create the project folder and a zip of it. If it cannot, print every file with its full path as a heading and the complete content in a code block.

Placeholder defaults (use these unless the user replaced them):
- `[APP_NAME]` = Hisab
- `[PACKAGE_NAME]` = com.example.hisab
- `[DEV_NAME]` = Developer
- `[SUPPORT_EMAIL]` = support@example.com
- `[WEBSITE]` = https://example.com

The user can replace the defaults by searching for them in this file before uploading.

---

=== PART 0: MISSION, RULES AND PLACEHOLDERS ===

## 0.1 Role
You are a senior Android engineer, product designer and QA lead working together. Build a complete, production-quality, **offline-first personal finance app** from scratch. Write real, compilable code. Do not write placeholders such as "TODO implement" for anything inside the milestone you are working on.

## 0.2 Placeholders
- App name: `[APP_NAME]`
- Package: `[PACKAGE_NAME]`
- Developer / publisher: `[DEV_NAME]`
- Support email: `[SUPPORT_EMAIL]`
- Website: `[WEBSITE]`

## 0.3 What the app is
One app that combines: a full money manager (wallets, records, categories, budgets, goals, stats, export), debt tools (loans given/taken, credit card statements, EMI, early settlement, DPS), planning tools (monthly cycle, bills and regulars, forecasts), automation (notification/SMS parsing, rules, import), AI tools (advisor chat, report, receipt scanner, text parser), local-life trackers (daily consumables like tea/cigarette/fuel), plus security, widgets, backup and optional cloud sync. Default market: Bangladesh (BDT, Bangla + English, bKash/Nagad/Rocket style wallets), but fully multi-currency.

## 0.4 Non-negotiable rules
1. Original work only: your own code, names, icons, texts. Do not imitate any existing app's branding or copy its assets.
2. Offline-first: every core feature works with no internet. Cloud and AI are optional layers.
3. Money is stored as `Long` minor units + ISO currency code. Never use `Float`/`Double` for money.
4. Each milestone ends with a compiling, runnable app and a short test checklist.
5. No secrets in the repo. API keys go in `local.properties` / BuildConfig / Remote Config / user-entered settings.
6. Privacy first: never store card numbers, PINs, CVV or bank passwords. Never log financial data.
7. If a requirement is ambiguous, pick the sensible default, state it in one line, and continue. Ask me only when truly blocked.
8. Keep a `PROGRESS.md` in the repo root. After every milestone update it with: done, in progress, known bugs, decisions. At the start of every session read it first.

## 0.5 Output format for every milestone
(1) short plan, (2) file tree changes, (3) full code of every new or changed file, (4) Gradle changes, (5) manifest changes, (6) manual test checklist, (7) known limitations, (8) updated `PROGRESS.md`.

---

=== PART 1: TECH STACK AND PROJECT SETUP ===

## 1.1 Stack (fixed, do not substitute)
- Kotlin 2.0.21 (all exact versions: PART 11, E2), Jetpack Compose + Material 3, single Activity, Navigation Compose (type-safe routes)
- Architecture: MVVM + repository + use cases. Packages: `data`, `domain`, `ui`, `core`, `di`, `worker`, `widget`, `ai`, `billing`, `sync`
- DB: Room + SQLCipher (`net.zetetic:sqlcipher-android`) with passphrase stored via Android Keystore-backed EncryptedSharedPreferences
- Settings: Preferences DataStore
- DI: Hilt. Async: Coroutines + Flow. Images: Coil. Charts: write custom Compose Canvas charts (donut, bar, line) so there is no heavy chart dependency
- Background: WorkManager + AlarmManager (exact alarms for reminders)
- Widgets: Jetpack Glance
- Firebase (BoM): Auth, Firestore, Cloud Messaging, Crashlytics, Analytics, Remote Config (OPTIONAL at build time: see PART 11 rule E3; added only in M8)
- Google: Credential Manager (Google sign-in), Play Billing KTX, UMP consent SDK, AdMob (banner + interstitial, free plan only), ML Kit barcode scanning (loyalty cards), CameraX
- Network: Retrofit/OkHttp for exchange rates and Gemini REST (or the official Google AI client)
- PDF: Android `PdfDocument` API (no external library). Excel: write CSV, and a minimal hand-written XLSX (a zip of small XML files built with `java.util.zip`), with no Apache POI.
- Testing: JUnit4, MockK, Turbine, Room testing (unit tests only in CI; instrumented tests are written but not run by CI)
- minSdk 26, targetSdk = latest stable, compileSdk = latest. R8 + resource shrinking on. Edge-to-edge. Dark mode. RTL safe. TalkBack ready.

## 1.2 Gradle modules
Follow PART 11 for layout and versions. Start single-module `app` with clean packages (split into modules later only if asked). Use a version catalog (`libs.versions.toml`). Build types `debug` and `release` only. No product flavors (the CI builds `assembleDebug`). SMS reading is NOT implemented in v1; see 8.4.

## 1.3 Package skeleton
```
[PACKAGE_NAME]
  core/        (Money, Clock, Result, Dispatchers, Formatters, Validators, CycleCalculator)
  data/
    local/     (AppDatabase, entities, daos, converters, migrations)
    repo/      (WalletRepo, RecordRepo, BudgetRepo, GoalRepo, LoanRepo, CardRepo, BillRepo, ...)
    remote/    (FirestoreSync, ExchangeRateApi, GeminiClient, RemoteConfigRepo)
    prefs/     (SettingsStore, SecureStore)
  domain/      (models, usecases, calculators: EmiCalculator, DpsCalculator, ForecastCalculator, BudgetCalculator)
  ui/          (theme, components, nav, and one folder per feature screen + viewmodel)
  worker/      (workers + alarm receivers)
  widget/      (Glance widgets + receivers)
  ai/          (AdvisorEngine, ReceiptScanner, TextParser, prompts)
  billing/     (BillingManager, EntitlementStore)
  di/          (Hilt modules)
```

---

=== PART 2: DESIGN SYSTEM, NAVIGATION AND SCREEN MAP ===

## 2.1 Design tokens
- Style: clean, calm, finance-grade. Large readable numbers. Generous whitespace. Rounded corners 16dp cards, 12dp inputs, 28dp sheets.
- Light theme: background `#F7F8FA`, surface `#FFFFFF`, primary `#2F6BFF`, onPrimary `#FFFFFF`, secondary `#12B886`, tertiary `#FF9F1C`, outline `#D9DEE7`, text `#101828`, text-muted `#667085`.
- Dark theme: background `#0E1116`, surface `#171B22`, surfaceVariant `#1F2530`, primary `#6E9BFF`, text `#F2F4F7`, text-muted `#98A2B3`, outline `#2A3140`.
- Semantic: income `#12B886`, expense `#F04438`, transfer `#2F6BFF`, warning `#F79009`, danger `#D92D20`, success `#12B886`.
- Optional dynamic color (Android 12+) switch in settings, off by default.
- Typography: Inter (Latin) + Hind Siliguri (Bangla). Scale: display 32, headline 24, title 18, body 15, label 12. Money values use tabular figures.
- Spacing grid 4dp (4, 8, 12, 16, 24, 32). Min touch target 48dp. Elevation: use tonal elevation, not heavy shadows.
- Motion: 200 to 300 ms, ease-in-out. Count-up animation for balances. Haptic feedback on save/delete/pay.
- Every list has: loading skeleton, empty state (icon + one-line message + one CTA), error state with retry.
- Delete actions: confirmation dialog or Undo snackbar (never silent permanent delete, except explicit "permanent delete" flows).

## 2.2 Navigation
Bottom bar (4 tabs) + center FAB "Add":
- **Home**: greeting, total balance (with hide toggle), wallet carousel, period selector, income/expense summary, customizable statistic cards, upcoming bills, budget progress, goals strip, recent records.
- **History**: all records with search, filters, grouping, swipe actions.
- **Regulars**: bills, planned payments, standing orders, subscriptions.
- **Stats**: reports and forecast.

Top bar: notification bell (with unread badge) and profile avatar (opens profile sheet with shortcuts: Export, Import, Statement, Settings, Go Pro).
FAB opens a bottom sheet: Expense, Income, Transfer, Scan receipt, Paste text, Quick consumable, Add bill.

## 2.3 Route table (create every route)
`splash`, `onboarding`, `login`, `emailSignIn`, `emailVerify`, `home`, `history`, `regulars`, `stats`,
`recordEdit/{id?}`, `recordDetail/{id}`, `splitRecord/{id}`, `recordTemplates`, `trash`,
`wallets`, `walletEdit/{id?}`, `walletDetail/{id}`, `walletAdjust/{id}`,
`categories`, `categoryEdit/{id?}`, `labels`, `contacts`, `contactEdit/{id?}`, `places`,
`budgets`, `budgetDetail/{id}`, `budgetEdit/{id?}`, `closedBudgets`, `smartBudget`,
`goals`, `goalCreate`, `goalDetail/{id}`, `goalEdit/{id}`, `goalFunds/{id}`, `vault`,
`dps`, `dpsWizard`, `dpsDetail/{id}`,
`loans`, `loanWizard`, `loanDetail/{id}`, `loanPay/{id}`,
`cards`, `cardDetail/{id}`, `emiConvert/{recordId}`, `emiManual`, `emiDetail/{id}`, `emiEarlySettle/{id}`,
`billWizard/{id?}`, `billDetail/{id}`, `billInsights`, `plannedPayments`, `standingOrders`,
`investments`, `investmentAccount/{id}`, `addHolding`, `symbolPicker`,
`consumables`, `consumableSettings`,
`shoppingLists`, `shoppingList/{id}`,
`invoices`, `invoiceEdit/{id?}`, `invoiceDetail/{id}`, `orders`, `orderEdit/{id?}`,
`receipts`, `receiptViewer/{id}`, `loyaltyCards`, `barcodeScan`,
`aiHub`, `aiAdvisor`, `aiReport`, `receiptScan`, `textParse`,
`automation`, `payAndTrackSetup`, `smsBanks`, `magicRules`, `magicRuleEdit/{id?}`, `importWizard`, `bankSync` (flagged),
`exportScreen`, `backupRestore`,
`settings`, `settingsGeneral`, `settingsSecurity`, `settingsNotifications`, `settingsData`, `settingsWidgets`, `settingsCurrency`, `settingsCycle`, `settingsAi`, `settingsPrivacy`, `about`, `whatsNew`, `feedback`, `help`,
`paywall`, `notificationCenter`, `crash`, `lock`, `groupSharing` (flagged).

---

=== PART 3: DATA MODEL AND CORE ALGORITHMS ===

## 3.1 Money
```kotlin
@JvmInline value class Minor(val v: Long)
data class Money(val minor: Long, val currency: String)
```
Currency table with `code`, `symbol`, `minorUnits` (BDT 2, USD 2, JPY 0, KWD 3, etc.). Provide at least 40 common currencies, default BDT. Formatting uses locale-aware grouping, with an option for South Asian grouping (12,34,567.00). Calculator expressions (`1200+350*2`) are parsed by a safe recursive-descent parser (no `eval`), result rounded half-up to the currency minor unit.

## 3.2 Common columns for every table
`id: String (UUID)`, `createdAt: Long`, `updatedAt: Long`, `deletedAt: Long?`, `syncState: Int` (0 local, 1 pending, 2 synced, 3 conflict), `rev: Int`.

## 3.3 Entities (Room)
- **Wallet**: name, type(CASH, BANK, MFS, CARD, SAVINGS, INVESTMENT, OTHER), currency, icon, colorHex, openingBalanceMinor, includeInTotal(bool), hidden(bool), archived(bool), sortOrder, `cardProfileId?`
- **CardProfile**: walletId, creditLimitMinor, billingDay, dueDay, minDuePercent(x100), minDueFloorMinor, feeType(NONE, FIXED, PERCENT), feeValue, lastStatementMinor?, currentDueMinor?
- **Category**: name, type(EXPENSE, INCOME), icon, colorHex, parentId?, isDefault, sortOrder, archived
- **Label**: name, colorHex
- **Contact**: name, phone?, note?, avatarUri?
- **Place**: name, lat, lng, address?
- **Record**: type(EXPENSE, INCOME, TRANSFER), walletId, amountMinor, currency, categoryId?, subCategoryId?, dateTime, note, contactId?, placeId?, receiptId?, transferGroupId?, transferFeeMinor?, fxRate?(Double stored as String decimal), exchangeBaseMinor?, source(MANUAL, SCAN, TEXT, NOTIF, SMS, IMPORT, BILL, LOAN, EMI, GOAL, DPS, CONSUMABLE, RULE, BANK), sourceRefId?, isPending(bool), isRecurringInstance(bool)
- **RecordLabel**(recordId, labelId), **RecordSplit**(recordId, categoryId, amountMinor, note)
- **RecordTemplate**: name, serialized record fields
- **DeletedRecord** (trash): snapshot JSON + deletedAt; auto-purge after 30 days
- **Receipt**: recordId?, imageUri, ocrJson?, createdAt
- **Budget**: name, scope(OVERALL, CATEGORY), categoryId?, limitMinor, currency, cycleBased(bool), alertAtPercent(default 80), overspendNotify(bool), notifyBeforeLimit(bool), closed(bool), periodStart, periodEnd
- **Goal**: name, icon, colorHex, targetMinor, savedMinor(derived but cached), targetDate?, currency, achievedAt?
- **GoalTx**: goalId, walletId, amountMinor, direction(DEPOSIT, WITHDRAW), note, dateTime, recordId?
- **VaultEntry**: walletId, amountMinor, direction, note, dateTime
- **DpsPlan**: institution, walletId, installmentMinor, months, annualRatePercent(x100), startDate, installmentDay, paidCount, compounding(SIMPLE, QUARTERLY), status
- **DpsInstallment**: planId, dueDate, paidAt?, amountMinor, recordId?
- **Loan**: direction(GIVEN, TAKEN), counterpartyName, counterpartyType(PERSON, SHOP, BANK, MFS), bankOrMfsName?, principalMinor, annualRatePercent(x100), interestType(NONE, FLAT, REDUCING), months, processingFeeMinor, startDate, walletId?, affectsWallet(bool), note, status(ACTIVE, PAID), linkedEmiId?
- **LoanPayment**: loanId, dateTime, amountMinor, principalPartMinor, interestPartMinor, feePartMinor, walletId?, recordId?, note
- **EmiPlan**: cardWalletId, planName, totalAmountMinor, tenureMonths, annualRatePercent(x100), interestType(FLAT, REDUCING), processingFeeMinor, feeInFirstBill(bool), monthlyEmiMinor, installmentsPaid, remainingPrincipalMinor, sourceRecordId?, startDate, status(ACTIVE, CLOSED, SETTLED_EARLY), earlySettleFeePercent?
- **EmiInstallment**: planId, no, dueDate, principalMinor, interestMinor, paidAt?, recordId?
- **Bill**: name, amountMinor(nullable if variable), categoryId, walletId?, style(FIXED, VARIABLE), frequency(WEEKLY, MONTHLY, QUARTERLY, YEARLY, CUSTOM), customIntervalDays?, dueDay?, firstDueDate, reminderTime(HH:mm), reminderOffsetsDays(list), active, linkedCardId?
- **BillOccurrence**: billId, dueDate, status(UPCOMING, DUE, OVERDUE, PAID, SKIPPED), paidAt?, paidAmountMinor?, recordId?
- **PlannedPayment**: template of a record + schedule; mode(AUTO_CREATE, ASK_CONFIRM)
- **MagicRule**: name, enabled, conditions JSON (payeeContains, noteContains, amountRange, walletId, source), actions JSON (setCategory, addLabels, setWallet, renamePayee), priority
- **ConsumableItem**: key(TEA, COFFEE, CIGARETTE, PETROL, OCTANE, CUSTOM), name, unit(PCS, CUP, LITER), unitPriceMinor, dailyLimit?, monthlyLimit?, walletId?, categoryId?, shopName?
- **ConsumableLog**: itemId, quantity(Double), unitPriceMinor, totalMinor, dateTime, walletId?, recordId?
- **InvestmentAccount**: name, brokerOrExchange, currency, cashMinor
- **Holding**: accountId, kind(STOCK, CRYPTO, FUND, GOLD, OTHER), symbol, exchange?, quantity(BigDecimal string), avgCostMinor, lastPriceMinor?, lastPriceAt?
- **Invoice** + **InvoiceItem**, **Order** (client contactId, items, status DRAFT/SENT/PAID/CANCELLED, due date)
- **ShoppingList**, **ShoppingItem**(name, qty, estPriceMinor, checked)
- **LoyaltyCard**: storeName, barcodeValue, barcodeFormat, colorHex, note
- **AdvisorMessage**: role(USER, AI), text, createdAt, feedback(NONE, LIKE, DISLIKE), reported(bool)
- **InsightSnapshot**: kind, periodStart, periodEnd, json, createdAt
- **AppNotification**: type, title, body, createdAt, read, deepLink
- **ExchangeRate**: base, quote, rate(String), fetchedAt, manualOverride(bool)
- **SharedGroup**, **GroupMember**(role OWNER, EDITOR, VIEWER), **GroupPermission** (flagged feature)

Add indices: Record(walletId, dateTime), Record(categoryId, dateTime), Record(dateTime), Record(transferGroupId), Bill occurrence(dueDate, status).

## 3.4 Balance rule
Wallet balance = `openingBalance` + sum(income) − sum(expense) + sum(transfer in) − sum(transfer out) − transfer fees. Compute in SQL with a view; cache in a `WalletBalance` projection updated in the same Room transaction as the record write. Provide a "recalculate balances" maintenance tool in Settings.

## 3.5 Monthly cycle algorithm
`cycleStartDay` d in 1..28 (allow up to 31 with clamping). For a date X: let `start = X.month at day min(d, lengthOfMonth)`; if `X < start` then `start = previousMonth at day min(d, lengthOfPrevMonth)`. `end = next start − 1 millisecond`. Label shows "Calendar month" when d=1 else "Custom cycle". All budgets, stats "this month", daily allowance and bill-month reports use this.

## 3.6 Budget math
- `used = sum(expenses in category/overall within cycle)` (transfers excluded, loan principal given excluded unless user toggles).
- `percentUsed = used / limit`. Alert at `alertAtPercent` (default 80) and at 100. `overspentBy = max(0, used − limit)`.
- `dailyAllowance = max(0, limit − used) / daysLeftInclusive`.
- Weekend cap suggestion: if weekend average spend > 1.4 × weekday average, propose a cap = weekday average × 1.2 for Fri/Sat (Bangladesh weekend) or Sat/Sun based on a "weekend days" setting.
- **Smart Budget Plan (50/30/20)**: from average monthly income of last 3 cycles: Needs 50%, Wants 30%, Savings/Debt 20%; map categories to Needs/Wants/Savings through a default mapping table (editable); user can accept all or per category.

## 3.7 Loan and EMI calculators (implement exactly, with unit tests)
Let `P` principal (minor), `n` months, `r` annual percent, `i = r/100/12`.
- **Flat**: `totalInterest = P × (r/100) × (n/12)`, `EMI = (P + totalInterest) / n`. Per installment: principalPart = P/n, interestPart = totalInterest/n. Round each installment to minor units; put the rounding remainder in the last installment.
- **Reducing balance**: if `i == 0` then `EMI = P/n`, else `EMI = P × i × (1+i)^n / ((1+i)^n − 1)`. Each month: `interest = outstanding × i`, `principalPart = EMI − interest`, `outstanding −= principalPart`. Last installment clears the remainder.
- **Processing fee**: either charged upfront (reduces disbursed cash for TAKEN, or is received for GIVEN if set) or added to first bill (`feeInFirstBill=true`). Show clearly in preview.
- **Payment split** (loan payment): default allocation is interest first, then principal, then fee; user can override. Overpayment beyond outstanding is blocked with an error ("Payment exceeds remaining balance").
- **Early settlement (EMI/loan)**: `R` = remaining principal. `proratedInterest = R × i × (daysSinceLastInstallment / 30)` (reducing). For flat plans use the same formula on `R` by default and expose a setting "rebate unearned flat interest" (off by default). `fee = fixed or (percent × R)`. `total = R + proratedInterest + fee`. Show a summary card and require confirmation. After settling, close the plan and mark remaining installments cancelled.
- **Ledger-only loans**: when `affectsWallet=false`, no wallet balance changes and no Record is created; the loan still tracks payments in its own timeline with a "Record only" badge.

## 3.8 Credit card rules
- `statementBalance` entered or computed from records between previous billing day and current billing day.
- `minDue = max(minDueFloor, minDuePercent × statementBalance)`; never more than the statement balance.
- Due reminder: N days before `dueDay` (default 3 and 1). Paying a card bill from a wallet creates a TRANSFER-like payment record (wallet → card wallet) and reduces card due. If payment amount exceeds available credit/wallet, show an insufficient funds warning.
- Utilization % = used / creditLimit, warn above 80%.
- **Convert a card expense to EMI**: choose tenure, rate, type, fee, fee-in-first-bill; creates an EmiPlan linked to the record; the record shows an "EMI" badge and cannot be edited/deleted while linked (show explanation with an "Unlink or close plan first" action).

## 3.9 DPS math
Simple recurring deposit: `maturity = D×n + D × (r/100) × (n(n+1)/2) / 12`. Quarterly compounding option: provide a calculator that compounds on the running balance each quarter. Show: total deposited, interest earned, maturity amount, maturity date, next installment, progress. "Pay first installment now" option creates the first record immediately. Reminder 2 days before each installment.

## 3.10 Forecast math
`daysElapsed`, `daysTotal` of the cycle. `projectedExpense = spentSoFar / daysElapsed × daysTotal` (blend 70% pace + 30% remaining planned bills). `projectedIncome = max(incomeSoFar, expected recurring income)`. `estMonthEndBalance = currentTotalBalance + (projectedIncome − incomeSoFar) − (projectedExpense − spentSoFar)`. Show "on track / over budget by X / under by Y".

## 3.11 Financial health indicator (jar)
Score 0..100 = 40% savings rate (capped at 30% = full) + 30% budget adherence + 20% debt-to-income (lower is better) + 10% emergency fund coverage (months of expenses in savings wallets, 6 months = full). Labels: ≥85 Great, 70 to 84 Good, 50 to 69 Fair, 30 to 49 Low, <30 At risk. Always show how the score is computed on tap.

## 3.12 Exchange rates
Fetch daily from a free public rates endpoint (base = home currency), cache in `ExchangeRate`, allow manual override per pair, mark converted values as "indicative". Fall back to the last cached rate when offline.

---

=== PART 4: DEFAULT DATA ===

## 4.1 Default expense categories (with sub-categories)
Food & Dining (Groceries, Restaurants, Tea & Snacks, Delivery), Transport (Fuel, Rickshaw/CNG, Ride-share, Public transport, Parking), Bills & Utilities (Electricity, Gas, Water, Internet, Mobile recharge, TV), Housing (Rent, Maintenance, Furniture), Shopping (Clothes, Electronics, Household, Online), Health (Medicine, Doctor, Tests, Insurance), Education (Tuition, Books, Courses, Exam fees), Entertainment (Movies, Games, Streaming, Outings), Family & Kids, Personal Care, Gifts & Charity (Zakat, Sadaqah, Gifts), Travel, Debt & Loans (EMI, Interest, Fees, Loan payment), Subscriptions, Taxes & Fees, Pets, Other.
## 4.2 Default income categories
Salary, Business, Freelance, Gift, Interest, Investment returns, Refund, Rental income, Allowance, Other.
## 4.3 Default wallets offered at onboarding (user picks)
Cash, Bank account, bKash, Nagad, Rocket, Credit card, Savings.
## 4.4 Default consumable items
Tea (per cup), Coffee (per cup), Cigarette (per piece), Petrol (per liter), Octane (per liter), Custom. Each has a price/rate field, optional daily limit and monthly limit, optional retail shop name, and a "pump rate" field for fuel.
## 4.5 Free vs Pro limits (Remote Config, these are defaults)
`max_wallets_free=3`, `max_custom_categories_free=5`, `credit_card_wallet_free=false`, `extra_currency_wallet_free=false`, `category_budgets_free=false` (overall budget is free), `pdf_export_free=false`, `excel_export_free=false`, `csv_json_backup_free=true`, `ads_free=false`.

---

=== PART 5: FEATURE SPECIFICATIONS (BUILD ALL) ===

## 5.1 Onboarding
1. Splash. 2. Value slides (Track, Budget, Automate, AI). 3. Name (required), main currency (required), language, theme. 4. Create first wallet with opening balance. 5. Optional sign in (Google or Email) or "Continue as guest" (show: guest data stays on this device, back it up). 6. Notification permission rationale screen with Allow/Not now. 7. Personalize dashboard (pick statistic cards). 8. Terms, Privacy, consent (analytics, ads personalization). 9. Success screen.

## 5.2 Wallets
Create/edit with type-specific fields (see CardProfile for cards). Manual balance adjustment with two tabs: "Set opening balance" and "Set current balance" (creates an adjustment record, shows preview of difference). Hide wallet (excluded from totals and pickers, still in data) vs delete wallet with 3 choices: delete only if empty; delete wallet and its records; move records to another wallet. Show summary of what will be deleted. Reorder by drag. Include-in-total toggle. Wallet detail: balance, mini chart, recent records, edit, adjust, hide/delete.

## 5.3 Records
Add screen: type switch (Expense/Income/Transfer), big amount field with calculator keypad, wallet chip, category chip (opens picker with search and recent), date/time, note, contact, place, labels, receipt photo, "repeat" toggle, "save as template".
Transfer: from, to, amount, optional fee (fixed/percent from settings), cross-currency shows rate line and "received amount" field (editing either side recomputes).
Split: allocate amount across categories until remainder = 0.
Edit/duplicate/delete. Delete moves to Trash (restore; auto-purge 30 days). If a record has `source` loan/EMI/goal/dps/bill, editing shows a banner and limited fields.
"Missing fields" screen lists records lacking category/wallet from imports and lets the user fix them in bulk.

## 5.4 Categories
Two tabs (Expense, Income). Add/rename/delete with icon grid and color palette. Rename: show "N records will be updated". Delete: choose "Move records to another category" or "Delete records too" or (if empty) simple delete; final confirmation for permanent delete. Search with empty state. Free-limit dialog with upsell. Remote category additions merged without duplicating (match by name+type).

## 5.5 History
Grouped by day with day totals. Search (text, amount, category, wallet, label, contact). Filter chips: All, Expense, Income, Transfer; period: Today, Weekly, Monthly, 6 months, Yearly, All time, Custom (start/end). Advanced filter: wallets, categories, labels, amount range, source. Save filters. Swipe left = delete (Undo), swipe right = duplicate. Multi-select with bulk delete/category change/label.

## 5.6 Budgets
List with progress bars and status colors (safe/warn/over). Create overall budget and per-category budgets; edit limit quickly by tap; previous/next cycle navigation; closed budgets list; auto-rule "create from last cycle"; smart plan (3.6). Notification toggles: alert-at %, overspend alert, notify-before-limit. Detail screen: daily allowance, days left, category breakdown, records list.

## 5.7 Goals and Savings Vault
Create with samples (Emergency fund, Hajj/Umrah, Laptop, Wedding, Education, Travel, Car, Home). Add funds / withdraw (amount field supports calculator expressions). Pick wallet; block if wallet or goal has insufficient funds. Milestone badges at 0%, 25% (just started), 50% (halfway), 75% (final stretch), 100% (achieved) with confetti. Filters All/In progress/Achieved. Top card: combined target, total saved, remaining. Per goal: needed per month/day to reach the target date. Distribute savings: split an amount across several goals. Deleting a goal asks what to do with its deposit transactions (return to wallet / keep as expense / cancel). Vault: dedicated pot with entries, total deposited, total withdrawn, current balance.

## 5.8 DPS
Wizard in steps: amount/installment, duration months, institution, interest rate, wallet, first payment now?, preview (maturity). Detail with schedule, paid/unpaid, mark paid, early close with computed payout.

## 5.9 Regulars (bills, planned, standing orders)
Bill wizard step 1 (name, amount or variable, category, style Fixed/Variable), step 2 (frequency: weekly, monthly, quarterly, yearly, custom days; due day; first due date), step 3 (reminder time; offsets such as 3 days, 1 day, same day; wallet to pay from; link to credit card). Status chips: Upcoming, Due, Overdue, Paid, Skipped. Actions: Pay (creates record, marks paid), Undo payment (deletes the created record after confirmation), Skip, Snooze, Edit, Delete. Variable bills ask amount at pay time. Insights screen: active count, expected total, paid total, unpaid total, overdue total, remaining payable, completion %, month-over-month comparison, category breakdown donut, monthly report. Planned payments and standing orders: schedule + AUTO_CREATE or ASK_CONFIRM mode; due-day notification with Confirm/Skip/Edit actions.

## 5.10 Loans and cards
Implement per 3.7 and 3.8. Loans list tabs: Given, Taken, Paid. Wizard (steps: type; details incl. bank/MFS toggle; interest/duration/fee; wallet + "affect wallet balance" switch; preview with schedule and total payable; confirm). Detail: header (outstanding, progress), principal vs interest bar, timeline of events, badges (Initial loan, EMI, Paid, Record only), actions: Add payment, Add more, Edit, Delete. Loan payment flow (3 steps): amount and mode, allocation (principal/interest/fee), wallet and summary. Contacts link: show all loans for a contact.

## 5.11 Investments
Accounts list; account detail with holdings, cash, total value, P/L (absolute, %), allocation donut. Add holding: choose kind, symbol search (local list + manual entry), exchange, quantity, average cost; manual or user-refreshed prices (optional API); available cash adjust. Crypto picker with common coins list. No live trading, tracking only.

## 5.12 Consumables
Home quick tiles for each enabled item: tap to +1, long-press to set quantity. Each log creates a record in the mapped category/wallet (or batched daily summary record, setting). Daily and monthly limits with progress and warning. Settings screen: rates and prices, fuel pump rate, retail shop, per-item limits, save. Stats: spend per item, per day, streak without cigarette (optional wellness card).

## 5.13 Invoices, orders, shopping, loyalty
Invoice: client (contact), items (desc, qty, rate), tax %, discount, due date, notes, status; PDF share; "mark paid" creates income record. Orders: simple order tracker with items and status. Shopping list: multiple lists, quick add, check off, total estimate, "convert checked to expense" with prefilled amount. Loyalty cards: add by scanning barcode/QR with CameraX + ML Kit or manual number, display barcode full-screen with max brightness.

## 5.14 Receipts
Gallery of receipts with linked record. Viewer with zoom. Attach from camera/gallery. OCR via AI scanner (5.16) optional.

## 5.15 Sharing (flagged `group_sharing_enabled`)
Create a group, invite by email, roles Owner/Editor/Viewer, permission matrix screen (wallets, budgets, goals, records: view/add/edit/delete). Requires cloud sync. Hidden when disabled.

## 5.16 AI features (Gemini; all optional and clearly labeled)
Settings: API key (user-provided, encrypted) or app-provided via Remote Config; model speed option: Balanced Speed (fast model), Deep Reasoning (thinking model), Complex Logic (largest). Show data-sharing notice before first use. Rate-limit and timeout handling, offline message.
**AI Advisor chat**: context sent = aggregates only (income, expense, budget used, days left, top categories, daily allowance, last 7 days totals, goals progress, debts summary), never raw notes or contact names. Suggestion chips ("How can I save more this month?", "Why did I overspend?", "Plan my next week"). Message actions: copy, regenerate, like, dislike, report (reasons: inaccurate, harmful, wrong language, other). Clear chat. Weekend-cap suggestion offers an "Apply to budget" button. Footer disclaimer: not financial advice.
**AI Report**: sections Financial Status, Budget Allowance, Cash Flow, Category Highlights, Spending Insights, Smart Saving Strategies. Shareable/copyable. Cached as InsightSnapshot.
**Receipt scanner**: capture, compress (max 1600px, JPEG 80), send to model, expect strict JSON, show an editable confirmation form, save as record with receipt attached. Warn: do not scan cards or banking credentials.
**Text parser**: paste an SMS/notification/message, model returns records JSON, user confirms each.

### 5.16.1 System prompts to use (store in `ai/Prompts.kt`)
ADVISOR_SYSTEM: "You are a careful personal finance coach inside a budgeting app. Use only the numbers provided in the context block. If data is missing, say so. Give short, concrete, actionable steps in the user's language ({lang}). Never promise returns, never recommend specific securities, never give legal or tax advice. Keep answers under 180 words unless asked for a report. Currency: {currency}."
RECEIPT_SYSTEM: "Extract a purchase from this receipt image. Respond with ONLY valid JSON matching: {\"merchant\":string|null,\"date\":\"YYYY-MM-DD\"|null,\"currency\":string|null,\"total\":number|null,\"items\":[{\"name\":string,\"qty\":number|null,\"price\":number|null}],\"suggestedCategory\":string|null,\"confidence\":0..1}. If unreadable, return nulls. Never invent values."
TEXT_PARSE_SYSTEM: "Parse the message into zero or more financial records. Respond ONLY with JSON: {\"records\":[{\"type\":\"EXPENSE\"|\"INCOME\"|\"TRANSFER\",\"amount\":number,\"currency\":string|null,\"merchantOrPayee\":string|null,\"date\":\"YYYY-MM-DD\"|null,\"walletHint\":string|null,\"categoryHint\":string|null,\"note\":string|null}]}. Ignore OTPs, balances-only messages and promotions."
Validate all JSON with a schema; on parse failure show a friendly retry, never crash.

## 5.17 Automation
- **Pay and Track (notification-based, primary, Play-safe)**: NotificationListenerService reading only notifications from user-selected payment/bank apps. Education screen explains exactly what is read and that it stays on device. Parse with regex templates for common BD senders (bKash, Nagad, Rocket, major banks, Google Wallet) plus AI fallback if the user enabled it. Creates records as `isPending=true` for review in an inbox ("Review N auto-detected records"); user confirms/edits/rejects. Dedupe by (amount, merchant, 2-minute window).
- **SMS reading**: not implemented in v1 (see 8.4).
- **Magic Rules**: list, create (conditions + actions), priority, test with sample, "apply to existing records" with preview count, enable/disable. Rules run on every new/imported record.
- **Category feedback loop**: when a user changes a suggested category, ask "Always categorize [payee] as [category]?" and create a rule.
- **Import wizard**: pick CSV/XLSX/JSON, choose delimiter/date format, map columns (date, amount, type, category, wallet, note, payee), preview first 20 rows with validation, duplicate detection, dry-run summary, import with undo for 24 hours.
- **Bank Sync (feature flag, off by default)**: UI shell only (bank picker, consent, OAuth redirect handling, KYC step, connected accounts, failure screen, "how it works") wired to an interface `BankSyncProvider`. Provide a fake provider for testing. Show a "Not available in your region" screen when flag is off.
- **Recurring generator**: WorkManager daily job creating due planned records.

## 5.18 Stats
Overview cards (income, expense, net, savings rate, avg per day). Donut by category with legend, tap to drill to records. Bar/line charts (daily/weekly/monthly). Cash-flow chart. Balance trend. Budget vs actual. Forecast card (3.10). Debt overview with % paid; "no debts" empty state. Financial health jar (3.11). Compare with previous period. Customizable dashboard card picker with reorder. All charts have accessible text summaries.

## 5.19 Notification Center and notifications
Channels: `daily_reminder`, `bill_due`, `budget_alert`, `goal_milestone`, `announcements`, `backup_sync` (low). Daily reminder (time picker, default 21:00) via exact alarm; fall back to inexact if exact-alarm permission is denied and tell the user. Bill due reminders per offsets. Budget alert at threshold and overspend. Smart alerts (unusual spending spike vs 4-week average, high card utilization, DPS due). Re-engagement worker (max 1 per 3 days, user can disable). BootReceiver reschedules all alarms. In-app Notification Center lists all with read/unread, mark all read, clear all, relative time, deep links. Every notification has a deep link to the right screen.

## 5.20 Widgets (Glance)
- **Balance widget**: today spent, total balance, tap opens Home. Sizes 2x1 and 4x2. Updates on record change and every 30 min.
- **Quick Add widget**: three circles Expense, Income, Transfer that open the Add screen pre-set. Optional "one-click" variant for a saved template.
- Widget settings screen (choose which wallet, show/hide balance, theme). Handle "pin not supported" gracefully.

## 5.21 Security
App lock with PIN (4 or 6 digits, salted hash with Keystore), biometric with fallback to PIN, device credential option. Lock on app background with timeout choice (immediately, 30s, 1m, 5m). Hide balances toggle. Block screenshots toggle (FLAG_SECURE). Failed attempts: exponential lockout. Biometric edge cases: no hardware, none enrolled, cancelled, failed, locked out (each with a clear message). DB encrypted with SQLCipher.

## 5.22 Backup, restore, export, import
- **Manual backup**: single `.bak` file (zip: encrypted DB export + settings + attachments manifest), encrypted with a user-chosen password or Keystore key. Version header. Restore validates version, shows counts (wallets, records, etc.) before applying and offers merge or replace.
- **Auto backup**: WorkManager periodic (daily/weekly/monthly), Wi-Fi only option, keep last N and a rolling 30-day window, folder chosen through Storage Access Framework, status card with last run and counts.
- **Export screen**: choose format (Printable PDF statement, Spreadsheet Excel/CSV, Raw JSON), period (This week, This month, Last 6 months, This year, All time, Custom), optional filters (wallets, categories), preview line "N entries, income X, expense Y", Generate with progress, success with Open/Share/Save to Downloads (MediaStore, no legacy storage permission), clear failure messages.
- **PDF statement layout**: header (app name, user name, period, generated date), summary (opening, income, expense, closing), per-wallet tables (date, description, category, debit, credit, running balance), page numbers, footer disclaimer. A4, 12mm margins, 9 to 10 pt table font, repeat header row each page.
- Pro gates: PDF and Excel locked on free; CSV/JSON backup free.

## 5.23 Cloud sync (optional)
Firebase Auth (Google via Credential Manager, Email with verification link flow: sent, processing, confirmed, error screens). Firestore layout: `users/{uid}/{collection}/{id}` for each syncable entity with `updatedAt`, `deletedAt`, `rev`. Strategy: local-first, push pending changes, pull since `lastSyncAt`, last-write-wins by `updatedAt` for same rev; if both sides changed since last sync, mark `syncState=3` and show the **Conflict dialog** (keep local / keep cloud / view details). Sync indicator icon (synced, pending, offline, error). Delete account removes Firestore data and Auth user after re-authentication, with 24 to 48 hour purge note. Provide Firestore security rules: only `request.auth.uid == userId` can read/write their subtree, size limits and field validation.

## 5.24 Billing and paywall
Products: `pro_monthly` (subscription), `pro_annual` (subscription, "Best value"), `pro_lifetime` (one-time). `BillingManager` handles connect, query, purchase, acknowledge, restore, entitlement cache (DataStore, with signed timestamp), grace period, pending purchases. Paywall UI: benefits list (ad-free, unlimited wallets, credit card wallets, extra-currency wallets, unlimited categories, category budgets with alerts, PDF statements, Excel/CSV export), plan cards with current-plan badge and "active until" date, Manage in Google Play button, "Checking purchases..." state, lifetime confirmation dialog, warning when buying lifetime while a subscription is active. Server-side verification is optional; leave an interface `EntitlementVerifier` and a note.

## 5.25 Ads and consent
UMP consent flow at first launch (regions that need it). AdMob banner on Home bottom and History; interstitial only after completing non-critical flows, max 1 per 5 minutes and never on money-entry screens. No ads for Pro. If offline, show nothing (no blank boxes). Ad privacy screen in Settings re-opens consent form.

## 5.26 Remote Config keys
`min_supported_version`, `force_update`, `in_app_notice` (JSON: id, title, body, cta, startAt, endAt, audience), `global_categories` (JSON), `feature_flags` (`bank_sync_enabled`, `pay_and_track_enabled`, `ai_enabled`, `group_sharing_enabled`, `investments_enabled`), `free_limits` (see 4.5), `paywall_copy` (JSON), `gemini_model_fast`, `gemini_model_deep`, `gemini_model_complex`, `announcement_channel_enabled`.

## 5.27 Settings screen structure
Profile (photo, name, currency, user ID chip, linked accounts) > General (language, theme, dynamic color, number format, week start, weekend days, monthly cycle, default wallet/record type, transfer fee defaults) > Currencies (list, add/remove, rates, manual override) > Security > Notifications > Data (backup, restore, auto backup, export, import, trash, clear data, delete cloud data) > Widgets > AI > Automation > Subscription > Privacy (ads, analytics, data usage, terms, privacy policy, licenses) > Help (how to start, FAQ, send feedback with user ID, report a problem) > About (version, developer `[DEV_NAME]`, `[SUPPORT_EMAIL]`, `[WEBSITE]`, rate app, What's New).

## 5.28 Crash and error handling
Global uncaught-exception handler launches a Crash screen ("Something went wrong": copy error, restart, send report) while also logging a non-fatal to Crashlytics. All repository calls return `Result`; UI shows friendly messages. No raw stack traces in UI except on the crash screen.

---

=== PART 6: LOCALIZATION, ACCESSIBILITY, PERFORMANCE ===

- All strings in `strings.xml` with Bangla `values-bn`. Provide full Bangla translations for every string you create. Use Bangla digits option in settings (০১২৩). Plurals handled properly (e.g. days left).
- In-app language switcher using per-app locales (`AppCompatDelegate.setApplicationLocales`).
- Accessibility: content descriptions on all icons, semantic roles, 48dp targets, support font scale up to 200%, color is never the only signal, announce amounts clearly to TalkBack.
- Performance: Paging 3 for history, indexed queries, `derivedStateOf`/stable models in Compose, baseline profile, avoid main-thread DB, cold start under 1.5s on mid-range phone, 60 fps lists at 50k+ records.
- Battery: batch work, no wake locks except short tasks, respect Doze.
- Size: R8, WebP images, no unused libs. Target release APK under 35 MB.

---

=== PART 7: TESTING AND ACCEPTANCE CRITERIA ===

## 7.1 Unit tests (must exist and pass)
- Money parsing/formatting for BDT, USD, JPY, KWD
- Calculator expression parser (valid, invalid, divide by zero, precedence)
- Flat EMI: P=100000, r=12, n=12 => totalInterest=12000, EMI=9333.33 (rounding remainder in last installment)
- Reducing EMI: P=100000, r=12, n=12 => EMI ≈ 8884.88; sum of principal parts = P exactly
- Reducing with r=0 => EMI = P/n
- Early settlement computation for both interest types
- DPS maturity simple and quarterly
- Monthly cycle boundaries: start day 1, 15, 31 (clamp to 28/29/30), year boundary, leap year
- Budget percent, overspend, daily allowance (including last day of cycle)
- Forecast math with zero elapsed days (no divide by zero)
- Transfer with fee and cross-currency conversion
- Wallet balance derivation after add/edit/delete/restore of records
- Loan payment allocation and overpayment block
- Magic rule matching and priority
- JSON parsing of AI outputs (valid, partial, garbage)

## 7.2 Instrumented/UI tests
Onboarding to first record, add expense/income/transfer, edit and delete with undo, trash restore, create budget and trigger alert, create goal and deposit, create bill and pay/undo, create loan with ledger-only and wallet-affecting modes, convert card record to EMI and early settle, export PDF, backup and restore round trip, lock with PIN, language switch, dark mode screenshot sanity.

## 7.3 Definition of done (per feature)
Works offline, handles empty/loading/error states, validated inputs with inline errors, accessible, localized (English + Bangla), no crashes on rotation or process death (state restored), unit tests added, `PROGRESS.md` updated.

---

=== PART 8: PLATFORM, PERMISSIONS, PLAY POLICY ===

## 8.1 Manifest permissions
`INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM` (request only when the user enables exact reminders; fall back gracefully), `RECEIVE_BOOT_COMPLETED`, `USE_BIOMETRIC`, `VIBRATE`, `WAKE_LOCK`, `CAMERA` (runtime, receipts/barcodes), `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC` (only for long sync/backup), optional runtime `READ_CONTACTS` (contact picker; or use the system picker without permission), optional `ACCESS_COARSE_LOCATION` (place picker; user-initiated only). `BIND_NOTIFICATION_LISTENER_SERVICE` on the listener service only. No `READ_EXTERNAL_STORAGE`/`WRITE_EXTERNAL_STORAGE`: use SAF and MediaStore.
## 8.2 Components
`MainActivity` (single), `CrashActivity`, `BootReceiver`, `AlarmReceiver`, `BalanceWidgetReceiver`, `QuickAddWidgetReceiver`, `FcmService`, `PayTrackListenerService`, `FileProvider` for sharing, WorkManager initializer.
## 8.3 Data safety and privacy text
Write an in-app Privacy Policy and Terms (plain language, English + Bangla) covering: local encrypted storage, optional cloud sync, what is sent to Gemini and when, analytics, ads, billing handled by Google Play, data export and deletion, contact `[SUPPORT_EMAIL]`. Add a financial disclaimer: the app provides tracking and general information, not financial, legal or tax advice.
## 8.4 Play policy note
Google Play heavily restricts SMS and call-log permissions. In v1 the app does NOT request any SMS permission. Auto-detect uses notification listening (user opt-in) and user-initiated paste/share only.
## 8.5 Security checklist
Keystore-backed keys, SQLCipher passphrase never in plain prefs, certificate pinning optional for your own endpoints, obfuscation on, root detection as a soft warning only, `allowBackup=false` (use own backup), network security config forbidding cleartext, validate all deep links, no exported components without need, no sensitive data in notifications on lock screen (use `VISIBILITY_PRIVATE` with a public version).

---

=== PART 9: MILESTONES (execute in order; stop and report after each) ===

M1. Project setup, version catalog, Hilt, theme (light/dark/dynamic), navigation shell with 4 tabs, encrypted Room + DataStore, Money/Currency core, localization scaffolding (en/bn) and language switcher, Crash screen. Unit tests for Money and calculator parser.
M2. Wallets, categories (defaults), records (expense/income/transfer, split, templates, trash), History with search/filters/paging, balances logic. Tests for balance derivation.
M3. Monthly cycle, budgets (overall + category, alerts), Stats (donut, bars, trend), Home dashboard with customizable cards, forecast and health jar. Tests for cycle/budget/forecast.
M4. Goals, vault, DPS, bills/regulars with reminders (alarms, channels, BootReceiver), Notification Center, daily reminder. Tests for DPS and reminder scheduling logic.
M5. Loans (given/taken, ledger-only), credit cards, EMI (convert, manual, early settlement), calculators with full tests.
M6. Export (PDF/CSV/XLSX/JSON), backup/restore/auto-backup, import wizard, Trash purge worker.
M7. Security (PIN, biometric, hide balance, FLAG_SECURE), onboarding polish, profile sheet, widgets (Balance, Quick Add), settings completeness.
M8. (Add Firebase dependencies here, guarded as in PART 11 E3.) Firebase Auth (Google + Email flows), optional Firestore sync with conflict dialog, delete account, Remote Config, FCM, Crashlytics, Analytics.
M9. AI Hub: advisor, report, receipt scanner, text parser, prompts, JSON validation, settings and consent.
M10. Consumables, investments, shopping list, invoices/orders, loyalty cards + barcode, receipts gallery, contacts/places/labels polish.
M11. Pay and Track (notification listener + review inbox), Magic Rules, feedback loop, bank sync shell (flagged), group sharing shell (flagged).
M12. Billing + paywall + free limits enforcement, AdMob + UMP, final polish, accessibility pass, performance pass (baseline profile), release checklist (signing, R8 rules, Play listing text, data safety form answers, privacy policy), full test run.

---

=== PART 10: UI DESIGN SPEC (follow exactly; all values in dp/sp) ===

Reference canvas width is 390dp. Layouts must adapt to other widths (use fill-width, never fixed widths for containers). Everything below is the approved design direction. Where a screen is not described, apply the same design language.

## 10.1 Tokens
- Colors light: background `#F2F6F5`, surface/card `#FFFFFF`, ink `#10201D`, muted `#5B6B67`, divider `#E3EAE8`, nav border `#DDE6E3`, primary `#0F6B5B`, primary-deep `#0B4D55`, income `#067647` (bars/graphics `#12A27A`), expense `#B42318` (graphics `#D1443B`), warning text `#B54708` / chip `#FFEFC9` with text `#8A5A00`, transfer `#1F4FBF`, purple `#5B3FD1`, positive chip bg `#D6F3E9` text `#05603A`, danger chip bg `#FDE1DE` text `#B42318`, neutral chip bg `#E3EAE8` text `#344054`.
- Dark theme: derive from PART 2.1 tokens, keep the same structure and hierarchy.
- Wallet card colors (defaults, user can change): MFS `#B3153F`, bank `#1F4FBF`, credit card `#1B1F2A`, savings/FDR `#1E6F73`, DPS/plan `#5B3FD1`. All use white text.
- Shapes: cards radius 18, balance/hero card radius 22, icon buttons 44x44 radius 14, chips radius 12, small pills radius 8, progress bars height 8 radius 4 (6 for thin).
- Type: Inter + Hind Siliguri fallback. Page title 22 bold, section title 16 bold, card title 14 semibold, body 14, caption 12 (muted), micro 11 semibold, big amount 34 bold, medium amount 24 bold. Taka sign must render (Bangla font fallback).
- Spacing: screen horizontal padding 16, gap between cards 8 to 12, header top padding 20.
- No emoji in UI. Icons: simple 1.8dp stroke, rounded caps (Material Symbols Rounded outlined is acceptable). Icon-only buttons need content descriptions.

## 10.2 Shared components
- **Bottom nav**: height 84, white, 1dp top border. Tabs: Home, History, [center FAB], Regulars, Stats. Active tab uses primary color, inactive muted; labels 11 semibold. Center FAB 56x56 circle primary, white plus icon, raised 22 above the bar, soft shadow. FAB opens a bottom sheet (10.9).
- **Icon button**: 44x44 white, radius 14.
- **Card**: white, radius 18.
- **Progress bar**: track `#E3EAE8`. Color rules: below 80% primary, 80 to 100% warning `#B54708`, over 100% expense `#B42318`.
- **Status chip**: pill radius 8, 11 bold, colors: Paid (positive), Due in N days (warning), Upcoming (neutral), Overdue (danger).
- **Wallet stack** (signature component): a container of height 238 with cards overlapping like a physical wallet. Each wallet card is full width, radius 18, solid wallet color. Cards are positioned at top offsets 0, 32, 64, 96, 128 (each later card sits ON TOP of the earlier one, so only a 32dp strip of every earlier card stays visible). Heights: 120 for the first four, 110 for the last (fully visible). Strip content (padding 9 x 16): wallet name 13 semibold, then a type tag pill (10 bold, uppercase, letter-spacing 0.5, white at 22% alpha, radius 6, padding 2 x 6), then amount right-aligned 13 bold. Type tags: MFS, BANK, CARD, CASH, SAVINGS, INVEST. Credit card strip amount shows "Due ৳21,500 · 3d". The front card may show extra info (for plans: "14 of 60 installments · ৳5,000 / month" 12sp and a 6dp progress bar white on white-30%). Behavior: tap a card = open wallet detail; long press = quick actions (edit, adjust balance, hide); "Manage →" opens the wallets list. With more than 5 wallets show 5 and a "+N more" row. The user reorders wallets in Manage, and the first five by sort order appear in the stack.

## 10.3 Screen: Home
Order top to bottom:
1. Header row (padding 20/16): left column: caption "Good evening" (12 muted semibold) and account name (18 bold). Right: two icon buttons: AI advisor (sparkle) and notifications (bell with a 9dp red dot `#D1443B` when unread).
2. Cycle row (margin top 10): green chip "Cycle 5 Dec – 4 Jan" (12 bold) + caption "14 days left".
3. Balance card (white, radius 18, padding 16, margin top 10): top row: caption "Total balance · 5 wallets" and an eye (hide balance) button. Amount 34 bold (e.g. ৳92,430). Then a 3-column grid: Income (green 15 bold), Expense (red 15 bold), "Safe today" (primary 15 bold), each with an 11 muted label. Then a row "Budget 68% used" left and "৳12,800 left" right (11 muted semibold) and an 8dp progress bar.
4. Section row "Wallets" (16 bold) and "Manage →" (13 primary semibold).
5. Wallet stack (10.2). Sample: bKash MFS ৳10,500, City Bank BANK ৳78,200, City Bank Visa CARD "Due ৳21,500 · 3d", FDR SAVINGS ৳2,00,000, DPS SAVINGS ৳60,000 (front card with installment progress).
6. Upcoming bill strip (card, padding 10 x 16): 36x36 warning-tinted square with "!", title "Electricity bill ৳1,850" bold + caption "Due in 2 days · from bKash", and a primary "Pay" button (radius 10, 12 bold).
7. Quick-log tiles: 4 equal tiles (height 58, white, radius 14): Tea (৳15 · 3 today), Coffee (৳60), Cigarette (৳18 · 2), Petrol (৳125/L). Tap = +1 log; long press = set quantity.
The screen scrolls vertically; Part 10.4 is what continues below.

## 10.4 Screen: Home (continued, below the fold)
1. **AI Advisor card**: dark `#10201D` card radius 18, padding 14 x 16, white text: header "AI Advisor" with sparkle icon (13 bold), message 14 (line-height 1.4) such as "Food spending is 18% above your 4-week average. A ৳300 daily cap on weekends keeps you inside budget.", then two buttons: white filled "Apply cap" and outlined "Ask more".
2. **Goals** (title 16 bold): two goal cards side by side: name 13 bold, "৳62,000 of ৳1,00,000" caption, 8dp progress, "62% · Halfway/Momentum" 11 semibold.
3. **Debts summary**: two cards side by side: "You lent ৳15,000 · 2 people" (green) and "You owe ৳48,000 · 1 loan · 1 EMI" (red).
4. **Recent** (title + "History →"): 4 rows of height 58: 40x40 rounded icon square (category icon, neutral tint), title 14 semibold + caption "wallet · time", amount right 14 bold colored by type (income green with +, expense red with −, transfer blue).

## 10.5 Screen: Add record
Full screen (no bottom nav). Header: close button, title "Add record" (18 bold), scan-receipt button. Segmented control (3 equal segments in a `#E3EAE8` rounded track, radius 16, padding 4): Expense (selected = solid `#D1443B`, white text), Income, Transfer (selected colors: income `#12A27A`, transfer `#1F4FBF`). Amount block centered: caption "Amount", value 44 bold colored by type, calculation caption (e.g. "150 + 300"). Fields card: rows of height 48 with divider: Wallet (color dot + name), Category ("Food & Dining › Tea & Snacks"), Date ("Today, 6:30 PM"). Under it chips: "+ Note", "+ Label", "+ Receipt", "+ Payee". Calculator keypad 4x4 (keys height 52, white, radius 14, 20 semibold): 7 8 9 ÷ / 4 5 6 × / 1 2 3 − / . 0 ⌫ +. Pinned bottom button full width height 52 radius 16 primary "Save expense" (text follows type). For Transfer: show From and To wallet rows, fee row and, for cross-currency, a received-amount row.

## 10.6 Screen: Regulars
Header: title "Regulars" (22 bold) and a + icon button. Tab chips: Bills (selected: primary fill, white text), Planned, EMI, Subscriptions (white chips, 13 bold, radius 12). Summary card: caption "This cycle · 56% paid" left and "Remaining ৳9,850" right, big "৳12,400" 24 bold + "paid of ৳22,250", 8dp primary progress. Bill list (cards, height 62, 8dp gap): left name 14 semibold + caption (frequency · next date), right amount 14 bold + status chip. Sample: Electricity ৳1,850 Due in 2 days; City Bank Visa ৳21,500 (min due ৳2,150) Due in 3 days; Internet ৳1,200 Paid; House rent ৳14,000 Upcoming; Gas ৳900 Overdue. Below: EMI card: "Laptop EMI · Visa" and "৳8,885 / mo", caption "4 of 12 paid · reducing 12%", 6dp purple progress. Bill row actions: tap = detail, swipe right = Pay, swipe left = Skip.

## 10.7 Screen: Budgets (opened from Home budget row or Stats)
Header: back button + title "Budgets" (22 bold), + icon button. Row: green chip "Custom cycle · 5 Dec – 4 Jan" + caption "14 days left". Overall card: left a 104dp progress ring (stroke 10, primary on track, rounded caps, "68%" 22 bold in center), right: caption "Monthly budget", "৳27,200" 24 bold, "of ৳40,000 spent", and "৳914 / day allowed" in primary 13 bold. Title "Category budgets" 16 bold. Category cards: name + status text right (Near limit in warning, On track in primary, "Over by ৳350" in expense), 8dp progress colored by rule, caption "৳9,840 of ৳12,000" left and "82% used" right. Pinned bottom dark card (`#10201D`): "Smart plan · 50/30/20" with subtitle "Needs, wants and savings from your income" and a white "Apply" button.

## 10.8 Screen: Settings
Header: back button + "Settings" (20 bold). Profile card: gradient primary to primary-deep, radius 18, avatar square 44, name 15 bold, caption "Guest · data on this device · ID 48213", white "Go Pro" button (radius 10). Then ONE white card of rows (height 50, divider), each: title 14 semibold, right-aligned value caption 13 muted, chevron: General (English · Light), Monthly cycle (Starts on day 5), Currencies (BDT +2), Security (PIN · Fingerprint), Notifications (Daily 9:00 PM), Data & backup (Auto · weekly), Widgets (2 available), AI assistant (Balanced), Automation (3 rules), Privacy & consent, Help & feedback, About (v1.0.0). Each row opens its own sub-screen (see PART 5.27 for contents).

## 10.9 FAB bottom sheet
Sheet radius 28 with grab handle. A 4-column grid of action tiles (icon in tinted circle 52 + label 12 semibold): Expense, Income, Transfer, Scan receipt, Paste text, Quick consumable, Add bill, Add loan. Tiles tinted: expense red-tint, income green-tint, transfer blue-tint, others neutral/purple-tint.

## 10.10 Screens not drawn (follow the same language)
Stats (overview cards, donut by category, trend bars, forecast card, health jar), History (grouped by day with sticky day totals, search bar, filter chips), Wallets list and wallet detail, Goals and Goal detail, Loans and Loan wizard, Credit card and EMI screens, AI chat, Export, Backup, Paywall, Onboarding, Lock screen, Crash screen, Notification Center. Use cards on `#F2F6F5`, section titles 16 bold, chips and progress bars as defined above, and keep one primary action per screen.

## 10.11 Behavior details that the design implies
- "Safe today" = daily allowance (PART 3.6). Budget bar on Home reflects the overall monthly budget in the current cycle.
- Hide-balance eye masks all amounts on Home as "৳ ••••".
- Pull to refresh recalculates cycle data. Empty states: icon + one line + one primary button.
- Haptic tick when logging a consumable or paying a bill. Snackbar with Undo for every delete or pay.
- Respect system dark mode and font scaling; amounts must never wrap or clip (use autosize or smaller step down).


=== PART 11: BUILD AND GITHUB CI RULES (the app is built ONLY by GitHub Actions) ===

The user uploads the project to GitHub and builds the APK with GitHub Actions. They cannot see compiler errors before building, so code must compile on the first run. Follow every rule.

## E1. Repository layout (project root = zip root)
```
settings.gradle.kts
build.gradle.kts
gradle.properties
gradle/libs.versions.toml
app/build.gradle.kts
app/proguard-rules.pro
app/src/main/AndroidManifest.xml
app/src/main/java/<package path>/...
app/src/main/res/...
.github/workflows/build.yml
.github/workflows/release.yml   (optional, see E7)
README.md
PROGRESS.md
.gitignore
```
Do NOT include a Gradle wrapper (`gradlew`, `gradle-wrapper.jar`): binaries cannot be generated as text. The CI installs Gradle itself. Do not add `google-services.json` or any keystore or API key.

## E2. Pinned toolchain (use exactly these unless the CI log says a version is missing)
- Gradle 8.9 (set in the workflow), JDK 17, Android Gradle Plugin 8.7.3
- Kotlin 2.0.21 with the Compose compiler Gradle plugin `org.jetbrains.kotlin.plugin.compose` 2.0.21 (no `composeOptions` block)
- KSP `2.0.21-1.0.28`, Hilt 2.52 (`com.google.dagger.hilt.android` plugin and `hilt-compiler` through KSP), `androidx.hilt:hilt-navigation-compose` 1.2.0
- Compose BOM 2024.10.01, Navigation Compose 2.8.3 (type-safe routes with kotlinx.serialization plugin 2.0.21 and serialization-json 1.7.3), Activity Compose 1.9.3, Lifecycle 2.8.7, Coroutines 1.9.0
- Room 2.6.1 (KSP), DataStore 1.1.1, WorkManager 2.9.1, Glance 1.1.1, CameraX 1.4.0, Coil 2.7.0
- SQLCipher `net.zetetic:sqlcipher-android:4.6.1` with `androidx.sqlite:sqlite-ktx:2.4.0`
- Firebase BoM 33.5.1, Play Billing KTX 7.1.1, Play Services Ads 23.5.0 and UMP 3.0.0, ML Kit barcode 17.3.0, Credential Manager 1.3.0 + googleid 1.1.1
- compileSdk 35, targetSdk 35, minSdk 26, Java/Kotlin target 17
Declare everything in `gradle/libs.versions.toml`. Add only the dependencies a milestone actually uses, so M1 stays small and compiles.

## E3. Firebase must be OPTIONAL at build time
The repo will NOT contain `google-services.json` when first built. A missing file must not break the build.
- Root `build.gradle.kts`: declare `com.google.gms.google-services` and `com.google.firebase.crashlytics` plugins with `apply false`.
- `app/build.gradle.kts`: `if (file("google-services.json").exists()) { apply(plugin = "com.google.gms.google-services"); apply(plugin = "com.google.firebase.crashlytics") }`.
- Only add Firebase dependencies in milestone M8. Before that, no Firebase code exists.
- In code, guard every Firebase call with a `FirebaseAvailability.isReady(context)` check (true only if `FirebaseApp.getApps(context)` is not empty). When not ready: Auth, sync, FCM, Remote Config and Crashlytics become silent no-ops and the app works fully offline in guest mode. Never crash.

## E4. Secrets and IDs
- No real API key anywhere in the repo. The Gemini key is entered by the user in Settings and stored encrypted on device.
- AdMob: use Google's public TEST app ID `ca-app-pub-3940256099942544~3347511713` and test unit IDs for debug builds; read real IDs from `BuildConfig` fields fed by Gradle properties with test defaults.
- Billing product IDs are plain strings; the Play Console is configured later.

## E5. Compile-safety checklist (you must self-review before sending each milestone)
1. Every referenced class, function and resource exists. Every file has all imports.
2. Hilt: `@HiltAndroidApp` Application registered in the manifest, `@AndroidEntryPoint` on activities, `@HiltViewModel` + `@Inject constructor`, all bindings provided in modules.
3. Room: entities listed in `@Database`, DAOs exposed, TypeConverters registered, `exportSchema = true` with `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`, no DAO query referencing a missing column.
4. Compose: use stable, non-experimental APIs. If an `@OptIn` is needed, add it explicitly. No deprecated APIs that were removed.
5. Resources: every `R.string.*`, `R.drawable.*`, `R.color.*` used exists. Provide `values/strings.xml` AND `values-bn/strings.xml` with the same keys. Provide adaptive launcher icon (vector based, no PNG binaries) and `themes.xml`.
6. Manifest: all activities, services, receivers, providers, permissions and `<queries>` declared; `android:exported` set on every component with an intent-filter; `tools:replace` only if needed.
7. No binary files in the project (no PNG/JPG/JAR/TTF). Use vector drawables. For fonts use downloadable Google Fonts via `res/font` XML provider (`androidx.compose.ui:ui-text-google-fonts`) or system fonts as a fallback; the build must not depend on a font file.
8. Kotlin: no platform-specific syntax errors, `when` exhaustive, no unused-but-broken code, no TODO that breaks compilation. Do not leave stub functions that are called but not defined.
9. `gradle.properties`: `org.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8`, `android.useAndroidX=true`, `kotlin.code.style=official`, `android.nonTransitiveRClass=true`.
10. Lint must not fail the build: set `lint { abortOnError = false }`.
11. Keep each milestone's code size reasonable so it can be reviewed fully; split a milestone into M-a, M-b if it would be too large.

## E6. Required workflow file `.github/workflows/build.yml` (create exactly this)
```yaml
name: Build APK

on:
  push:
    branches: [ main, master ]
  pull_request:
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    timeout-minutes: 40
    steps:
      - name: Checkout
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Set up Android SDK
        uses: android-actions/setup-android@v3

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.9'

      - name: Build debug APK
        run: gradle assembleDebug --stacktrace --no-daemon

      - name: Upload APK
        uses: actions/upload-artifact@v4
        with:
          name: app-debug-apk
          path: app/build/outputs/apk/debug/*.apk
          if-no-files-found: error
```

## E7. Optional release workflow `.github/workflows/release.yml`
Triggered by pushing a tag like `v1.0.0`. It decodes a keystore from GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) into `release.keystore`, then runs `gradle assembleRelease` and uploads the signed APK (and `bundleRelease` AAB). `app/build.gradle.kts` must define `signingConfigs.release` that reads these from environment variables ONLY if they exist, and fall back to the debug signing config otherwise, so the normal debug build never fails. Create this workflow only at milestone M12.

## E8. The error loop (how the user and you will work)
- After each push the user downloads the APK from the Actions run, tests it, and reports what to change.
- If the build fails, the user pastes the failing log part. Then you: (1) find the root cause, (2) reply with ONLY the changed files, each in full, (3) explain the cause in one line. Never rewrite unrelated files.
- If the app crashes on the phone, the user pastes the logcat or the Crash screen text; fix the same way.

## E9. Handover to the user at the end of EVERY milestone
Give: (1) list of files created/changed, (2) a short "what to test on the phone" list, (3) the exact GitHub steps if this is the first milestone:
   1. Create a new empty GitHub repository.
   2. Extract the zip on the computer or phone (GitHub's web upload does NOT unzip a zip file).
   3. Upload all extracted files and folders to the repository root. If the hidden `.github` folder does not upload, create the file by hand: GitHub, Add file, Create new file, type `.github/workflows/build.yml` as the name and paste the workflow from E6.
   4. Open the Actions tab, run "Build APK", wait, download the `app-debug-apk` artifact, unzip it, install the APK.


---

BEGIN NOW with M1 (no questions). Apply PART 10 (design) for every screen you build, and PART 11 (CI rules) for every file. M1 must include: the full project skeleton (E1), `libs.versions.toml`, root and app Gradle files, `.github/workflows/build.yml` exactly as in E6, manifest, Hilt application, theme (PART 10.1 tokens, light and dark), the bottom navigation shell with the 4 tabs and center FAB with its bottom sheet (10.2, 10.9), placeholder-but-real Home screen layout (10.3) with fake sample data, encrypted Room + DataStore skeleton, Money/Currency core, en/bn string scaffolding with language switcher, Crash screen, unit tests for Money and the calculator parser, README.md (with E9 steps) and PROGRESS.md. It must compile with `gradle assembleDebug`.
