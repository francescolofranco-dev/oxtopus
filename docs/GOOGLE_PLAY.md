# Google Play Setup — Oxtopus

Updated 3 December 2026.

**Oxtopus** is registered in Google Play Console under the personal Lofranco Labs developer account. Release `1.0.31` (version code `31`) is live on **Internal testing** and submitted for Google review on **Closed testing – Alpha** (all 178 countries/regions) to start the 14-day closed test required for Production access.

- **Package**: `dev.lofrancolabs.oxtopus`
- **Console App ID**: `4975813417592839845`
- **Dashboard**: `https://play.google.com/console/u/0/developers/6260746674436156402/app/4975813417592839845/app-dashboard`
- **Internal Testing Track**: `https://play.google.com/console/u/0/developers/6260746674436156402/app/4975813417592839845/tracks/internal-testing?releaseType=defaultReleases`
- **Internal Testing Opt-In URL**: `https://play.google.com/apps/internaltest/4701011423305252375`
- **Closed Testing Opt-In (Web)**: `https://play.google.com/apps/testing/dev.lofrancolabs.oxtopus` *(active once Google approves the Closed testing – Alpha review)*
- **Closed Testing Opt-In (Android)**: `https://play.google.com/store/apps/details?id=dev.lofrancolabs.oxtopus`
- **Default language**: English (United Kingdom), `en-GB`
- **Pricing & audience**: Free app; adults 18 and over
- **Category**: Productivity
- **Tags**: `Finance`, `Personal finance`, `Productivity`, `Travel & local`
- **Support email**: `lofranco.francesco@gmail.com`
- **Website**: `https://lofrancolabs.dev`
- **Privacy policy**: `https://lofrancolabs.dev/privacy.html`

## Saved Declarations & Testers

All **App content** declarations are completed (0 needing attention):
- Privacy policy linked to `https://lofrancolabs.dev/privacy.html`.
- App access: all functionality available without login, account creation, or special access.
- No ads, no advertising ID, no government affiliation, no financial or health features.
- Data safety: encrypted in transit, no data shared with third parties, deletion URL `https://lofrancolabs.dev/privacy.html`; collects only app-functionality data (Anonymous User ID [required], optional Name, optional Email address, optional Photos, optional Device/FCM ID).
- IARC content rating completed (PEGI 3 / ESRB Everyone / All ages).
- **Internal testing testers**: `Internal - Owner` list (`lofranco.francesco@gmail.com`).
- **Closed testing – Alpha**:
  - Countries/regions: All 178 entries (177 countries/regions + Rest of world).
  - Tester lists: `Closed Testing` (104 users) and `Internal - Owner` (1 user); feedback email `lofranco.francesco@gmail.com`.
  - Release `31 (1.0.31)` + all 15 pending store listing / App content changes submitted for review on 3 December 2026.

## Path to Public Production Release

1. Wait for Google Play to approve the **Closed testing – Alpha** review.
2. Have at least **12 testers** opt in via the Closed testing opt-in link and stay opted in continuously for **14 days** (add any new tester emails/Google Group to the Closed testing Testers tab if using a testing service).
3. Complete the **Apply for production** questionnaire on the App Dashboard once the 14-day requirement is satisfied.
4. After Production access is granted, promote the latest verified bundle to **Production** (and optionally set GitHub Actions variable `PLAY_TRACK=production`).

## Store Listing Copy & Artwork

- Store listing copy is maintained in [listing-en-GB.md](play-store/listing-en-GB.md) and synced via Gradle Play Publisher (`app/src/main/play/`):
  - App details: `default-language.txt` (`en-GB`), `contact-email.txt`, `contact-website.txt`
  - Listing text (`listings/en-GB/`): `title.txt`, `short-description.txt`, `full-description.txt`
  - App icon (`listings/en-GB/graphics/icon/icon.png`): `512×512` 24-bit RGB PNG (**Concept 1 — Bold Silhouette**)
  - Feature graphic (`listings/en-GB/graphics/feature-graphic/feature-graphic.png`): `1024×500` 24-bit RGB PNG
  - Phone screenshots (`listings/en-GB/graphics/phone-screenshots/`): 6 × `1080×1920` (`9:16`) cards covering Overview, Zero-Login Link Join, Smart Settlements, 4 Split Modes, Searchable Activity, and Dark Forest-Mint Offline Profile
  - 7-inch tablet screenshots (`listings/en-GB/graphics/tablet-screenshots/`): 4 × `1080×1920` (`9:16`) native tablet captures
  - 10-inch tablet screenshots (`listings/en-GB/graphics/large-tablet-screenshots/`): 4 × `1440×2560` (`9:16`, ≥1080 px per side) native tablet captures
- Vector sources live in `docs/play-store/` (`app-icon.svg`, `feature-graphic.svg`), and ready-to-drop upload bundles are exported to `artifacts/play-store/` and `/Users/fra/oxtopus/play-store/`.
- To sync only the store listing and graphics from the command line once the service account has permission:
  ```zsh
  ./gradlew :app:publishReleaseListing
  ```

## Automated Releases from `main`

Every push to `main` touching app code runs [`.github/workflows/release.yml`](../.github/workflows/release.yml):
1. Runs `./gradlew :app:testDebugUnitTest :app:lintRelease`.
2. Generates `en-GB` release notes from Git commit subjects since the last `play/*` tag.
3. Builds and signs an optimized App Bundle (`./gradlew :app:bundleRelease`) with `versionCode = git rev-list --count HEAD` and `versionName = 1.0.<count>`.
4. Publishes to Google Play via `./gradlew :app:publishReleaseBundle` targeting `PLAY_TRACK` (`internal` by default) with `PLAY_RELEASE_STATUS` (`completed` by default).
5. Tags the commit as `play/<versionCode>`.

### Repository Secrets & Variables

- Secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `PLAY_SERVICE_ACCOUNT_JSON` (`publisher@lofranco-labs-ba7769.iam.gserviceaccount.com`).
- Variable: `PLAY_TRACK=internal` (change to `alpha`, `beta`, or `production` when promoting).
- Local upload keystore is kept strictly outside Git at `/Users/fra/keys/oxtopus-upload.jks` and referenced via ignored `keystore.properties`.

## In-App Tip Jar (Google Play Billing)

The **Buy me a coffee** sheet in **Settings → About** uses Google Play Billing (`com.android.billingclient:billing-ktx:9.2.1`) with three consumable one-time products (consumed immediately after purchase so users can tip multiple times):

| Product ID | Title | Suggested Price |
| --- | --- | --- |
| `dev.lofrancolabs.oxtopus.tip.small` | Small coffee | €1.99 |
| `dev.lofrancolabs.oxtopus.tip.medium` | Large coffee | €4.99 |
| `dev.lofrancolabs.oxtopus.tip.large` | Coffee for the trip | €9.99 |

### Play Console Setup
1. Open **Play Console → Monetize with Play → Products → One-time products** (or **In-app products**).
2. Create and **Activate** all three products using the exact Product IDs above.
3. Ensure **App content → Ads / Payments** remains accurate: tips are strictly voluntary with zero unlocked features or perks.
