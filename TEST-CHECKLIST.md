# HisabNest 1.0.0 — Full Device Test Checklist (M2–M12)

For the owner. Phone: Xiaomi 13. Build: one GitHub Actions build at the end.

Test in this order. Later tests need data from earlier tests, so do not
jump around. Use small test amounts you can check by hand. Write down the
expected balance before you save, then check the app shows the same number.

**How to mark:** tick `- [x]` when it passes. If something fails, do not
stop the whole list unless the app crashes or money numbers are wrong.
Write the section number and what happened, take a screenshot, and go on.

**Danger marks:**

- ⚠️ **DESTRUCTIVE** = this can delete or replace data. Do it only where
  this list says, make a backup first, and never do it with real money
  data you cannot lose.
- 🔑 **NEEDS YOUR SETUP** = optional. It needs your own Firebase project
  or your own Gemini API key. Skip it if you have not set that up; the
  app must still work fully without it.

**If the build fails:** send the `build-log` artifact zip from the GitHub
Actions run (it is uploaded even when the build fails), plus a screenshot
of the red failed step. Do not send only a screenshot of the last line.

**If a test fails on the phone:** send (1) the section number, e.g. "4.3",
(2) what you tapped, step by step, (3) what you expected, (4) what the app
did, (5) a screenshot or screen recording. If the app crashes, send the
crash screen screenshot too.

---

## 0. Build, install over M1, first open

- [ ] 0.1 Push the final ZIP and `build.yml` the normal way and start the
      GitHub Actions build. Wait for it to finish green.
- [ ] 0.2 The run shows these artifacts: `app-debug-apk`,
      `app-release-apk`, `app-release-aab`, and `build-log`.
- [ ] 0.3 Download `app-debug-apk` and unzip it on the phone. The file
      inside ends with `.apk`. (If the download lost its `.zip` name,
      rename it back to `.zip` first, then unzip.)
- [ ] 0.4 ⚠️ Do **not** uninstall the old M1 app. Do **not** clear app
      data. Install the new APK over the old M1 app, so the old data
      stays and the database migration is tested for real.
- [ ] 0.5 Android may ask "install unknown app" / Play Protect questions.
      Allow install for your file manager/browser only for this install.
- [ ] 0.6 Open HisabNest. It opens without a crash and without a long
      blank screen. First open may take a few seconds (database upgrade
      from M1 to the final version).
- [ ] 0.7 No onboarding screens appear (you already used M1, so you are
      not a fresh install). No PIN/lock screen appears (lock is off by
      default).
- [ ] 0.8 Home shows real data, not the M1 sample/demo data. If you had
      nothing in M1, Home shows honest empty states (no fake balances).
- [ ] 0.9 Bottom bar shows Home / History / + (FAB) / Regulars / Stats.
      Tap each one; every tab opens without a crash.
- [ ] 0.10 Tap the + button. The action sheet opens (Expense, Income,
      Transfer, Scan receipt, Paste text, Quick consumable, Add bill,
      Add loan). Close it without saving.
- [ ] 0.11 Open Settings (tap your name on Home). Settings opens.
      Version shows **1.0.0**.
- [ ] 0.12 Close the app fully (swipe it away from Recents) and open it
      again. It opens normally, same data, no onboarding, no lock.

## 1. Wallets, categories, records, history, balances (M2)

Create test wallets first. Suggested test data:
Cash (BDT, opening 10,000), bKash (BDT, opening 5,000),
Bank (BDT, opening 50,000), and one USD wallet (opening 100) for the
cross-currency test.

- [ ] 1.1 Add the Cash wallet (name, type, currency BDT, opening balance
      10,000, colour, icon). It appears on Home and in the wallet list
      with balance 10,000.
- [ ] 1.2 Add bKash (5,000), Bank (50,000), and a USD wallet (100) the
      same way. Home total balance adds only the BDT wallets
      (65,000) and notes that another currency exists. It must not add
      USD into the BDT total.
- [ ] 1.3 Try the quick-add presets (Cash/bKash/Nagad/Rocket/Bank/
      Savings/Credit card) on a spare wallet. The preset only fills name
      and type; you still type the opening balance yourself. Delete the
      spare wallet after (it is empty, so delete is allowed).
- [ ] 1.4 Reorder wallets (up/down). Home wallet stack follows the new
      order. Hide one wallet; it leaves the Home stack and total.
      Show it again; it comes back.
- [ ] 1.5 Open a wallet detail. Balance, recent records, and options
      show. Use "adjust balance" once (set current balance), check the
      balance changes by exactly that amount, then adjust it back.
- [ ] 1.6 Categories: open Categories. Default expense and income
      categories with subcategories are there, in English. Switch app
      language to Bangla (Settings) and check category names show in
      Bangla, then switch back to English.
- [ ] 1.7 Add your own category with an English name and a Bangla name.
      Edit it (name/colour/icon). It shows how many records use it.
- [ ] 1.8 Add an expense: Cash, 500, a food category, note "test bazar".
      Use the calculator keypad once (for example type `200+300`).
      Save. Cash balance goes 10,000 → 9,500.
- [ ] 1.9 Add an income: Bank, 20,000, salary category. Bank balance
      goes 50,000 → 70,000. Home month income/expense update.
- [ ] 1.10 Transfer with fee: bKash → Cash, amount 1,000, fee 10.
      bKash goes down by 1,010 (5,000 → 3,990). Cash goes up by 1,000
      only. The transfer is **not** counted as income or expense on
      Home or in Stats.
- [ ] 1.11 Cross-currency transfer: USD wallet → Cash, send 10 USD,
      received amount 1,200 BDT (type the received amount yourself).
      The rate preview shows. USD wallet goes 100 → 90. Cash goes up by
      exactly 1,200 BDT.
- [ ] 1.12 Edit a record (change amount). Both the record and the wallet
      balance change correctly. Edit the transfer from 1.10 once too.
- [ ] 1.13 Duplicate a record from its detail screen. A copy appears and
      the balance moves again. Delete the copy to Trash; balance moves
      back.
- [ ] 1.14 Split expense: one expense of 900 split across two categories
      (600 + 300). The screen shows the remaining amount while you type
      and will not save if the split does not add up to 900. After
      saving, the wallet drops by 900 once (not twice).
- [ ] 1.15 Labels: add a label inside the record editor, save, and see
      the label on the record. Add the same label to another record.
- [ ] 1.16 Template: save a record as a template. Open Templates, tap
      it, the editor opens pre-filled. Save it as a new record. Delete
      the template.
- [ ] 1.17 History: records are grouped by day with day income/expense
      totals. Search by note word, by category, by amount, and by label.
      Each search finds the right record.
- [ ] 1.18 History filters: type chips (Expense/Income/Transfer), period
      chips (Today/Week/Month/6 months/Year/All/Custom range), and
      advanced filters (wallet, category, min/max amount) all work.
      Clear filters and the full list returns.
- [ ] 1.19 Swipe right on a History record = duplicate. Swipe left =
      delete to Trash with an Undo button. Tap Undo; the record and
      balance come back.
- [ ] 1.20 Long-press a record for multi-select. Select 2–3 records.
      Bulk add-label works. Bulk category change works. Bulk delete
      sends them to Trash and Undo restores all of them.
- [ ] 1.21 Trash: open Trash. Deleted records show days left. Restore
      one; it returns to History and the balance moves. ⚠️ Permanently
      delete one test record (only a test record) after the confirmation.
- [ ] 1.22 Delete a category that has records: the app asks where the
      records go (move to another category, or move to Trash). Pick
      "move" and check the records now show the new category.
- [ ] 1.23 Delete a wallet that has records: the app shows the linked
      record count and gives choices (only if empty / records to Trash /
      move records to another wallet). Test with a spare wallet and one
      test record. ⚠️ This deletes/moves that wallet's records — use
      only the spare test wallet.
- [ ] 1.24 Settings → Recalculate balances. It confirms; balances do not
      change (they are always calculated live).

## 2. Monthly cycle, budgets, stats, forecast, health (M3)

- [ ] 2.1 Settings → Monthly cycle: set start day to 1. Home shows the
      cycle chip and days left. Change start day to 15, check Home/
      Stats "this cycle" dates change, then set it back to 1.
- [ ] 2.2 Weekend days setting: Fri/Sat and Sat/Sun options both save.
- [ ] 2.3 Create an overall budget for this cycle (for example 15,000)
      with alert at 80%. Home balance card shows the budget bar,
      percent used, amount left, and "Safe today" daily allowance.
- [ ] 2.4 Create a category budget (for example Food 5,000). The card
      shows safe/warn/over colour correctly. A subcategory expense
      counts toward the parent category budget. A split expense counts
      per split category. A transfer does not count.
- [ ] 2.5 Add test expenses until one budget passes its alert percent.
      An in-app alert banner appears. Push it over 100%; the overspend
      state shows clearly.
- [ ] 2.6 Budget detail: used / remaining / overspent, daily allowance,
      days left, category breakdown, and the records list are correct.
      Close the budget, see it in the closed list, then reopen it.
- [ ] 2.7 Previous/next cycle navigation on the Budgets screen works.
      "Create from last cycle" copies budgets when last cycle has some
      (skip if there is no last cycle yet).
- [ ] 2.8 Smart Budget Plan 50/30/20: open it. It uses average income of
      the previous 3 cycles (with little history it may use equal
      splits — that is expected). Accept with toggles for a few
      categories, or back out without accepting. If you accept, check
      the created budgets, then delete the test ones you do not want.
- [ ] 2.9 Stats tab: period selector (this cycle, last cycle, this
      month, last 3 cycles, this year) changes the numbers. Overview
      cards (income, expense, net, savings rate, avg/day) match your
      test records.
- [ ] 2.10 Donut chart by category with legend. Tap a category slice/row
      and see its records. Expense bars (daily/weekly/monthly),
      cash-flow bars, and balance trend line all draw and are readable
      in light and dark theme.
- [ ] 2.11 Budget vs actual, forecast card, and compare-with-previous
      period show sensible numbers (forecast must not crash or show
      negative days at cycle start).
- [ ] 2.12 Health jar: tap it. The breakdown dialog explains the score
      (savings / budget / debt / emergency parts). Numbers match your
      data. No fake score.
- [ ] 2.13 Home dashboard cards: open the card picker, turn cards
      on/off (budget, forecast, health, top categories, cash flow,
      weekend cap), reorder them. Home follows your choice and it
      survives closing and reopening the app.
- [ ] 2.13b Warranty dashboard card (on by default): Home shows
      every product with remaining-time bar, exact days left, %
      time left and expiry date; expiring-soon/expired colours
      differ. Tap a product -> details + claim helper opens.
      Tap card header -> Warranty screen. Turn Warranty off in
      Dashboard cards, reopen app: stays off. No warranties ->
      honest empty card with Add warranty.
- [ ] 2.14 Weekend cap card appears only if your weekend spending is
      much higher than weekdays. If it does not appear with test data,
      that is correct behaviour, not a bug.

## 3. Bills, planned payments, goals, vault, DPS, notifications (M4)

- [ ] 3.1 Regulars tab shows Bills | Planned | Goals | DPS (and more
      tabs from later milestones; the tab row scrolls sideways).
- [ ] 3.2 Add a monthly bill (for example Internet 1,000, due in 2 days,
      reminder 1 day before). It shows as Upcoming with the right date.
- [ ] 3.3 Add a variable-amount bill. Pay it; the app asks the amount.
      Paying creates an expense record and the wallet drops. Undo the
      payment; the record and balance come back.
- [ ] 3.4 Bill actions: Skip, Unskip, Snooze to tomorrow, Pause, Edit,
      Delete. Status words (Upcoming/Due/Overdue/Paid/Skipped) are
      correct. A bill due on the 31st does not break in a short month.
- [ ] 3.5 Bill insights for the cycle (active, expected, paid, remaining,
      completion %) match what you paid.
- [ ] 3.6 Planned payment, ASK type: create one due today. The app asks
      to confirm or skip. Confirm creates the record; skip creates
      nothing.
- [ ] 3.7 Planned payment, AUTO type: create one due today (small
      amount). It creates the record by itself. Check it in History.
- [ ] 3.8 Goals: create a goal from a preset (for example Laptop,
      target 60,000). Add money from Bank. Bank drops, goal saved amount
      rises, and it is **not** counted as expense in Stats/budgets.
- [ ] 3.9 Withdraw part of the goal money back to a wallet. Wallet rises,
      goal falls, still not income. Try adding more than the wallet has;
      the app blocks it with a clear message.
- [ ] 3.10 Goal card shows progress, needed per month/day, and milestone
      badges at 25/50/75/100%. Cross 25% with a test goal and check the
      milestone shows. Filters (All / In progress / Achieved) work.
- [ ] 3.11 Distribute savings across two goals. The split is proportional
      to remaining need and the total taken from the wallet is exact.
- [ ] 3.12 Delete a test goal: the app asks return-to-wallet or
      keep-as-expense. Test "return" and check the wallet. ⚠️ Deleting
      a goal is final for that goal; use a test goal.
- [ ] 3.13 Savings Vault: deposit money, check vault total and history,
      withdraw part back. Wallet balances move; Stats income/expense
      do not change.
- [ ] 3.14 DPS: create a DPS (installment 2,000, 12 months, rate 8%,
      simple interest, wallet Bank, pay first now). The maturity
      preview shows before you save. After saving, Bank drops by the
      first installment and the schedule shows 12 installments.
- [ ] 3.15 Mark the next DPS installment paid, then undo it. Balance
      moves and comes back. Progress and next due date update.
- [ ] 3.16 DPS quarterly-interest preview: start creating another DPS,
      switch to quarterly, check the maturity preview changes, then
      cancel without saving.
- [ ] 3.17 ⚠️ Early-close a small test DPS. The app shows the computed
      payout first; after confirming, the payout lands in the wallet.
      This closes that DPS for good — use a test DPS only.
- [ ] 3.18 Managed records: find a bill-payment / goal / DPS record in
      History. It cannot be edited or deleted there; the detail screen
      explains where to change it instead.
- [ ] 3.19 Notifications permission, deny path first: if the app asks
      for notification permission, tap "Not now" / Deny. The app still
      works fully. Items still appear in the in-app Notification
      Center. (If you already allowed it earlier, skip to 3.20.)
- [ ] 3.20 Notifications permission, allow path: turn notifications on
      in Settings (the app explains first, then Android asks). Allow it.
      Set the daily reminder to 2 minutes from now and wait; a phone
      notification arrives. Set it back to your normal time (21:00).
- [ ] 3.21 Notification Center: open it from the Home bell. Unread badge
      count is right. Mark all read, clear all, and tap one item to
      deep-link to the right screen.
- [ ] 3.22 Home shows upcoming bills strip and goal cards with real data.
      Forecast in Stats now subtracts remaining planned bills.
- [ ] 3.23 Exact-alarm setting: if Android asks for "Alarms & reminders"
      permission, the Settings screen explains it and can open system
      settings. The app must not crash if you do not grant it
      (reminders may arrive a little late instead).
- [ ] 3.24 Restart the phone (or force-stop and reopen). Reminders are
      still scheduled afterwards; nothing is lost.

## 4. Loans, EMI, credit cards, calculators (M5)

First check the calculator numbers. These are exact:

- [ ] 4.1 Calculators → EMI comparison. Enter principal **100,000**,
      rate **12%**, **12 months**.
      - Reducing: monthly **8,884.88**, total interest **6,618.53**.
      - Flat: monthly **9,333.33** (last month 9,333.37), total
        interest **12,000.00**.
      Both must match to the poisha.
- [ ] 4.2 Other calculators open and calculate: loan interest, early
      settlement estimator, DPS maturity, savings-goal needed per
      month/day. DPS numbers match the DPS preview from 3.14 for the
      same inputs.
- [ ] 4.3 Loan taken (reducing): create a loan you took — principal
      100,000, reducing, 12%, 12 months, wallet Bank, affects-wallet ON.
      Preview shows monthly 8,884.88 and total interest 6,618.53 before
      you save. After saving, Bank rises by 100,000 and it is not
      counted as income.
- [ ] 4.4 Loan detail: outstanding, progress, principal-vs-interest bar,
      schedule, and timeline are correct. Add a payment of 8,884.88.
      It splits into interest + principal, Bank drops by 8,884.88, the
      interest part is an expense, the principal part is not.
- [ ] 4.5 Try to pay more than the remaining balance. The app blocks it
      with "Payment exceeds remaining balance" (or the same message in
      Bangla). Nothing is saved.
- [ ] 4.6 Loan given (flat): create a loan you gave — principal 100,000,
      flat, 12%, 12 months. Monthly shows 9,333.33. Wallet drops by
      100,000, not counted as expense. Record a repayment; interest part
      is income, principal part is not.
- [ ] 4.7 Ledger-only loan: create a small loan with affects-wallet OFF.
      No wallet balance changes and no record appears in History.
- [ ] 4.8 Processing fee: start a loan with a fee, once "upfront" and
      once "in first bill", and check the preview difference. Cancel
      without saving, or save and delete the test loan.
- [ ] 4.9 Add-more on a loan raises outstanding. Early settlement shows
      the summary first (prorated interest, any fee), and after
      confirming, remaining installments are cancelled.
- [ ] 4.10 Loan terms lock: after creation you can edit name/type/note,
      but principal/interest/duration cannot be changed.
- [ ] 4.11 ⚠️ Delete a test loan. The confirmation says its records are
      also deleted. After deleting, wallet balances are back to what
      they were before that loan.
- [ ] 4.12 Loans tabs Given / Taken / Paid sort loans correctly. Contact
      loans view groups loans by the same person.
- [ ] 4.13 Credit card: make a CARD wallet, add card profile (limit
      100,000, billing day, due day, minimum-due percent/floor). Spend
      10,000 from the card. Current due shows 10,000, utilization 10%,
      available credit 90,000, minimum due is correct.
- [ ] 4.14 Spend until utilization passes 80% on a test card (or lower
      the limit to test). The over-80% warning shows.
- [ ] 4.15 Pay card bill from Bank (for example 4,000). Due drops to
      6,000, Bank drops by 4,000, and it is not counted as expense.
      Try paying more than the due; the app warns.
- [ ] 4.16 Card expense → EMI conversion: convert a card expense to EMI
      (tenure, flat/reducing, rate, fee choice, pay-from wallet).
      Preview and schedule show first. After converting, the card due
      drops by the principal and the original expense is locked with an
      EMI badge in History.
- [ ] 4.17 EMI tab in Regulars lists the EMI plan and also "Loan
      schedules" linking to loan detail. Mark an EMI installment paid;
      wallet drops (principal part not expense, interest/fee part
      expense). Undo it; everything comes back.
- [ ] 4.18 Unlink the EMI conversion before any paid installment (on a
      test plan). The conversion reverses and the original expense is
      editable again. Early-settle a test EMI plan; remaining
      installments cancel.
- [ ] 4.19 Stats debt overview is real: % of debt paid, lent outstanding,
      owe outstanding, card dues, EMI remaining, monthly debt payment,
      debt-to-income. Links to Loans/EMI/Cards work.
- [ ] 4.20 Home debts card appears while debts exist. Health jar debt
      part now uses real debt payments. Forecast subtracts upcoming EMI
      and taken-loan installments due this cycle.
- [ ] 4.21 Debt reminders: an installment due within 3 days produces a
      reminder in the Notification Center (and a phone notification if
      allowed). Tapping it opens the right screen.

## 5. Export, backup/restore, import (M6)

Do the backup tests before any destructive test later in this list.
Keep the backup file and its password safe; you need them again in
sections 6 and 11.

- [ ] 5.1 Settings → Export statement. Period presets (week, month, last
      6 months, year, all time) and custom range work. Wallet and
      category filters work. Preview shows "N entries, income X,
      expense Y" and respects hide-balance.
- [ ] 5.2 Export PDF. Open it. It has: header with app/statement/period/
      generated time and your profile name, per-wallet summary
      (opening/income/expense/closing), per-wallet tables with
      debit/credit/running balance, header row repeated on each page,
      footer with "Page N / M". Numbers match the app.
- [ ] 5.3 Export CSV. Open it (Excel/Sheets). Bangla text shows correctly
      (not broken boxes). Amounts are exact numbers.
- [ ] 5.4 Export XLSX. It opens with Records and Summary sheets, bold
      frozen header, numeric amount cells, Bangla correct.
- [ ] 5.5 Export JSON. It opens as text with structured records and exact
      amounts. (Just check it exists and is readable.)
- [ ] 5.6 Export actions: Open, Share, Save to Downloads, and Save as
      all work. No storage permission popup appears.
- [ ] 5.7 Backup: Settings → Backup and restore. Create a
      password-protected backup (`.bak` file). Use a password you will
      remember for these tests. Save the file somewhere safe (Downloads
      or Drive).
- [ ] 5.8 ⚠️ Wrong-password test: start Restore, pick that backup, type
      a **wrong** password. The app shows a clear error and **nothing
      changes** — balances and records are exactly as before.
- [ ] 5.9 Renamed-file test: pick a wrong file (for example rename a
      photo or a PDF to `.bak`, or just pick a non-backup file). Restore
      rejects it and nothing changes.
- [ ] 5.10 Merge restore: first add one new test record (note "after
      backup"). Restore the backup with the correct password and choose
      **Merge**. Your "after backup" record is still there, and backed-up
      data is present. Counts shown before restoring are sensible.
- [ ] 5.11 ⚠️ **DESTRUCTIVE — Replace restore.** Only after 5.7–5.10 pass
      and you still have the backup file + password. Restore again and
      choose **Replace**, confirm the warning. Data becomes exactly the
      backup: the "after backup" record is gone, balances match the
      backup time. (If you want that record back, re-add it by hand.)
- [ ] 5.12 No-password backup option exists behind a clear warning.
      Read the warning; you do not have to use it.
- [ ] 5.13 Auto backup: pick a folder, set daily, keep-last-N, Wi-Fi-only
      on/off. Tap "Back up now". A backup file appears in that folder,
      status card shows last run, and a Notification Center item
      appears. Remember: restoring settings does not re-enable auto
      backup; you pick the folder again after a restore.
- [ ] 5.14 Import wizard: make a small CSV file (5 rows: date, amount,
      type, category, wallet, note), including one Bangla category name
      and one amount like `1,200.50`. Settings → Import records, pick
      the file.
- [ ] 5.15 Import mapping: delimiter and date format are auto-detected
      (change them once and back). Column mapping guesses English/Bangla
      headers; fix any wrong mapping by hand. Header on/off toggle works.
- [ ] 5.16 Import preview shows the first rows with valid / duplicate /
      error states. Include one row that duplicates an existing record;
      it is marked duplicate. Dry-run summary counts are correct.
- [ ] 5.17 Unknown wallet/category in the file: the wizard offers
      create-or-map. Blank category imports as uncategorized and stays
      editable. Finish the import; records appear in History and
      balances move by the imported amounts.
- [ ] 5.18 Import undo: Recent imports shows the batch with undo for
      24 hours. Undo it; exactly those records disappear and balances
      come back.
- [ ] 5.19 Import an XLSX or JSON export from 5.4/5.5 into the wizard
      (preview only is fine). It reads the file without crashing.
      Cancel before importing duplicates of everything.
- [ ] 5.20 Trash screen shows item count; Backup screen shows purge
      count/last purge. Old trash (30+ days) purges by itself — with
      test data you may only be able to check the counters exist.

## 6. PIN/biometric lock, onboarding, widgets, reset (M7)

⚠️ **Before this section: make a fresh password backup (5.7) and keep the
password.** Onboarding and reset tests at the end of this section delete
data. Do them last, in order.

- [ ] 6.1 Lock is OFF by default: fully close and reopen the app. No PIN
      is asked. Settings → Security shows lock off.
- [ ] 6.2 Set a 4-digit PIN (use a test PIN you remember). Lock timeout
      options: immediately / 30s / 1m / 5m. Set "immediately", leave the
      app, come back: PIN screen appears. Wrong PIN is refused. Correct
      PIN opens the app.
- [ ] 6.3 Failed attempts: enter wrong PIN several times. After the free
      attempts, a lockout countdown appears and grows. Wait it out and
      unlock with the correct PIN. (Do not forget the PIN — there is no
      back door.)
- [ ] 6.4 Biometric: if your fingerprint/face is enrolled, turn biometric
      unlock on. Lock and unlock with fingerprint. Cancel the biometric
      prompt once; PIN entry still works. If nothing is enrolled, the
      app says so clearly instead of crashing.
- [ ] 6.5 Change PIN (needs current PIN), then disable lock (needs PIN).
      After disabling, reopening the app asks nothing.
- [ ] 6.6 Block-screenshots toggle: turn it on, try to screenshot inside
      the app — Android blocks it. Turn it off again.
- [ ] 6.7 Notification/widget deep link while locked: set a PIN again,
      tap a HisabNest notification or widget. The lock shows first;
      after unlocking you land on the right screen. Then disable the
      lock again for the rest of the tests (or keep it, your choice —
      but remember the PIN).
- [ ] 6.8 Widgets: long-press Home screen → Widgets → HisabNest. Add the
      Balance widget and the Quick Add widget.
- [ ] 6.9 Balance widget shows total (or chosen wallet) and spent today.
      Tap it; Home opens. Add an expense in the app; the widget updates.
- [ ] 6.10 Quick Add widget: tap Expense / Income / Transfer circles;
      the record editor opens pre-set to that type. Save one small
      record from the widget path.
- [ ] 6.11 Widget settings (Settings → Widgets): wallet choice, show/hide
      balance, light/dark/system theme. With hide-balance on, widget
      amounts are masked. Pin-from-settings either works or shows a
      graceful message.
- [ ] 6.12 Settings completeness: Profile (name, main currency) saves and
      Home greeting uses your name. About shows version 1.0.0, developer
      Mahdi Imran, support imlab7877@gmail.com, privacy summary.
- [ ] 6.13 ⚠️ **DESTRUCTIVE — onboarding + reset test. DO THIS LAST in
      this section, backup first (5.7).** Only do this if you are ready
      to restore your backup right after. Settings → Reset app data.
      Read the exact deletion list. It asks type-to-confirm (and PIN if
      one is set) and a final confirmation. Cancel once to prove cancel
      works, then do it for real.
- [ ] 6.14 After reset: onboarding appears (fresh install only). Walk it:
      value slides, name + main currency + language + theme, first
      wallet (or add later), Continue as guest, notification rationale,
      dashboard card pick, terms/privacy summary with analytics/ads
      consent toggles OFF by default, success screen. Also test Skip
      exists. Lock is off. Default categories are back.
- [ ] 6.15 ⚠️ Restore your password backup from before the reset
      (Replace). All your test data, wallets, and balances come back.
      The restore does **not** turn on any PIN/lock. Re-pick the
      auto-backup folder if you use it (5.13).
- [ ] 6.16 Close and reopen. No onboarding (you have wallets again), no
      lock, data intact.

## 7. Firebase: guest mode, optional sync (M8)

- [ ] 7.1 Guest mode (no Firebase setup): open Settings → Account (or the
      account screen). The app works fully as guest; sign-in is never
      forced. If `google-services.json` was not added, the screen says
      Firebase is not configured, honestly. Nothing crashes offline:
      turn on airplane mode, use the app, turn it off.
- [ ] 7.2 Analytics and Crashlytics toggles exist and are OFF by default.
      Leave them off unless you choose otherwise.
- [ ] 7.3 Google sign-in is honestly marked as not ready yet (needs
      SHA-1 step) instead of a broken button. (Skip if your build wires
      it up.)
- [ ] 7.4 🔑 **NEEDS YOUR SETUP** — only if you created your Firebase
      project, added `google-services.json` to the repo root, pasted
      `firestore.rules`, and rebuilt: sign up with email/password,
      verification email arrives, sign in, sign out, password reset
      email works, resend verification works.
- [ ] 7.5 🔑 First sync with data on the phone: the app asks Merge /
      Upload / Download and changes nothing until you answer. Choose
      Merge. Sync finishes; last-sync status shows. Sync settings
      (auto-sync on open, Wi-Fi-only, sync settings) save.
- [ ] 7.6 🔑 Conflict: change the same record on the phone and in the
      cloud (Firestore console) with different amounts, then sync. A
      conflict dialog offers keep mine / keep cloud. Pick one and check
      the final amount. PIN/lock/passwords never sync.
- [ ] 7.7 🔑 Remote Config / announcement: if you set `in_app_notice` in
      Firebase console, it lands in the Notification Center. Offline,
      defaults are used and nothing breaks.
- [ ] 7.8 🔑 FCM: send a test announcement from Firebase console; it
      arrives in the Notification Center (and as a phone notification
      if allowed).
- [ ] 7.9 ⚠️🔑 **DESTRUCTIVE — delete account (test account only).**
      Delete account asks password again, offers local keep-or-erase.
      Choose keep-local and confirm your phone data stays. The 24–48h
      cloud purge note shows. Never test this on an account you need.

## 8. AI: no-key local parser, advisor, report, optional key (M9)

Test the no-key path first. It must work with no key and no consent.

- [ ] 8.1 AI hub opens (Settings row, Home AI card, or header star):
      Advisor, Report, Receipt scanner, Text parser, AI settings.
      With no key set, nothing asks you to pay or sign in.
- [ ] 8.2 Text parser, simple: paste `500 taka bazar`. It proposes an
      expense of 500 with a sensible category. Confirm screen lets you
      edit amount/wallet/category before saving. Save it; balance moves.
- [ ] 8.3 Text parser, Bangla: paste a Bangla example like
      `salary pelam 30000` and one with Bangla digits. Amount and type
      (income/expense) are read correctly.
- [ ] 8.4 Text parser, bKash SMS shape: paste a sample bKash cash-out SMS
      (make one up with amount, fee, and balance lines). The parser picks
      the transaction amount — **not** the fee and **not** the remaining
      balance. Confirm before saving; delete the test record after.
- [ ] 8.5 Text parser, ignore cases: paste an OTP message, a
      balance-only message, and a promo/offer message. Each is ignored
      (no record proposed). This is a must-pass safety test.
- [ ] 8.6 Advisor without key: ask a question (use a suggestion chip).
      You get on-device insights (top category, savings rate, forecast,
      weekend cap) clearly labelled on-device. Numbers match Home/Stats.
- [ ] 8.7 Report without key: generate the report. Sections show with
      your real numbers. Copy and Share work.
- [ ] 8.8 Receipt scanner without key: pick a receipt photo. You get the
      photo plus a manual form. Save; the record is created. The screen
      warns never to scan cards/credentials. No camera permission popup
      (photo picker / camera app is used).
- [ ] 8.9 AI settings without key: model speed (Balanced/Deep/Complex),
      custom model field, consent state, data-sharing explanation, and
      usage count are visible. No key is shown anywhere in plain text.
- [ ] 8.10 🔑 **NEEDS YOUR SETUP** — only with your own free Gemini key
      (see `AI-SETUP.md`): paste the key in AI settings. It shows masked.
      Data-sharing consent is asked before the first AI call; refuse
      once and confirm no call is made, then allow.
- [ ] 8.11 🔑 Advisor with key: ask "Where did my money go this cycle?"
      The answer uses your totals. Copy, regenerate, like/dislike,
      report (with reasons), and clear chat all work. Disclaimer footer
      shows. Weekend-cap "Apply to budget" creates/tightens the overall
      budget only if you tap it.
- [ ] 8.12 🔑 Report with key: six sections generate, copy/share work,
      and reopening shows the cached report. Receipt scanner with key:
      scan a clear receipt photo; amount/date/items are read into an
      editable confirm form; fix one field by hand and save.
- [ ] 8.13 🔑 Bad key / offline: turn on airplane mode (or use a wrong
      key on a test) and ask the advisor. You get a friendly error with
      retry, not a crash. Turn airplane mode off.
- [ ] 8.14 Remove the API key in AI settings. AI returns to no-key local
      mode. Confirm a fresh backup file does not contain the key or PIN
      (restore never brings back a key/lock — checked in 6.15).

## 9. Consumables, investments, shopping, invoices, loyalty, receipts, contacts (M10)

- [ ] 9.1 Consumables: Tea/Coffee/Cigarette/Petrol/Octane/Custom are
      seeded once. Set a price for Tea, daily + monthly limits, wallet
      and category. Home quick tile appears for enabled items.
- [ ] 9.2 Tap the Tea tile once = +1 log. A real expense record is
      created and the wallet drops by the price. Long-press for quantity
      (for example 3) and check the total. Undo last log shrinks/removes
      the record and restores the balance.
- [ ] 9.3 Limits: log past 80% of the daily limit (warning band), then
      past 100% (over-limit message). Stats per item and last 7 days
      show. Cigarette-free streak card toggle works if you enable it.
- [ ] 9.4 Fuel with no pump rate set refuses to log (it must not invent a
      price). Set the pump rate, then logging works. Batch setting: with
      it on, one daily summary record per item is created instead of
      many small records.
- [ ] 9.5 FAB → Quick consumable opens the same logging flow. Deleting/
      disabling a consumable is respected after reopening the app (it
      does not come back).
- [ ] 9.6 Investments: create an account with cash, add a holding (kind,
      symbol, quantity, average cost). Update the price by hand.
      Total value, profit/loss (amount + percent), and allocation donut
      including cash are correct. Cash adjust works. No wallet balance
      changes (tracking only, no live prices — that is by design).
- [ ] 9.7 Shopping: create a list, quick-add items with estimated prices,
      check items off (toggle, no checkboxes). Total and checked
      estimates update. Convert checked items to one expense; the
      expense is prefilled and marked items cannot be converted twice.
- [ ] 9.8 Invoice: create one with a client (contact or manual name),
      item lines, tax %, discount, issue/due dates. Totals are exact.
      Status moves draft → sent → partial → paid; overdue shows after
      the due date; cancelled works.
- [ ] 9.9 Invoice PDF: share/open the A4 PDF. Client, items, tax,
      discount, and total are correct and readable.
- [ ] 9.10 Record invoice payment (partial, then the rest). Each payment
      creates a linked income record and the wallet rises. A second full
      payment is refused. Orders: create an order with items and change
      its status; no money record is created.
- [ ] 9.11 Loyalty cards: add a card with a manual number (Code 128).
      Open it full-screen: barcode is big, screen brightness goes to
      maximum, and brightness returns to normal when you close it.
      Another phone/scanner app can read the barcode if you can test it.
- [ ] 9.12 Loyalty EAN-13: enter a 12-digit number; the app completes the
      check digit. Enter a wrong 13-digit number; it is rejected. QR
      generation/scanning is honestly marked not supported.
- [ ] 9.13 Receipts: add a receipt photo (picker or camera). It appears
      in the gallery. Pinch-zoom viewer works. Link it to a record;
      record detail shows the receipt. Unlink works. ⚠️ Deleting a
      receipt removes the photo file too — use a test photo.
- [ ] 9.14 AI scanner photo attach: scan a receipt (8.8/8.12), save, and
      check the photo is attached to the saved record.
- [ ] 9.15 Receipts in backup: make a password backup, restore it
      (Merge is enough), and check receipt photos are still there.
      Receipts do not go to cloud sync (by design).
- [ ] 9.16 Contacts: add/edit/delete a contact (type, phone, email,
      address, colour, favourite). Pick the contact inside the record
      editor; record detail shows it. ⚠️ Deleting a contact unlinks
      records/loans/invoices but does not delete them — check with a
      test contact.
- [ ] 9.17 Places: add/edit/delete a place; pick it in the record editor;
      detail shows it. Labels management: usage counts are right and
      deleting a label does not delete records.
- [ ] 9.18 Regulars → Subscriptions tab shows bills in the Subscriptions
      category with per-cycle total. Settings Life section rows all open
      the right screens. Home consumable tiles and consumables/
      investments/shopping dashboard cards show real data.

## 10. Pay and Track, Magic Rules, bank reconcile, groups (M11)

- [ ] 10.1 Pay and Track is OFF by default. Open it (Automation hub /
      Settings). Education text explains: only selected finance apps,
      on-device only, never uploaded, turn off anytime. Nothing is read
      before you opt in twice.
- [ ] 10.2 Opt-in 1: turn the in-app master switch on. Opt-in 2: tap the
      button to Android notification-access settings and grant access
      there. Come back; the app detects the grant. Turn the master
      switch off and on again to prove you control it.
- [ ] 10.3 Allowlist: seeded finance apps (bKash, Nagad, Rocket, banks,
      etc.) can each be disabled, edited, or deleted. Add one by name +
      package name. Wrong package names simply never match — fix any
      that do not match your installed apps.
- [ ] 10.4 Real detection: with Pay and Track on, do a small real
      transaction in a selected app (for example a small bKash payment)
      so it posts a notification. A **pending review item** appears
      (badge + Notification Center). **No record is created silently.**
      This is the most important test in this section.
- [ ] 10.5 Review dialog: amount/wallet/category are editable (destination
      wallet for transfers). Confirm creates a normal editable record.
      Dismiss another item; no record is created. Changing the category
      offers the "always categorize this payee as…" rule.
- [ ] 10.6 OTP/promo/balance-only notifications from finance apps are
      ignored (no review item). The same notification twice does not
      create two review items (dedupe).
- [ ] 10.7 Auto-create (optional, careful): only if you enable it for one
      app with a max amount and wallet, a transaction at/under the limit
      creates a record directly, and one over the limit still goes to
      review. Turn auto-create back off after testing unless you want it.
- [ ] 10.8 Turn Pay and Track fully off (master switch off and remove
      Android notification access). New finance notifications create
      nothing. A backup restore never re-enables it.
- [ ] 10.9 Magic Rules: create a rule (for example note contains "bazar"
      → set category Food, add a label). Test it against a sample in the
      editor. Then add a real record matching it; category/label are
      applied. The rule shows last-applied time and count.
- [ ] 10.10 Rule conditions/actions: type/category/wallet/amount
      (including BETWEEN)/note contains/payee contains; actions set
      category, add label, append note, set wallet, split percent to a
      goal. Priority order works, disabled rules do nothing, and rules
      do not loop or re-trigger each other.
- [ ] 10.11 Goal split rule: a rule splitting 10% to a goal moves exact
      money to the goal on a new record. Editing that record does not
      move goal money again. Category/wallet/goal actions are skipped
      for transfers.
- [ ] 10.12 Apply to existing records: preview shows the change count
      first. After applying, only category/wallet/note/label change —
      goal splits are never re-run on old records.
- [ ] 10.13 Bank sync shell: it honestly says there is no public API/
      agreement yet, lists BD bank/MFS providers, has **no credential
      fields ever**, and shortcuts to the import wizard (section 5).
- [ ] 10.14 Manual reconcile: pick provider + wallet, enter the bank
      balance, see the exact difference. Create the adjustment record
      (income or expense) and check the wallet now matches. Saved
      history shows the reconciliation.
- [ ] 10.15 Groups: create a group with members (a typed name matching a
      contact links to it). Add a shared expense split equally; shares
      add up exactly to the total. Add one with custom shares; wrong
      sums are refused.
- [ ] 10.16 Who-owes-whom balances and settle-up suggestions are correct.
      Settle up; when you are one side, the optional own income/expense
      record is created only if you choose it. Cloud invite honestly
      explains it needs Firebase sign-in (no fake invites).

## 11. M12 final: Free plan, release build, language, theme, accessibility

- [ ] 11.1 Settings profile card shows **Free** plan with **no ads**.
      There is **no "Go Pro"** button, no paywall, and no locked feature
      anywhere (export PDF/XLSX, AI, sync, everything from sections
      1–10 stays usable).
- [ ] 11.2 No ad appears on any screen during a full walk: Home, History,
      Regulars, Stats, Settings, record editor.
- [ ] 11.3 ⚠️ Release APK test (R8/shrunk build — this can break things
      the debug build does not). First make a fresh password backup
      (5.7). Download `app-release-apk`, unzip, and install it. Note: if
      Android refuses because the signature differs from the debug
      install, do **not** uninstall your data app to force it — report
      it, and test the release APK on a spare phone/emulator or after a
      backup you trust. Never lose your only copy of data for this test.
- [ ] 11.4 Release build opens, migrates/opens the database, and passes a
      quick smoke test: Home balances, add + delete a test record,
      History search, Stats, export PDF, backup create, AI text parser
      (`500 taka bazar`), widgets still update. Any crash here is a
      release blocker — screenshot it.
- [ ] 11.5 `app-release-aab` artifact exists for Play Store upload.
      (You do not install an AAB directly on the phone.)
- [ ] 11.6 Light theme: walk every main screen. Text is readable, cards
      and charts are clear, no white-on-white or black-on-black.
- [ ] 11.7 Dark theme: same walk. Same checks. System theme follows the
      phone setting. Dynamic colour on/off both look correct.
- [ ] 11.8 English: full walk, no Bangla leftovers in UI (your own data
      names are fine). No emoji in UI, toggles for on/off, no checkboxes.
- [ ] 11.9 Bangla: switch language to Bangla. Full walk again — every
      screen translated, numbers and dates readable, no cut-off text on
      buttons/cards, category names in Bangla. Switch back to English.
- [ ] 11.10 Large font: Android Settings → Display → Font size = largest.
      Open HisabNest. Text grows, nothing overlaps or becomes untappable
      on Home, History, record editor, Settings, and dialogs. Set font
      size back to normal.
- [ ] 11.11 TalkBack spot check: turn TalkBack on, swipe through Home and
      the record editor. Buttons, balances, charts (text summary), and
      toggles are announced with sensible labels. Turn TalkBack off.
      (Full TalkBack pass is not required; report anything silent or
      wrongly labelled.)
- [ ] 11.12 Hide balance everywhere: turn hide-balance on. Check Home
      total, wallet stack, wallet detail, History amounts, Stats,
      export preview, Balance widget, and notification text. Amounts are
      masked in all of them. Turn it off; amounts return.
- [ ] 11.13 Final data check: close the app, reopen, restart the phone,
      reopen. Balances, records, budgets, goals, loans, and settings are
      exactly as you left them.
- [ ] 11.14 Final backup: create one last password backup of the tested
      state and store the file + password safely. This is your safety
      copy before Play Store release.

## 12. Warranty tracker (post-M12)

- [ ] 12.1 Settings -> Life -> Warranty opens an empty state; Add
      warranty with product name, purchase date today, 12 months:
      expiry shows exactly one year later, status Active, days left
      about 365.
- [ ] 12.2 Presets 6/12/24/36 and Custom months (try 18) all update
      the expiry date in the editor before saving. Empty product
      name and months 0 show an error and save nothing.
- [ ] 12.3 Add a warranty bought 11 months ago with 12 months:
      status Expiring soon, about 30 days left. Add one bought
      13 months ago with 12 months: Expired. List order: active
      soonest-expiry first, expired last.
- [ ] 12.4 Search by product/brand/shop finds it; Active and
      Expired filters show only those. No match shows a message,
      not a blank screen.
- [ ] 12.5 Attach a warranty-card photo from gallery and from
      camera; thumbnail shows on the card, tap opens full-screen
      photo with pinch zoom. Change and remove photo work.
- [ ] 12.6 Link an expense record from the picker; reopening the
      editor still shows the link. Remove link works.
- [ ] 12.7 Edit purchase date/months: expiry and days left update.
      Delete asks first; cancelling keeps it, confirming removes
      it and its photo.
- [ ] 12.8 Price shows on the card and hides with hide-balance on.
      Reminder switch off: no reminder is scheduled for it.
- [ ] 12.9 Backup with a warranty + photo, restore (merge and
      replace): warranty and photo both come back. A pre-warranty
      (older) backup still restores.
- [ ] 12.10 If Firebase sync is on: warranty row appears on the
      other phone after sync; its photo does not (backup-only),
      and syncing back does not delete this phone's photo.
- [ ] 12.11 Reminder check (needs notification permission): a
      warranty expiring in 7 days reminds at 9:00 that day and on
      the expiry day; tapping it opens the Warranty screen. With
      permission denied it still lands in Notification Center.
- [ ] 12.12 Bangla language + dark theme: Warranty screens fully
      translated, readable, keyboard does not cover Save.

---

## Done — what to send back

- [ ] Send the ticked checklist (or just the failed numbers, for example
      "4.1 pass, 5.8 fail, 10.4 not tested — no bKash transaction yet").
- [ ] For every failure: section number, steps, expected vs actual, and a
      screenshot/recording.
- [ ] For a build failure: the `build-log` artifact zip + screenshot of
      the failed step.
- [ ] Say clearly which optional parts you skipped (Firebase 🔑, Gemini
      key 🔑, release APK signature, TalkBack) so "not tested" is never
      read as "passed".

## Profiles + AI memory
- [ ] Existing data under Personal after update
- [ ] Add Business profile, add wallet+record, switch Personal: separate balances/history/stats
- [ ] Delete empty profile; non-empty delete blocked
- [ ] AI: 'salary 10000 tk bkash a eita add koro' confirm card bKash+Salary; 'ajk salary peyechi bkash a' asks amount, reply 10000 completes
- [ ] AI settings memory view/clear

## 12A. Smart warranty

- [ ] 12A.1 Warranty list top card: "Value protected" equals the sum
      of prices of warranties not yet expired (per currency, never
      mixed), expiring-soon value and active/expiring/expired counts
      match the list. Turn Hide balance on: amounts hide.
- [ ] 12A.2 Filters All / Active / Expiring / Expired each show only
      matching warranties (expiring = 30 days or less left). Sort
      Expiry soon / Expiry late / Newest / Price high / Name reorder
      the list correctly. Search finds a word that is only in a note.
- [ ] 12A.3 🔑 With a Gemini key + consent: Add warranty, attach a
      clear receipt photo (gallery, then camera), tap "Scan receipt
      and auto-fill": product/shop/purchase date/price fill from the
      receipt and a "check every field" message shows. Nothing is
      saved until you tap Save; edit one filled field and save —
      your edited value is what stays.
- [ ] 12A.4 Without a Gemini key (or consent declined): scan shows a
      friendly error/consent dialog and the form stays fully manual;
      no crash, nothing saved.
- [ ] 12A.5 Scan a receipt in another currency than the warranty
      currency: price is not filled and the message explains why.
- [ ] 12A.6 Link suggestion: first save an expense record with the
      same amount and date as a new warranty and the shop name in
      its note. In the warranty editor the record appears under
      "Suggested purchase record" with amount/date/shop reasons;
      tapping it links it and fills only empty fields.
      "Use linked record details" also sets the purchase date.
- [ ] 12A.7 Duplicate guard: add a warranty, then add the same
      product with the same serial (or same shop + same purchase
      day): a duplicate warning shows and Save asks "Save anyway?".
      Cancel keeps editing; Save anyway saves a second warranty.
      Same product name alone (different shop/day, no serial) does
      not warn.
- [ ] 12A.8 Reminder timing: in the editor turn reminders on and
      pick e.g. 14d + 1d only (deselect the rest; the last one
      cannot be deselected). The choice survives closing/reopening
      the app and applies to all warranties; a warranty expiring in
      14 days reminds at 9:00 that day, not at 30/7 days.
- [ ] 12A.9 Claim helper (support icon on a card): status/days,
      expiry, shop and serial show. With the shop saved in People
      with a phone (same name), or linked record with that contact,
      Call shop opens the dialer with the number. Without any phone
      it honestly says no shop phone was found. Copy serial and
      Copy claim summary paste correctly elsewhere.
- [ ] 12A.10 Claim helper Share photo / Share summary open the share
      sheet with the photo/summary; photo viewer share button works
      too. Bangla + dark theme: all new warranty text translated
      and readable.

## Final batch checks
- [ ] Loyalty: Scan card, allow camera, scan QR + barcode, duplicate dialog, QR display full-screen; deny camera -> manual entry works.
- [ ] Cloud group: publish firestore.rules, sign in, create group, share code, second account joins, add shared expense, balances correct.
- [ ] AI how-to: "budget kivabe banabo", "warranty kothay", "qr scan kivabe" answers with steps.
- [ ] AI action: "bkash wallet add koro" shows Allow/Cancel card; Cancel does nothing; Allow creates; delete goes to Trash with Undo.
- [ ] Warranty smart: scan auto-fill, claim helper copy serial, reminder timing, duplicate warning.
