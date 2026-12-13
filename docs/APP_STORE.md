# App Store & TestFlight Setup — Oxtopus (iOS)

Native SwiftUI iOS app (`ios/`) sharing the same Firebase backend (`functions/`, `firestore.rules`, `storage.rules`) and zero-login invite links (`https://lofrancolabs.dev/o?...`, `oxtopus://join?d=...`) as the Android app.

- **Bundle ID**: `dev.lofrancolabs.oxtopus`
- **Apple Team ID**: `V7R6272L85`
- **App Store Connect App ID**: `6842456560` ([TestFlight](https://appstoreconnect.apple.com/apps/6842456560/testflight/ios))
- **Latest TestFlight Build**: `1.0.42 (42)` (tag `ios/42`)
- **Provisioning Profile**: `Oxtopus App Store` (`Q25927PWC5`)
- **APNs Auth Key**: `Oxtopus APNs` (`Y7WD3RS938`) — uploaded to Firebase Console → Cloud Messaging (`oxtopus-app`, Team ID `V7R6272L85`).
- **Firebase iOS App ID**: `1:45543224321:ios:1f70d270e6b300ff0a3c00` (project `oxtopus-app`)
- **Universal Links**: `https://lofrancolabs.dev/.well-known/apple-app-site-association`
- **Minimum iOS**: `17.0` (iPhone & iPad)
- **Project Generator**: `ios/project.yml` (XcodeGen)
- **Core Swift Package**: `ios/OxtopusCore` (models, domain calculators, `InviteLinkCodec`, `OxtopusLocalStore`, `CloudSyncModels`)
- **Automated CI/CD**: [`.github/workflows/ios-release.yml`](../.github/workflows/ios-release.yml)

---

## 1. Apple Developer Portal Setup

1. **Register App ID**:
   - In [Certificates, Identifiers & Profiles → Identifiers](https://developer.apple.com/account/resources/identifiers/list), create an App ID:
     - **Description**: `Oxtopus`
     - **Bundle ID (Explicit)**: `dev.lofrancolabs.oxtopus`
     - **Capabilities**: enable **Push Notifications** and **Associated Domains**.
2. **Create APNs Auth Key (for Firebase Push)**:
   - Under **Keys**, create a new key with **Apple Push Notifications service (APNs)** enabled.
   - Download `AuthKey_<KEY_ID>.p8`, note the **Key ID** and your **Apple Team ID**.
   - Upload this `.p8` key to **Firebase Console → Project settings → Cloud Messaging → Apple app configuration → APNs Authentication Key**.
3. **Distribution Certificate & Provisioning Profile (for CI TestFlight / App Store)**:
   - Create an **Apple Distribution** certificate (export from Keychain Access as `.p12` with a password).
   - Create an **App Store Connect** provisioning profile for `dev.lofrancolabs.oxtopus` and download the `.mobileprovision` file.
4. **Create App in App Store Connect**:
   - Create a new iOS app in [App Store Connect](https://appstoreconnect.apple.com/) with Bundle ID `dev.lofrancolabs.oxtopus`, Primary Language `English (U.K.)`, SKU `oxtopus-ios`.
   - Create an **App Store Connect API Key** (**Users and Access → Integrations → App Store Connect API**) with **App Manager** role. Download the `AuthKey_<API_KEY_ID>.p8` and note the **Key ID** and **Issuer ID**.

---

## 2. Firebase iOS Registration

1. In **Firebase Console → Project settings → Your apps → Add app → iOS**:
   - **Apple bundle ID**: `dev.lofrancolabs.oxtopus`
   - **App nickname**: `Oxtopus iOS`
2. Download `GoogleService-Info.plist`:
   - For local Xcode builds, place it at `ios/Oxtopus/GoogleService-Info.plist` (gitignored).
   - For GitHub Actions, save it as `GOOGLE_SERVICE_INFO_PLIST_BASE64`:
     ```zsh
     base64 -i ios/Oxtopus/GoogleService-Info.plist | pbcopy
     gh secret set GOOGLE_SERVICE_INFO_PLIST_BASE64
     ```
   - Without `GoogleService-Info.plist`, the iOS app still compiles and runs offline-first.

---

## 3. GitHub Actions Secrets for Automated TestFlight Upload

Every push to `main` touching `ios/**` runs `OxtopusCore` tests and an unsigned iOS Simulator build. When the secrets below are set, CI also archives, signs, uploads to TestFlight, and tags `ios/<buildNumber>`:

```zsh
gh secret set APPLE_TEAM_ID --body "<YOUR_10_CHAR_TEAM_ID>"
gh secret set IOS_DIST_CERT_P12_BASE64 < <(base64 -i dist.p12)
gh secret set IOS_DIST_CERT_PASSWORD --body "<P12_PASSWORD>"
gh secret set IOS_PROVISIONING_PROFILE_BASE64 < <(base64 -i oxtopus.mobileprovision)
gh secret set APP_STORE_CONNECT_API_KEY_ID --body "<API_KEY_ID>"
gh secret set APP_STORE_CONNECT_ISSUER_ID --body "<ISSUER_ID>"
gh secret set APP_STORE_CONNECT_API_KEY_P8_BASE64 < <(base64 -i AuthKey_<API_KEY_ID>.p8)
```

---

## 4. Universal Links (`lofrancolabs.dev`)

Host the following JSON at `https://lofrancolabs.dev/.well-known/apple-app-site-association` (Content-Type `application/json`, no `.json` extension):

```json
{
  "applinks": {
    "apps": [],
    "details": [
      {
        "appID": "<YOUR_TEAM_ID>.dev.lofrancolabs.oxtopus",
        "paths": ["/o", "/o*", "/oxtopus/join*"]
      }
    ]
  }
}
```

---

## 5. App Store Privacy & Listing Checklist

- **Privacy Manifest**: `ios/Oxtopus/Resources/PrivacyInfo.xcprivacy` is bundled (`NSPrivacyTracking = false`).
- **App Privacy (App Store Connect)**:
  - **Data Used for App Functionality (Not Linked to You, Not Used for Tracking)**:
    - *User ID* (Firebase Anonymous Auth UID)
    - *Name* (optional display name)
    - *Email Address* (optional email for Resend notifications)
    - *Photos* (optional avatar, trip cover, and receipt photos)
- **Export Compliance**: `ITSAppUsesNonExemptEncryption = false` is set in `Info.plist`.
- **Store Listing**: Reuse copy from [`docs/play-store/listing-en-GB.md`](play-store/listing-en-GB.md), Support URL `https://lofrancolabs.dev`, Privacy Policy `https://lofrancolabs.dev/privacy.html`.

---

## 6. In-App Tip Jar (StoreKit 2)

The **Buy me a coffee** sheet in **Settings → About** uses StoreKit 2 with three **Consumable** In-App Purchases (finished immediately after verification so users can tip multiple times):

| Product ID | Reference Name | Suggested Price |
| --- | --- | --- |
| `dev.lofrancolabs.oxtopus.tip.small` | Small coffee | €1.99 |
| `dev.lofrancolabs.oxtopus.tip.medium` | Large coffee | €4.99 |
| `dev.lofrancolabs.oxtopus.tip.large` | Coffee for the trip | €9.99 |

### App Store Connect & Developer Portal Setup
1. In **Certificates, Identifiers & Profiles → Identifiers → `dev.lofrancolabs.oxtopus`**, verify **In-App Purchase** capability is enabled.
2. In **App Store Connect → Oxtopus → Monetization → In-App Purchases**, create three **Consumable** IAPs matching the exact Product IDs above, add English (U.K.) display names/descriptions, upload a review screenshot of the **Buy me a coffee** sheet, and set their state to **Ready to Submit**.
3. Attach the three IAPs to the next App Store version submission (note: tips are strictly voluntary with zero unlocked features or perks under Guideline 3.1.1).
