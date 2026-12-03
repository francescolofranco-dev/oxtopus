# Oxtopus Backend Setup & Deployment Guide

Oxtopus uses **Firebase** (Anonymous Auth, Cloud Firestore, Cloud Functions v2, Cloud Storage, and Firebase Cloud Messaging) paired with **Resend** for transactional email notifications.

The Android app remains **offline-first**: Room SQLite is the local source of truth, and if `app/google-services.json` is not present, the app compiles and runs locally without cloud sync. Once `app/google-services.json` is added, real-time trip sync, photo sync, push notifications, and email alerts activate automatically.

---

## 1. Free-Tier Architecture & Cost Safeguards

This backend is designed to stay inside Firebase and Resend free tiers for small/medium usage:

- **Cloud Firestore (Spark / Blaze free quota)**: 1 GiB storage, 50,000 reads/day, 20,000 writes/day, 20,000 deletes/day, 10 GiB/month egress.
- **Cloud Functions v2 (Blaze free quota)**: 2,000,000 invocations/month, 400,000 GB-seconds, 200,000 CPU-seconds, 5 GiB egress. Global options in [`functions/src/index.ts`](../functions/src/index.ts) pin `region: "us-central1"` and `maxInstances: 10`.
- **Cloud Storage (Blaze free-tier US-region bucket)**: 5 GB storage, 1 GB/day download (`us-central1` / `us-east1` / `us-west1`).
  - Client-side JPEG compression + [`storage.rules`](../storage.rules) enforce hard caps: avatars ≤ 512 KB, trip covers ≤ 1 MB, receipts ≤ 2 MB.
  - Downloaded photos are cached once by SHA-256 storage key inside app internal storage to avoid repeat egress.
  - Cloud Functions automatically delete old photos when replaced, soft-deleted, or when a trip is deleted.
- **Firebase Cloud Messaging (FCM)** & **Anonymous Auth**: Free.
- **Resend**: Free tier includes 3,000 emails/month (100 emails/day).

> [!IMPORTANT]
> Deploying **Cloud Functions v2** and **Cloud Storage** requires the Firebase **Blaze** (pay-as-you-go) plan even when usage stays within the free monthly quotas:
> 1. In **Google Cloud Console → Billing → Budgets & alerts**, create a **$1 / €1** monthly budget with alerts at **50%**, **90%**, and **100%**.
> 2. After deploying Cloud Functions, run `firebase functions:artifacts:setpolicy --location us-central1` so Artifact Registry auto-deletes container images older than 1 day and stays within the 0.5 GB free tier.

---

## 2. Firebase Console Setup

1. Create a dedicated Firebase project (or select an existing GCP project such as `lofranco-labs-ba7769`) in the [Firebase Console](https://console.firebase.google.com/).
2. Upgrade to **Blaze** (required for Cloud Functions v2 + Cloud Storage) and configure a Google Cloud Budget Alert.
3. Enable **Authentication → Sign-in method → Anonymous**.
4. Create **Cloud Firestore** (Native mode, `nam5` / `us-central1` recommended for free-tier alignment).
5. Enable **Cloud Storage** in **`us-central1`** (must be a US multi-region/single-region such as `us-central1` for the 5 GB free tier).
6. Register the Android & iOS apps in **Project settings → Your apps**:
   - Android Release package: `dev.lofrancolabs.oxtopus`
   - Android Debug package (optional, for debug builds): `dev.lofrancolabs.oxtopus.debug`
   - iOS Bundle ID: `dev.lofrancolabs.oxtopus` (download `GoogleService-Info.plist` to `ios/Oxtopus/GoogleService-Info.plist`, and upload your APNs `.p8` key under **Cloud Messaging → Apple app configuration** — see [docs/APP_STORE.md](APP_STORE.md)).
7. Download `google-services.json` and save it at:
   - `app/google-services.json` (gitignored — never commit to Git).
   - For GitHub Actions release builds, base64-encode it and save it as the `GOOGLE_SERVICES_JSON_BASE64` repository secret:
     ```zsh
     base64 -i app/google-services.json | pbcopy
     ```

---

## 3. Resend Setup (`notifications@lofrancolabs.dev`)

1. Sign up at [resend.com](https://resend.com/) and add your domain **`lofrancolabs.dev`**.
2. Add the SPF, DKIM, and DMARC DNS records Resend provides to your domain registrar.
3. Create an API key with sending permission.
4. Store the key in Firebase Secret Manager:
   ```zsh
   firebase functions:secrets:set RESEND_API_KEY
   ```
5. Optionally copy `functions/.env.example` to `functions/.env` to override `RESEND_FROM_EMAIL` or `APP_BASE_URL` (e.g. use `Oxtopus <onboarding@resend.dev>` while waiting for DNS verification).

---

## 4. Local Development with Firebase Emulators

1. Install the Firebase CLI if needed:
   ```zsh
   npm install -g firebase-tools
   firebase login
   ```
2. Copy `.firebaserc.example` to `.firebaserc` and put your Firebase project ID inside:
   ```zsh
   cp .firebaserc.example .firebaserc
   ```
3. Build and test Cloud Functions locally:
   ```zsh
   cd functions
   npm install
   npm run build
   npm test
   ```
4. Start the local Firebase Emulator Suite (Auth, Firestore, Functions, Storage, Emulator UI):
   ```zsh
   firebase emulators:start
   ```

---

## 5. Deploy Backend to Firebase

From the repository root:

```zsh
firebase deploy --only firestore:rules,firestore:indexes,storage,functions
```

Right after your first Functions deployment, configure the Artifact Registry cleanup policy so old build container images older than 1 day are automatically deleted (keeping storage inside the 0.5 GB free tier):

```zsh
firebase functions:artifacts:setpolicy --location us-central1
```

---

## 6. Google Play Data Safety Reminder

When shipping a release with `google-services.json` enabled, update **App content → Data safety** in Google Play Console to declare:
- Shared trip data (trip names, expenses, optional receipt/cover/avatar photos) synced via Firebase Firestore/Storage
- Optional email address (if entered by the user for email notifications via Resend)
- Firebase Installation / Anonymous Auth ID & FCM device token for push notifications and sync
- Also update `https://lofrancolabs.dev/privacy.html` to reflect optional cloud sync and notifications.
