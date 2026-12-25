# HisabNest — Release Guide

Simple step-by-step guide to build the signed release and publish HisabNest
on Google Play. You already did this once for MHUSIQ — this is the same
process, with HisabNest answers.

**App facts**

| Item | Value |
|---|---|
| App name | HisabNest |
| Package name | `com.hisabnest.app` (cannot change after first Play upload) |
| Version | 1.0.0 (versionCode 14, targetSdk 36) |
| Developer | Mahdi Imran |
| Support email | imlab7877@gmail.com |
| Price | Free |
| Ads | **No ads** in this version (no AdMob, no Billing SDK) |
| Category | Finance |

Owner decision: launch completely free with no ads. Ads + premium (premium
removes ads) may come later, like MHUSIQ. When that day comes, you must
update the Ads declaration, Data Safety, and privacy policy first.

---

## 1. Create the upload keystore (Termux, one time only)

Use a **new** keystore for HisabNest — do not reuse the MHUSIQ keystore.
If one key ever leaks, the other app stays safe.

In Termux:

```bash
pkg update && pkg install openjdk-17
keytool -genkeypair -v -keystore ~/hisabnest-upload.jks -alias hisabnest -keyalg RSA -keysize 2048 -validity 10000
```

- It asks for a **keystore password**, then your name / organization /
  city / country (use Mahdi Imran, BD — these are only inside the
  certificate).
- It then asks for a **key password** for alias `hisabnest`. You may press
  Enter to use the same password as the keystore, or set a different one.
  Remember which you chose.

> ⚠️ **Keep `hisabnest-upload.jks` and both passwords safe forever.**
> Keep two copies (for example phone + a pen drive / safe cloud folder).
> Never commit the `.jks` file to GitHub, never upload it anywhere public,
> never share the passwords. GitHub only gets the base64 text as a secret
> (next step). If you lose the keystore *before* the first Play upload,
> just make a new one. After the first upload, losing it means asking
> Google support for an upload-key reset — slow and painful.

## 2. Turn the keystore into base64 text (Termux)

```bash
base64 -w 0 ~/hisabnest-upload.jks > ~/hisabnest-keystore-base64.txt
cat ~/hisabnest-keystore-base64.txt
```

This prints **one very long line** of text. Copy the whole line (long-press
in Termux → copy). No spaces, no line breaks. This text *is* your keystore,
so treat it like a password — paste it only into the GitHub secret below.

## 3. Add the 4 GitHub secrets

In your HisabNest GitHub repository:
**Settings → Secrets and variables → Actions → New repository secret**

Add these four, one by one:

| Secret name | Value |
|---|---|
| `KEYSTORE_BASE64` | The long base64 line from step 2 |
| `KEYSTORE_PASSWORD` | Your keystore password |
| `KEY_ALIAS` | `hisabnest` |
| `KEY_PASSWORD` | Your key password (same as keystore password if you pressed Enter) |

## 4. Final build on GitHub Actions

1. Put the project **ZIP at the repository root**. Delete any old ZIP first,
   so only one ZIP is there.
2. Put `build.yml` at **`.github/workflows/build.yml`** in the repository
   (not inside the ZIP only — Actions reads it from the repo).
3. Optional: if you want Firebase (account + sync), also put
   `google-services.json` at the repository root, next to the ZIP.
   Without it, the app builds as a fully offline guest app. See
   `FIREBASE-SETUP.md`.
4. Commit / push, or go to **Actions → Build APK → Run workflow**.
5. Wait for the green tick. The workflow builds the debug APK, runs the
   unit tests, then builds the release AAB + release APK.
6. Download the artifacts from the finished run:
   - `app-debug-apk` — debug APK for quick testing
   - `app-release-aab` — **this is the file you upload to Play Console**
   - `app-release-apk` — signed release APK, install this on your phone
     and test before uploading
   - `build-log` — always uploaded, success or failure
7. Open `build.log` and check the signing line. You must see:

   ```
   Release signing secrets found; AAB will be signed with the upload key
   ```

   If instead you see `WARNING: no KEYSTORE_BASE64 secret; release AAB/APK
   will be DEBUG-SIGNED...`, the secrets are missing or named wrong.
   Fix step 3 and run again — Play Console will reject a debug-signed AAB.

8. Install `app-release-apk` on your Xiaomi and test the real release
   build once (open app, add a wallet, add a record, check Bangla/English).
   If install fails because the debug version is already installed,
   uninstall the debug one first — different signature. Note: uninstalling
   deletes that copy's local data.

## 5. Create the app in Play Console

1. Play Console → **Create app**.
2. App name: **HisabNest**. Default language: English (United States).
3. **App** (not game), **Free**.
4. Tick the declarations and create.
5. The package name `com.hisabnest.app` is fixed by the first AAB you
   upload. Double-check the AAB is HisabNest's, not MHUSIQ's.

Then work through **Policy → App content** declarations (section 6),
**Store presence → Main store listing** (section 8), and finally the
closed-testing track (section 9). Same order as MHUSIQ.

## 6. Play Console declarations — exact answers

### Ads
**No.** "Does your app contain ads?" → **No**. There is no ad SDK in this
build. (Change this later if you add ads.)

### App access
All functionality is available without special access. **No login is
needed** — the app works fully in guest/offline mode. The optional account
(only if you enabled Firebase) is not required to use any core feature, so
the reviewer needs no test username/password. If the form asks for
instructions, write: "No sign-in required. Open the app and use it as a
guest; all features work offline."

### Content rating
Start the questionnaire and answer honestly; expect a low rating
(Everyone / 3+ style result). Guidance:

- Category: utility / finance / productivity type option.
- Violence, sex, language, controlled substances: **No** to all.
- Gambling: **No** — no real-money gambling, no simulated gambling.
- Real-money trading / investing with real money inside the app: **No** —
  the app only *records* money the user already has; it does not trade,
  invest, lend, or move money.
- Users can interact / share location / share personal info with other
  users: **No** for a guest/offline build. If the uploaded build has
  Firebase enabled, cloud groups let signed-in users share a group name,
  display name and shared expenses with group members, so answer the
  user-interaction / personal-info-sharing questions **Yes** for that
  build and describe cloud groups (invite code, members only).
- Digital purchases: **No** (free, no in-app purchases in this version).

### Target audience
Choose **18 and over**. Reason: this is a money-management app (loans, EMI,
DPS, notification access for payment alerts) made for adults managing their
own finances. Choosing 18+ also keeps you out of the stricter Families
policy. You can revisit this later; starting safe is better.

### Data Safety
Answer for the build you actually upload:

**Case A — guest/offline build (no `google-services.json`):**
- "Does your app collect or share any of the required user data types?"
  → **No.**
- The database is encrypted on the device (SQLCipher), Android cloud
  backup is off (`allowBackup=false`), and nothing is sent to any server.
- One caution: the optional AI features use the *user's own* Gemini API
  key, only if the user adds one and turns AI on. If Google ever asks,
  explain that. If you later promote AI heavily, re-check this section.

**Case B — Firebase enabled (`google-services.json` added):** declare
these, all **optional** (only if the user creates an account / turns the
feature on), collected for **app functionality** (account + sync),
**encrypted in transit: Yes**, **users can request deletion: Yes**
(delete account in the app, or email imlab7877@gmail.com):

| Data type | Why |
|---|---|
| Email address | Optional account sign-in |
| Financial info → Other financial info | The wallets/records/budgets the user enters and chooses to sync |
| Device or other IDs | Firebase Cloud Messaging token for push notifications |
| App interactions + Crash logs | **Only** if the user turns on Analytics/Crashlytics consent (default OFF) — mark optional, purpose Analytics |

- Data **shared** with third parties: **No** (Firebase/Google acts as the
  service provider that stores it for you; data is never sold).
- Security practices: encrypted in transit — Yes; deletion request — Yes.

### Financial features declaration
Play Console → App content → **Financial features**. HisabNest is a
**personal finance management / budgeting / expense-tracking** app only.

- If a "personal finance management" (or similar tracking/budgeting)
  option exists, select only that.
- Do **not** select Loans, Banking, Credit, Payments, or Investing —
  the app does not lend money, hold money, process payments, or connect
  to any bank. "Loans/EMI/DPS" in the app are records the user types in
  about their own real-life loans; bKash/Nagad/Rocket are just wallet
  names the user tracks manually.
- No banking or mobile-banking credentials are ever asked for or stored.
- If only an "Other" option fits, choose it and paste:

  > HisabNest is an offline-first personal finance tracker. Users manually
  > record their own income, expenses, wallets (cash, bank, bKash, Nagad,
  > Rocket), budgets, bills, savings goals, DPS, and loans/EMI they have
  > taken or given in real life. The app does not provide loans, banking,
  > payments, money transfer, or investment services, and never asks for
  > banking credentials. It only helps users keep records and reminders.

### Notification listener (Pay and Track)
HisabNest can optionally read payment notifications (for example a bKash
"money received" alert) and suggest a record. This is **off by default**,
needs double opt-in plus the Android notification-access permission, works
**on-device only**, and never silently creates a record — the user reviews
and approves each suggestion. Notification text is never uploaded.

Google treats notification access as sensitive, so in the declaration
(App content / sensitive-permission form) explain the core feature and be
ready to provide a short demo video, like the MHUSIQ foreground-service
video: record 30–60 seconds showing (1) turning Pay and Track on and
granting notification access, (2) a payment notification arriving,
(3) the suggestion appearing in the review queue, (4) you approving it
into a record. Upload it as an **Unlisted** YouTube video and paste the
link if the form asks.

Suggested explanation text:

> Core feature "Pay and Track" (opt-in, off by default): with the user's
> explicit permission, HisabNest reads payment notifications from apps the
> user selects (e.g. mobile banking) on the device, extracts the amount,
> and shows it in a review queue. Nothing is recorded until the user
> approves it, and notification content is never sent off the device.
> This saves manual entry of everyday payments, which is a core purpose
> of a personal finance tracker. Users can turn it off at any time.

### Exact alarm
The app may request exact-alarm permission so bill, EMI, DPS, and budget
reminders fire at the exact time the user set. It is optional — if the
user says no, reminders still work with inexact timing. If Play Console
asks for a declaration, write:

> HisabNest uses exact alarms only for user-set financial reminders
> (bill due dates, EMI/DPS instalments, planned payments) so the reminder
> arrives at the time the user chose. The permission is optional; without
> it the app falls back to inexact reminders.

### Camera (loyalty-card scan)
The app declares `CAMERA` for one optional feature: scanning the
QR code/barcode on a loyalty card (Loyalty cards → Scan card). It
is asked with an in-app rationale first, scanning is on-device
only (CameraX + ML Kit model downloaded by Play services), no photo is
saved or uploaded, and manual card entry works fully without the
permission. This does not change the Data Safety answers (no data
is collected through the camera). If Play Console asks about the
camera permission, write:

> HisabNest uses the camera only when the user taps "Scan card" on
> the Loyalty cards screen, to read the QR code or barcode on
> their own loyalty card so they do not have to type the number.
> Frames are processed on-device with ML Kit; no
> image is stored, uploaded, or shared. The permission is
> optional — manual entry works without it.

### Microphone (AI Advisor voice command)
The app declares `RECORD_AUDIO` for one optional feature: voice
commands in AI Advisor (mic button in the input row). It is asked
with an in-app rationale first; Android SpeechRecognizer turns
speech into text, which is handled like typed text and still asks
permission before any action. Typing works fully without it. If
Play Console asks, write:

> HisabNest uses the microphone only while the user speaks to the
> AI Advisor after tapping the mic. Speech is converted to text
> and handled like typed text. The permission is optional —
> typing works without it.

### Privacy policy URL
A live privacy policy URL is **required** before you can submit, even for
the offline build. Publish `privacy-policy.md` (same folder as this file)
the same way you did for MHUSIQ — for example a small GitHub Pages repo
`hisabnest-privacy` — then paste the public URL into:
- Store presence → Main store listing → Privacy policy, and
- the Data Safety section if it asks.

Open the URL in a private/incognito window to confirm it loads without
login.

## 7. Store listing

Fill the main store listing from **`store-listing.md`** (same folder):
app name, short + full description (English and Bangla), category
**Finance**, contact email imlab7877@gmail.com, privacy policy URL,
icon, feature graphic, and screenshots. The shot list is in that file.

## 8. Closed testing (same rule as MHUSIQ)

1. Testing → **Closed testing** → create a track (or use the default
   Alpha track).
2. Create a release, upload the signed `app-release-aab`, add release
   notes (for example "First release — HisabNest 1.0.0").
3. Add tester email lists and the countries you want (Bangladesh at
   minimum; add more if you want wider reach).
4. Roll out to closed testing and copy the **opt-in link**.
5. Send the link to your testers. You need **at least 12 testers opted in
   for 14 continuous days** before you can apply for production access —
   arrange **15 testers** as a buffer, like MHUSIQ, because some people
   forget to opt in or uninstall early. Each tester must open the link,
   opt in, and install from Play.
6. Note each tester's join date. After 14 continuous days with 12+
   testers, apply for production access from the dashboard and answer
   Google's questions about your testing.
7. Do not change the release while Google is reviewing it.

## 9. Pre-upload checklist

- [ ] Keystore file + passwords backed up in two safe places; `.jks` not in the GitHub repo
- [ ] 4 GitHub secrets added with exact names
- [ ] Only one ZIP at repo root; `build.yml` at `.github/workflows/build.yml`
- [ ] Decided: Firebase on (`google-services.json` at root) or offline guest build
- [ ] If Firebase is on: current `firestore.rules` pasted into Firebase
  console → Firestore Database → Rules and **Published** (required again
  after any rules change; cloud groups fail with "permission denied"
  until the updated rules are published)
- [ ] Actions run green; unit tests passed
- [ ] `build.log` shows "Release signing secrets found; AAB will be signed with the upload key" (no DEBUG-SIGNED warning)
- [ ] Signed release APK installed and tested on your phone (wallet, record, budget, Bangla/English)
- [ ] Privacy policy published and URL opens publicly
- [ ] Play Console app created: HisabNest, Free, category Finance
- [ ] Declarations done: Ads = No, App access = no login, Content rating, Target audience 18+, Data Safety (Case A or B above), Financial features, notification-listener + exact-alarm explanations ready (demo video if asked)
- [ ] Store listing filled from `store-listing.md`; icon, feature graphic, screenshots uploaded
- [ ] Closed-testing release created with the signed AAB; 15 testers arranged; opt-in link ready to send
- [ ] Join dates will be recorded; 14-day count understood before applying for production

---

*Later, when ads + premium are added: update the Ads declaration, Data
Safety, privacy policy, and store listing first, then ship. Nothing in
this version contains ads or in-app purchases.*
