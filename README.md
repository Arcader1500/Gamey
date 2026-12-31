# Gamey — 100% Offline Mini-Games App

**Gamey** is a self-contained multi-game Android app built with **Kotlin**, **Jetpack Compose**, and **Material 3**. It pairs a distraction-free 4-surface UI ([`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md)) with the modular plugin architecture and 4 shared pure-Kotlin core engines from the **58-game Blueprint**, shipping with 4 playable starter games.

---

## Architecture Highlights

- **Material 3 / Material You UI:** Dynamic Color on Android 12+ with a slate-indigo fallback palette, a dedicated colorblind-safe 8-color semantic game palette (`LocalGamePalette`), `LocalGameHaptics`, a Pre-Game Launch Sheet (`PreGameSheet`), and gameplay statistics tucked cleanly inside Settings.
- **Zero network permissions:** `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` are explicitly omitted from [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml).
- **Zero ads, analytics, or telemetry:** All game generation, AI search, shuffling, scoring, and stats persistence run strictly on-device.
- **Local persistence:** Preferences are stored via `AppPreferencesRepository`, and high scores, wins, play counts, and per-difficulty records are stored via `OfflineGameStatsStore` (`SharedPreferences`, zero-KSP) behind the Room-ready `GameStatsRepository` interface.

---

## Implemented Starter Games

| Game | Category | Mode | Tiers | Engine |
| :-- | :-- | :-- | :-- | :-- |
| **Sudoku** | Logic & Grid | Solo | 5 (`EASY`–`ULTRA_HARD`) | Grid & Logic |
| **Tic Tac Toe** | Board & Strategy | Vs. Bot & Pass & Play | 4 (`EASY`–`EXTRA_HARD`) | Game-Tree Search AI |
| **Snake** | Arcade & Physics | Solo | 4 (`EASY`–`EXTRA_HARD`) | Physics & Grid |
| **Solitaire** | Card & Dice | Solo | 4 (`EASY`–`EXTRA_HARD`) | Card & Deck |

See [`docs/GAMES.md`](docs/GAMES.md) for detailed mechanics, controls, and difficulty scaling tables, and [`docs/BLUEPRINT_SUMMARY.md`](docs/BLUEPRINT_SUMMARY.md) for the full 58-game catalog tracker (4 implemented, 54 planned).

---

## Quick Start

### Prerequisites
- **Android Studio** supporting AGP `9.5.3` / Kotlin `2.3.21`
- **Android SDK** (`compileSdk = 37`, `buildToolsVersion = "36.0.0"`, `targetSdk = 36`, `minSdk = 24`)
- **Gradle** `9.6.0`
- **JDK** 17+ (verified locally with Java 24; targets Java 17 bytecode)

### Build & Run Tests
1. Ensure `local.properties` points to your Android SDK (`sdk.dir=...`).
2. Run unit tests:
   ```bash
   gradle testDebugUnitTest
   ```
3. Compile / build the debug APK:
   ```bash
   gradle assembleDebug
   ```
4. Or open the folder in Android Studio and press **Run** on an emulator or physical device.

---

## Project Structure

```text
Gamey/
├── app/src/main/
│   ├── AndroidManifest.xml          # Zero network permissions
│   ├── res/                         # Strings, themes, adaptive launcher icons
│   └── java/com/gamey/offline/
│       ├── GameyApp.kt              # Application & stats store holder
│       ├── MainActivity.kt          # Compose host & navigation
│       ├── registry/                # GameCategory, DifficultyTier, MiniGame, GameRegistry
│       ├── core/
│       │   ├── ui/                  # Theme, LocalGamePalette, LocalGameHaptics, GameHud, HomeScreen, PreGameSheet, SettingsScreen, StatisticsScreen
│       │   ├── data/                # AppPreferencesRepository, GameStatsRepository, OfflineGameStatsStore
│       │   └── engine/              # Pure-Kotlin shared engines: grid, physics, ai, cards
│       └── games/
│           ├── logic/sudoku/        # SudokuEngine, SudokuGame, SudokuScreen
│           ├── board/tictactoe/     # TicTacToeEngine, TicTacToeGame, TicTacToeScreen
│           ├── arcade/snake/        # SnakeEngine, SnakeGame, SnakeScreen
│           └── cards/solitaire/     # SolitaireEngine, SolitaireGame, SolitaireScreen
├── app/src/test/java/com/gamey/offline/  # JUnit 4 tests for engines & starter games
├── gradle/                          # Version catalog (libs.versions.toml) & wrapper properties
└── docs/                            # Documentation
```

---

## Releases & APK Downloads

Download the latest installable APK from the **[GitHub Releases](https://github.com/Arcader1500/Gamey/releases/latest)** page on this repository.

### Creating a New Release

Push a semantic version tag starting with `v`:

```bash
git tag v1.0.0
git push origin v1.0.0
```

[`.github/workflows/release.yml`](.github/workflows/release.yml) automatically runs unit tests, builds the release APK (stamping `versionName` and `versionCode`), generates release notes from commits since the previous tag, attaches `Gamey-<tag>.apk` + SHA-256 checksum, and publishes a GitHub Release.

- **Optional production signing:** Add `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` as GitHub repository secrets. Without them, CI falls back to debug signing so the released APK stays immediately sideloadable.
- **Local release build (Windows):** Run `./scripts/build-release.ps1 -Tag v1.0.0` to produce the APK, `.sha256`, and `RELEASE_NOTES.md` in `dist/`.

---

## Documentation

- [**Design System & UI/UX Guide**](docs/DESIGN_SYSTEM.md) — Core principles, Material 3 / semantic in-game palette, typography/shape tokens, haptics, 4 UI surfaces, copy rules, and new-game UI checklist.
- [**Architecture**](docs/ARCHITECTURE.md) — Modular Android architecture, 4 UI surfaces, Plugin/Registry pattern, persistence & Room migration path, zero-`INTERNET` policy, and Mermaid diagram.
- [**Core Game Engines & Plugin Guide**](docs/GAME_ENGINES.md) — API reference for the 4 shared pure-Kotlin engines and a step-by-step guide to adding a new mini-game.
- [**Implemented Starter Games**](docs/GAMES.md) — Mechanics, controls, difficulty tables, and test coverage for Sudoku, Tic Tac Toe, Snake, and Solitaire.
- [**Blueprint Summary (58 Games)**](docs/BLUEPRINT_SUMMARY.md) — Difficulty paradigms and implementation status tracker across all 7 categories.
- [**Source Blueprint (Google Doc)**](https://docs.google.com/document/d/1ywj4Y0jQjmJXh0Iiovz83IrgaC7D2OvDmiNO4W7sjS8/edit?usp=drivesdk) — Full original specification.
