# Google Play Setup — Oxtopus

Updated 29 November 2026.

**Oxtopus** is registered in Google Play Console under the personal Lofranco Labs developer account and live on the **Internal testing** track for the owner (`lofranco.francesco@gmail.com`).

- **Package**: `dev.lofrancolabs.oxtopus`
- **Console App ID**: `4975813417592839845`
- **Dashboard**: `https://play.google.com/console/u/0/developers/6260746674436156402/app/4975813417592839845/app-dashboard`
- **Internal Testing Track**: `https://play.google.com/console/u/0/developers/6260746674436156402/app/4975813417592839845/tracks/internal-testing?releaseType=defaultReleases`
- **Internal Testing Opt-In URL**: `https://play.google.com/apps/internaltest/4701011423305252375`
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
