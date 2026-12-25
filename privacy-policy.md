# HisabNest Privacy Policy

**Effective date:** 24 December 2026

**Developer:** Mahdi Imran
**App:** HisabNest (`com.hisabnest.app`)
**Contact:** imlab7877@gmail.com

HisabNest is a personal finance app for tracking your own money — wallets,
income, expenses, budgets, bills, savings goals, DPS, loans, and EMI. This
policy explains, in plain language, what data the app handles and what
choices you have.

The short version: **your data stays on your phone by default.** The app
works fully offline as a guest. Nothing is sold, and there are no ads.
Optional online features (account sync, AI) only work if you turn them on.

## 1. Data stored on your device

By default, everything you enter stays on your device:

- Wallets and balances (cash, bank, bKash, Nagad, Rocket, cards, and others)
- Income, expense, and transfer records, categories, labels, and notes
- Budgets, bills, planned payments, goals, DPS, loans, EMI, investments,
  shopping lists, invoices, and similar records you create
- Receipt photos and attachments you choose to add
- App settings such as language (English/Bangla), theme, and reminders

This data is kept in an **encrypted database** (SQLCipher) on your phone.
Android cloud backup for the app is turned off (`allowBackup=false`), so
your records are not copied to Google Drive by Android backup. If you
uninstall the app, its on-device data is deleted unless you first made a
backup file yourself (see section 6). If you set an app PIN or use
biometric lock, that lock information never leaves your device and is
never included in backups or sync.

We, the developer, cannot see your on-device data. There is no developer
server that receives it in guest/offline mode.

## 2. Optional account and sync (Firebase)

Some builds of HisabNest may offer an optional account using Google
Firebase (Authentication, Cloud Firestore, Cloud Messaging, and Remote
Config). This is **optional** — the app is fully usable without an account.

Signing in (Google or email) turns on automatic cloud sync and
backup for that account - the sign-in screen says so before you sign
in, and you can turn auto sync off afterwards in the account screen.
While it is on:

- Your **email address** is used to sign you in.
- The **financial records you entered** (wallets, transactions, budgets,
  and similar data) are stored in your account's cloud database so they
  can sync between your devices. Receipt photos are not synced.
- A **push notification token** for your device is used to deliver
  notifications you asked for.
- Data is **encrypted in transit** (HTTPS/TLS) between the app and
  Firebase.
- Remote Config may be used to deliver app configuration values; it does
  not collect your financial records.

**Cloud groups (optional):** if you sign in and create or join a cloud
group, the group name, your display name, the invite code, and the
shared expenses added to that group (title, amount, currency, who paid
and who it is split between) are stored in Firebase and are visible to
the other members of that group. Anyone who has the group's invite code
can join it and see those shared expenses, so share codes only with
people you trust. Local groups that you do not put in the cloud never
leave your phone. Deleting your account deletes your own synced data;
shared expenses you added to a cloud group may remain visible to that
group's members (delete your own shared expenses first if you want them
gone).

Firebase is a service provided by Google; data stored there is processed
under Google's terms as our service provider. We do not sell this data or
share it for advertising.

**Analytics and crash reporting:** Firebase Analytics and Crashlytics are
**off by default**. They only run if you explicitly turn on consent in the
app settings. If you turn them on, they collect app-usage events and crash
reports to help fix problems. You can turn consent off again at any time.
They never include your financial record contents.

## 3. Optional AI features (your own Gemini key)

HisabNest has optional AI features (advisor, reports, receipt scanning,
and text parsing). They work in two ways:

- **Without a key:** built-in on-device logic is used. Nothing is sent
  anywhere.
- **With your own Google Gemini API key:** if you add your personal Gemini
  API key and use an AI feature, the app sends only what is needed for
  that request to Google Gemini — for advisor/report features this is
  **summary totals (aggregates)**, such as total spending by category for
  a period, not your full record-by-record history. If you scan a receipt,
  the **receipt image you choose** is sent to Gemini so it can read the
  amount and details; images are only sent when you start a scan.

When the online AI answers, the app may learn a pattern on
your device only - a few content keywords from your question and
what kind of question it was - so the on-device AI can answer
similar questions offline. The question and answer text are not
stored as lessons, these patterns never leave your phone, and
clearing AI memory in AI settings forgets them.

Your Gemini API key is stored encrypted on your device. It is never
included in backups or sync, and we never receive it. AI requests go from
your device to Google under your own key and Google's terms. AI features
are off unless you set them up, and you can remove your key at any time.

## 4. Pay and Track (notification access) — opt-in, on-device only

HisabNest offers an optional feature called **Pay and Track**. It is
**off by default** and needs your explicit opt-in plus Android's
notification-access permission.

If you turn it on, the app reads notifications from apps **you select**
(for example, a mobile-banking payment alert), looks for an amount, and
shows a suggested record in a review queue. **Notification content is
processed only on your device and is never uploaded.** Nothing is recorded
until you review and approve the suggestion. If you approve a record and
you also use optional sync (section 2), that approved record syncs like
your other records — the original notification text itself is never sent.
You can turn Pay and Track off, or revoke notification access in Android
settings, at any time.

## 5. Permissions and why they are used

| Permission | Why |
|---|---|
| Notifications (`POST_NOTIFICATIONS`) | Bill, EMI, DPS, budget, and reminder alerts you set |
| Exact alarm (`SCHEDULE_EXACT_ALARM`, optional) | Fire a reminder at the exact time you chose; if you decline, reminders use inexact timing |
| Run at startup (`RECEIVE_BOOT_COMPLETED`) | Re-schedule your reminders after the phone restarts |
| Biometric (`USE_BIOMETRIC`) | Optional fingerprint/face unlock for the app lock |
| Internet (`INTERNET`) | Only for optional features you turn on: account sync, push notifications, and AI with your own key |
| Network state (`ACCESS_NETWORK_STATE`) | Check whether Wi-Fi is available before optional sync/backup actions |
| Notification access (special access, opt-in) | Pay and Track, described in section 4 |
| Camera (`CAMERA`, optional) | Only when you tap **Scan card** on the Loyalty cards screen (QR/barcode) or **Take photo** for a receipt, warranty, or AI photo, inside the app |
| Microphone (`RECORD_AUDIO`, optional) | Only while you speak to the AI Advisor after tapping the mic; speech becomes text handled like typed text |

Loyalty-card scanning happens entirely on your device (CameraX with
Google ML Kit; the barcode model itself is downloaded once by Google
Play services, which may collect its own diagnostics under Google's
privacy policy — no camera image is involved in that download).
Loyalty-scan frames are processed in memory and never saved.
Receipt/warranty/AI photos you take are read on your device
(Google ML Kit text recognition; its model is downloaded once by
Google Play services). A photo is sent to Google Gemini **only**
if you added your own Gemini key and turned on data-sharing
consent; otherwise it stays on your phone. Photos attached to
records stay in the app's private storage. The app asks with an explanation
before the system permission prompt, and you can always type the
card number by hand instead — every other feature works without
camera permission. The scanned code is shown to you for review
before it is saved as a loyalty card, and it then stays in the
app's encrypted database like your other data (and syncs only if
you turned optional sync on).

The app does not ask for your contacts, location, SMS, call logs, or
banking/mobile-banking passwords or PINs. Never enter banking credentials
into HisabNest — it is a record-keeping app, not a banking app. It does
not move money, make payments, give loans, or connect to your bank or
mobile-banking account.

## 6. Backup, export, and import files

You can export your data (for example PDF, CSV, Excel, or JSON) and create
a **password-encrypted backup file** (`.bak`). These files are created
only when you ask, saved where you choose, and controlled by you. Anyone
with your backup file and its password can read it, so keep both safe.
We do not receive copies of your export or backup files. Automatic backup,
if you enable it, writes to a folder you select on your device/storage.

## 7. No ads, no selling of data

This version of HisabNest contains **no advertising** and no ad SDKs, and
no in-app purchases. We do **not sell** your personal data, and we do not
share it with third parties for marketing. If a future version adds ads or
premium features, this policy and the Play Store declarations will be
updated before that version is released.

## 8. Deleting your data and account

- **On-device data:** delete records inside the app, use the app's reset
  option in Settings, or uninstall the app. Uninstalling removes the
  app's local database from your phone.
- **Account/sync data (if you created an account):** use the delete-account
  option in the app, or email **imlab7877@gmail.com** from your account
  email address and ask for deletion. We will delete your account and
  synced data from Firebase.
- **Backup/export files** you saved are yours; delete them wherever you
  stored them.

## 9. Children

HisabNest is made for adults managing their own money. It is not directed
to children, and we do not knowingly collect data from children. If you
believe a child has created an account, contact us at
imlab7877@gmail.com and we will delete it.

## 10. Security

On-device data is stored in an encrypted database. Optional sync data is
encrypted in transit. Backup files are encrypted with a password you set.
No system is perfectly secure, so also protect your phone with a screen
lock and keep your backup password safe.

## 11. Changes to this policy

If this policy changes, the updated version will be published at this same
address with a new effective date. Important changes (for example, adding
ads or new online features) will be reflected here before or when the
version containing them is released.

## 12. Contact

Questions about this policy or your data:

**Mahdi Imran** — imlab7877@gmail.com
