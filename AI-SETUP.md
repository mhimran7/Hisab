# AI setup (optional) — HisabNest M9

The AI hub works **without any key**: the advisor and report use
on-device insights, the text parser reads Bangladeshi SMS/message
formats on the phone, and the receipt scanner is a manual form.
Nothing leaves your phone in that mode.

If you want answers from Google Gemini, add your **own free API
key**. It takes about two minutes.

## Get a free key

1. Open **aistudio.google.com** in a browser and sign in with your
   Google account.
2. Tap **Get API key** (or "Create API key").
3. Copy the key. It starts with `AIza`.

## Put the key in the app

1. Open HisabNest → **Settings → AI hub → AI settings**.
2. Paste the key and tap **Save**. The app then shows only a masked
   form like `AIza…x7Qp`.
3. Read the data-sharing notice and agree if you are comfortable.
   Nothing is sent to Google before you agree.
4. Pick a model speed: **Balanced Speed** (fast), **Deep
   Reasoning**, or **Complex Logic**. The exact model name can be
   changed in the custom model field if Google renames models.
   Current default model: `gemini-3.8-flash` (the older
   gemini-2.5 models were retired; saved old names migrate
   automatically, and the app retries a fallback model if
   Google reports a model as unavailable).

## Cost

Google AI Studio keys have a **free tier** with daily/minute rate
limits that are plenty for personal use. If you hit the limit, the
app shows a friendly "rate limit" message and the on-device
insights keep working. HisabNest never charges you for AI; any
paid usage would be between you and Google, and only if you enable
billing on your Google project yourself.

## What is sent to Google (only after you agree)

- **Advisor / report:** totals only — cycle income and expense,
  budget used, days left, top categories, daily allowance, last 7
  days totals, goals progress, debts summary. **Never** record
  notes, contact names, wallet names or goal names.
- **Receipt scanner:** the receipt photo, only when you tap
  "Analyze with Gemini". The photo is shrunk to at most 1600px
  first. Never scan bank cards, PINs or passwords.
- **Text parser:** the pasted text, only when you tap "Parse with
  Gemini". The on-device parser never sends anything.

## Your key stays yours

- The key is encrypted with the phone's Keystore and stored only on
  this phone.
- It is **never** in a backup file, cloud sync, logs, or the app
  code. Restoring a backup on a new phone means pasting the key
  again.
- Remove it any time in **AI settings → Remove key**. Resetting the
  app also removes it.
- AI chat and reports are stored on the phone and in your own
  encrypted backup file, but they are **not** cloud-synced.
