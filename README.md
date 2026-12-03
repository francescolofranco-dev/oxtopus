# Oxtopus

Native **Android** (Kotlin, Jetpack Compose, Room, MVVM) and **iOS** (SwiftUI, SwiftData/JSON store, `OxtopusCore` Swift Package) group & trip expense splitter — designed to work **with zero login or accounts required**.

## Key Features

- **Zero-Login Trip Links (`oxtopus://join?d=...`)**: Share a trip link via any messaging app; friends open it directly, pick their existing name in the trip or enter a new name, and join immediately with no sign-up. Re-shared links merge updates cleanly without duplicating members or expenses.
- **4 Split Modes**: Split **Equally** (with participant checkboxes), **Exact** amounts, **Percentages (`%`)**, or **Share weights (`x`)** using integer-cent precision.
- **Automatic Debt Simplification**: Minimizes group repayments to the fewest transfers (with an option in Profile to switch to direct pairwise balances).
- **Full & Partial Settlements**: Record settlements between any group members and edit or delete expenses at any time.
- **Multi-Currency & Offline-First**: Supports `EUR`, `USD`, `GBP`, `CHF`, and `JPY`, Light & Dark forest-mint themes, and stores all data locally in Room SQLite with optional real-time Firebase sync, photo sync, FCM push notifications, and Resend email alerts.

## Backend (Firebase + Resend)

The `functions/`, `firestore.rules`, `storage.rules`, and `firebase.json` files implement the zero-login Firebase backend (Anonymous Auth, Cloud Firestore real-time sync, Cloud Storage for receipts/covers/avatars, Cloud Functions v2, FCM push notifications, and Resend email alerts). See [docs/BACKEND_SETUP.md](docs/BACKEND_SETUP.md) for configuration and deployment steps.

## Build & Verify

### Android
```zsh
./gradlew :app:testDebugUnitTest :app:lintRelease :app:bundleRelease
```

### iOS (`ios/`)
```zsh
cd ios/OxtopusCore && swift test
cd ios && xcodegen generate
```
See [docs/APP_STORE.md](docs/APP_STORE.md) for Apple Developer Portal, APNs, Universal Links, and automated TestFlight / App Store Connect CI.

## Google Play Release

See [docs/GOOGLE_PLAY.md](docs/GOOGLE_PLAY.md) for Play Console configuration, Internal Testing opt-in details, and the automated GitHub Actions release pipeline.
