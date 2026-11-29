# Oxtopus

Native Android group & trip expense splitter built with Kotlin, Jetpack Compose, Room, and MVVM — designed to work **with zero login or accounts required**.

## Key Features

- **Zero-Login Trip Links (`oxtopus://join?d=...`)**: Share a trip link via any messaging app; friends open it directly, pick their existing name in the trip or enter a new name, and join immediately with no sign-up. Re-shared links merge updates cleanly without duplicating members or expenses.
- **4 Split Modes**: Split **Equally** (with participant checkboxes), **Exact** amounts, **Percentages (`%`)**, or **Share weights (`x`)** using integer-cent precision.
- **Automatic Debt Simplification**: Minimizes group repayments to the fewest transfers (with an option in Profile to switch to direct pairwise balances).
- **Full & Partial Settlements**: Record settlements between any group members and edit or delete expenses at any time.
- **Multi-Currency & Offline-First**: Supports `EUR`, `USD`, `GBP`, `CHF`, and `JPY`, Light & Dark forest-mint themes, and stores all data locally in Room SQLite with automatic cloud backups disabled.

## Build & Verify

```zsh
./gradlew :app:testDebugUnitTest :app:lintRelease :app:bundleRelease
```

## Google Play Release

See [docs/GOOGLE_PLAY.md](docs/GOOGLE_PLAY.md) for Play Console configuration, Internal Testing opt-in details, and the automated GitHub Actions release pipeline.
