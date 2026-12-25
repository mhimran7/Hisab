# Firebase setup for HisabNest (optional cloud sync)

HisabNest works fully offline in guest mode. Firebase only adds
optional account sign-in, cloud sync, announcements, crash reports
and analytics (the last two only if the user turns them on in the
app). Nothing here is required to build or use the app.

Follow these steps once, in order. You need a Google account.
Everything below uses Firebase's free Spark plan.

## 1. Create the Firebase project

1. Open <https://console.firebase.google.com> and sign in.
2. Click **Create a project** (or **Add project**).
3. Name it `HisabNest`. Accept the terms and click **Continue**.
4. Google Analytics: you can leave it enabled (the app only sends
   analytics if the user opts in) or turn it off. Click
   **Create project**, wait, then **Continue**.

## 2. Add the Android app and download google-services.json

1. On the project home page, click the **Android** icon
   (**Add app → Android**).
2. **Android package name:** type exactly `com.hisabnest.app`
   (this must match, letter for letter).
3. App nickname: `HisabNest`. SHA-1: leave empty for now
   (only Google sign-in needs it; see step 8).
4. Click **Register app**.
5. Click **Download google-services.json** and keep the file safe.
6. Click **Next** through the remaining screens, then
   **Continue to console**. (The SDK steps are already done in the
   app code; do not paste anything.)

## 3. Put google-services.json in the GitHub repository

This is how the build picks Firebase up:

1. In your HisabNest GitHub repository root — the same place as
   `HisabNestM8.zip` — upload `google-services.json`.
2. Make sure `.github/workflows/build.yml` is the new M8 version
   (it copies `google-services.json` into the app before building
   and logs whether it found the file).
3. Run **Actions → Build APK**. In `build.log` you should see
   `google-services.json found at repository root`.
4. Install the new APK. Settings → **Account and cloud sync** should
   now show the sign-in form instead of "Cloud is not set up yet".

Without the file, the same build stays a fully offline guest app.
`google-services.json` is not a password; it only identifies your
Firebase project, and the security rules in step 5 protect the data.

## 4. Turn on Email/Password sign-in

1. In the Firebase console left menu: **Build → Authentication**.
2. Click **Get started**.
3. Open the **Sign-in method** tab.
4. Click **Email/Password**, switch **Enable** on, click **Save**.
   (Leave "Email link" off.)

## 5. Create Firestore and paste the security rules

1. Left menu: **Build → Firestore Database**.
2. Click **Create database**.
3. Choose **Start in production mode**, click **Next**.
4. Pick a location close to Bangladesh, for example
   `asia-south1` (Mumbai) or `asia-southeast1` (Singapore).
   This cannot be changed later. Click **Enable**.
5. Open the **Rules** tab. Delete everything there and paste the
   full contents of `firestore.rules` from this project.
6. Click **Publish**.

These rules mean: a signed-in user can read and write only their
own data under `users/{their-id}/...`, nobody else can touch it,
and guests get nothing. If sync ever says "Cloud permission
denied", this step was missed or the rules were not published.

**Important:** whenever `firestore.rules` in the project changes
(for example for cloud groups, section 10), repeat this step:
paste the whole new file over the old rules and click **Publish**
again. The app cannot publish rules for you, and new cloud
features will show "Cloud permission denied" until you do.

## 6. Remote Config (optional values and announcements)

1. Left menu: **Run → Remote Config** (or **Build → Remote Config**
   in older consoles).
2. You do not need to add anything: the app ships safe defaults.
3. To send an in-app announcement later, add a parameter named
   `in_app_notice` with a JSON value like:
   `{"id":"welcome1","title":"Hello","body":"Thanks for using HisabNest"}`
   Change the `id` for each new announcement. Click
   **Publish changes**. It appears in the app's Notification Center.
4. Other parameters the app already understands (all optional):
   `min_supported_version`, `force_update`,
   `group_sharing_enabled`, `bank_sync_enabled`,
   `pay_and_track_enabled`, `ai_enabled`, `investments_enabled`,
   `announcement_channel_enabled`, `max_wallets_free`,
   `max_custom_categories_free`, `credit_card_wallet_free`,
   `extra_currency_wallet_free`, `category_budgets_free`,
   `pdf_export_free`, `excel_export_free`, `csv_json_backup_free`,
   `ads_free`, `gemini_model_fast`, `gemini_model_deep`,
   `gemini_model_complex`.

## 7. Crashlytics, Analytics and Cloud Messaging

- **Crashlytics:** left menu **Run → Crashlytics** (or
  **Quality → Crashlytics**), click **Enable** if asked. Reports
  only arrive from phones where the user turned on
  "Share crash reports" in the app (off by default).
- **Analytics:** nothing to enable in the app; collection only
  happens if the user turns on "Share anonymous usage analytics"
  (off by default). View data under **Analytics** in the console.
- **Announcements by push (FCM):** left menu
  **Run → Messaging** (or **Engage → Messaging**),
  **Create your first campaign → Firebase Notification messages**,
  write title/text, target the app (or the `announcements` topic),
  and send. There is no app server; sending is done from this
  console. The message lands in the app's Notification Center.

## 8. Google sign-in

The app has a **Continue with Google** button (Settings → Account
and cloud sync). On success the Google account's name and photo
fill the profile automatically (Settings header + Account screen).
It needs two one-time console steps:

1. **Add the SHA-1 fingerprint.** Every build now prints it in
   `build.log` under "SHA-1 FINGERPRINTS FOR FIREBASE" (debug key
   for test APKs; release/upload key once the signing secrets
   exist). Copy the DEBUG SHA-1, then Firebase console → project
   settings (gear icon) → **Your apps** → HisabNest →
   **Add fingerprint**, paste, save. Before the Play release, add
   the RELEASE SHA-1 the same way (and later the Play App Signing
   SHA-1 from Play Console → Setup → App integrity).
2. **Enable the Google provider.** Authentication →
   **Sign-in method** → **Google** → Enable → pick a support
   email → Save.
3. **Re-download `google-services.json`** (project settings →
   Your apps → HisabNest → download) and replace the file at the
   repository root. This new copy contains the OAuth web client
   the button needs; without it the button shows "not ready yet".
4. Rebuild (Actions), install, tap **Continue with Google**.

Email sign-in and guest mode keep working regardless.

## 9. Test it

1. Build with `google-services.json` in the repo (step 3), install.
2. Settings → Account and cloud sync → **Create account** with your
   email and a password. Verify the email from your inbox.
3. Tap **Sync now**. First time, choose **Merge both**.
4. In the Firebase console, Firestore → Data: you should see
   `users → (your id) → wallets / records / ...`.
5. Clear app data (or use a second phone), sign in with the same
   account, Sync now → your data comes back.

## 10. Cloud groups (invite code)

Signed-in users can create a cloud group in the app (Groups tab,
**Cloud groups** section), share its 8-letter invite code, and
other signed-in users join with that code to split shared
expenses. This needs no extra console setup beyond the rules:

1. Make sure the **current** `firestore.rules` from this project
   is published (step 5). The cloud-group rules
   (`sharedGroups/...` and `inviteCodes/...`) are part of that
   file; older published rules will make every cloud-group action
   fail with "Cloud permission denied".
2. No new collections or indexes need to be created by hand;
   Firestore creates `sharedGroups` and `inviteCodes` on first use.

How the rules protect groups:

- A group and its expenses are readable/writable only by members.
- Joining works by resolving the exact invite code
  (`inviteCodes/{code}` can be fetched by exact code but never
  listed, so codes cannot be enumerated), then an update that adds
  only the joining user. Anyone who has the code can join, so the
  code should be shared only with trusted people; codes do not
  expire or rotate in this version.
- An expense can be created only by a member, with themselves as
  payer, and deleted only by the payer. Expenses are not editable.
- Guests and signed-out users get nothing; local (on-phone) groups
  never touch Firestore.

To test: sign in on two phones (or two accounts), create a cloud
group on one, share the code, join from the other, add a shared
expense, and check **Who owes whom** on both phones. In the
console, Firestore → Data should show `sharedGroups` and
`inviteCodes` next to `users`.

## What syncs and what never syncs

Syncs: wallets, categories, records, budgets, goals, DPS, bills,
loans, EMI, cards, contacts, templates, trash, and (if enabled)
profile name, currency, theme, cycle day and language.
Never syncs: PIN, app-lock settings, biometric settings, backup
passwords, consent choices, notification inbox.
Cloud groups are separate from sync: only the group name, member
names, invite code and the shared expenses members add are stored
under `sharedGroups/...`, visible to that group's members.
