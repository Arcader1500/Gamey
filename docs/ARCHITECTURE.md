# Architecture

**Gamey** is a modular, self-contained Android multi-game application built with **Kotlin**, **Jetpack Compose**, and **Material 3**. It implements the plugin/registry architecture from the [58-game Offline Games App Blueprint](BLUEPRINT_SUMMARY.md) and the visual/interaction paradigm in the [Design System](DESIGN_SYSTEM.md), keeping all game logic pure Kotlin (no Android framework dependencies) so engines and game rules are fast to unit test on the JVM.

---

## Technology Stack

| Component | Version / Detail |
| :-- | :-- |
| Gradle | `9.6.0-bin` |
| Android Gradle Plugin (AGP) | `9.5.3` (built-in Kotlin; no `kotlin-android` plugin) |
| Kotlin / Compose Compiler | `2.3.21` |
| Compose BOM | `2026.05.00` (`ui 1.11.1`, `material3 1.4.0`) |
| Material Icons Extended | `1.7.8` |
| AndroidX Core / Activity / Lifecycle | `core-ktx 1.18.0`, `activity-compose 1.13.0`, `lifecycle 2.9.4` |
| Coroutines | `kotlinx-coroutines-android 1.9.0` |
| Unit Testing | `junit:junit:4.13.2` |
| Android SDK | `compileSdk = 37`, `buildToolsVersion = "36.0.0"`, `targetSdk = 36`, `minSdk = 24`, Java 17 bytecode |

---

## High-Level Module Diagram

```mermaid
flowchart TD
    App["GameyApp / MainActivity"] --> Home["Surface 1: HomeScreen"]
    App --> Store["core/data: OfflineGameStatsStore"]
    App --> Prefs["core/data: AppPreferencesRepository"]
    Home --> Registry["registry: GameRegistry"]
    Home --> Sheet["Surface 2: PreGameSheet"]
    Home --> Settings["Surface 4: SettingsScreen"]
    Settings --> Stats["Sub-surface: StatisticsScreen"]
    Settings --> Prefs
    Stats --> Store
    Home --> Store

    Sheet --> GameUI["Surface 3: Active Game Screen<br/>(GameHud + LocalGamePalette + LocalGameHaptics)"]
    Registry --> Sudoku["games/logic/sudoku: SudokuGame"]
    Registry --> TTT["games/board/tictactoe: TicTacToeGame"]
    Registry --> Snake["games/arcade/snake: SnakeGame"]
    Registry --> Solitaire["games/cards/solitaire: SolitaireGame"]

    Sudoku --> Grid["core/engine/grid"]
    TTT --> AI["core/engine/ai"]
    Snake --> Physics["core/engine/physics"]
    Snake --> Grid
    Solitaire --> Cards["core/engine/cards"]
```

---

## Directory Layout

```text
app/src/main/java/com/gamey/offline/
├── GameyApp.kt                 # Application entry point & OfflineGameStatsStore holder
├── MainActivity.kt             # Edge-to-edge Compose host & game navigation state
├── registry/
│   ├── GameCategory.kt         # 7 blueprint category enums
│   ├── DifficultyTier.kt       # 5 difficulty tiers (EASY .. ULTRA_HARD)
│   ├── MiniGame.kt             # Standard plugin contract for all mini-games
│   └── GameRegistry.kt         # Central immutable list & lookup helpers
├── core/
│   ├── ui/
│   │   ├── Color.kt            # M3 slate-indigo fallback palette + 8-color semantic GamePalette
│   │   ├── Type.kt             # GameyTypography (Material 3 scale)
│   │   ├── Shape.kt            # GameyShapes (GameCardShape, PreGameSheetShape, GameDialogShape, PillShape)
│   │   ├── Theme.kt            # GameyTheme, Dynamic Color (API 31+), LocalGamePalette
│   │   ├── Haptics.kt          # LocalGameHaptics (moveSnap, invalidAction, winComplete)
│   │   ├── GameHud.kt          # Surface 3 top bar: Exit, Title/subtitle, Undo, Quick Rules, Restart
│   │   ├── PreGameSheet.kt     # Surface 2 modal bottom sheet: rules, mode, difficulty, Play / Resume
│   │   ├── HomeScreen.kt       # Surface 1: TopAppBar, search, filter chips, adaptive card grid
│   │   ├── SettingsScreen.kt   # Surface 4: appearance, feedback, data actions, Statistics entry
│   │   └── StatisticsScreen.kt # Hidden sub-surface inside Settings: overview & per-game breakdown
│   ├── data/
│   │   ├── AppPreferencesRepository.kt # Theme, Dynamic Color, haptics, sound, last-played options
│   │   ├── GameStatsRepository.kt      # Persistence interface & GameStats data class
│   │   └── OfflineGameStatsStore.kt    # SharedPreferences implementation (zero-KSP)
│   └── engine/
│       ├── grid/               # 2D grids, directions, BFS/DFS, shortestPath, floodFill
│       ├── physics/            # 2D geometry, AABB/circle collisions, fixed timestep, InputBuffer, sand automata
│       ├── ai/                 # TurnGameState, Minimax, Alpha-Beta, Expectiminimax, EpsilonGreedyPolicy
│       └── cards/              # Card, Suit, Rank, Deck/Shuffler, Hand validators, TrickEvaluator
└── games/
    ├── logic/sudoku/           # SudokuEngine, SudokuGame, SudokuScreen
    ├── board/tictactoe/        # TicTacToeEngine, TicTacToeGame, TicTacToeScreen
    ├── arcade/snake/           # SnakeEngine, SnakeGame, SnakeScreen
    └── cards/solitaire/        # SolitaireEngine, SolitaireGame, SolitaireScreen
```

Unit tests mirror the production package tree under `app/src/test/java/com/gamey/offline/`.

---

## UI Surfaces & Design System

The interface follows a flat 4-surface architecture documented in full in [**`docs/DESIGN_SYSTEM.md`**](DESIGN_SYSTEM.md):

1. **`HomeScreen` (Surface 1):** Pinned `TopAppBar` ("Games"), inline search, horizontal category `FilterChip` strip, and an adaptive grid of `GameCardShape` cards. No bottom navigation bar, no badges, and no home-screen stats clutter.
2. **`PreGameSheet` (Surface 2):** `ModalBottomSheet` using `PreGameSheetShape` and `PreGameSheetSpring` presenting the game icon, title, `rulesSummary`, conditional mode (`Vs. Bot` / `Pass & Play`) and difficulty selectors, and **Play** / **Resume** CTAs.
3. **Active Game Screen (Surface 3):** Full-viewport `safeDrawing` canvas topped by `GameHud` (Exit, Title/subtitle, optional Undo, Quick Rules help trigger, Restart) and ending with a `GameDialogShape` dialog (`Play Again` / `Done`).
4. **`SettingsScreen` & `StatisticsScreen` (Surface 4 + Sub-surface):** Theme Mode, Dynamic Color (API 31+), Haptics/Sound toggles, data reset actions, **App Updates** (user-initiated GitHub Releases check, download, and in-app APK install via `core/update/AppUpdateManager`), and the nested **Gameplay Statistics** screen hidden inside Settings.

In-game rendering and tactile cues are provided via CompositionLocals:

- **`LocalGamePalette`** — Dedicated 8-color colorblind-safe semantic palette so gameplay pieces never inherit low-contrast wallpaper colors.
- **`LocalGameHaptics`** — Unified `moveSnap()`, `invalidAction()`, and `winComplete()` triggers gated by the Settings haptics preference.

---

## Plugin / Registry Pattern

Every mini-game is a self-contained feature package implementing `com.gamey.offline.registry.MiniGame`:

```kotlin
interface MiniGame {
    val id: String
    val title: String
    val subtitle: String
    val category: GameCategory
    val rulesSummary: String
    val supportedDifficulties: List<DifficultyTier>
    val supportsVsBot: Boolean
    val supportsLocal2P: Boolean
    val supportsMidGameSave: Boolean

    @Composable
    fun GameScreen(
        difficulty: DifficultyTier,
        vsBot: Boolean,
        onExit: () -> Unit,
        onScoreRecorded: (score: Long, won: Boolean) -> Unit
    )
}
```

### Central Discovery (`GameRegistry`)

`GameRegistry` exposes an immutable `games: List<MiniGame>` along with helpers:

- `findById(id: String): MiniGame?`
- `filterByCategory(category: GameCategory?): List<MiniGame>`
- `availableCategories(): List<GameCategory>`

The dashboard (`HomeScreen`) reads solely from `GameRegistry` — adding a new title requires **no** changes to navigation logic or dashboard UI code.

### Categories & Difficulty Tiers

- `GameCategory`: `LOGIC_GRID`, `SORTING_SPATIAL`, `MERGE_FALLING`, `BOARD_STRATEGY`, `CARD_DICE`, `WORD_MEMORY`, `ARCADE_PHYSICS`
- `DifficultyTier`: `EASY (1)`, `MEDIUM (2)`, `HARD (3)`, `EXTRA_HARD (4)`, `ULTRA_HARD (5)`

---

## Network & Update Permission Policy

> **Developer note:** This section documents an architectural security constraint. Per the *Silent Utility* rule in [`DESIGN_SYSTEM.md`](DESIGN_SYSTEM.md#1-core-design-principles), user-facing UI copy never mentions network status, "offline", or "local".

Gameplay, AI, shuffling, scoring, and persistence run strictly on-device with no background network requests, ads, or analytics. `app/src/main/AndroidManifest.xml` declares only:

- `android.permission.INTERNET` — used **solely** when the user taps **Check for Updates** or **Download & Install** in Settings to fetch the latest release from `https://api.github.com/repos/Arcader1500/Gamey/releases/latest`.
- `android.permission.REQUEST_INSTALL_PACKAGES` — used with `FileProvider` (`res/xml/file_paths.xml`) to launch the Android package installer for the downloaded APK.

All update logic lives in `core/update/` (`AppUpdateModels.kt`, `AppUpdateManager.kt`, `VersionComparatorTest.kt`). `android.permission.ACCESS_NETWORK_STATE` is not requested, and there are no analytics SDKs, ad SDKs, remote font downloads, or background network calls.

---

## Persistence Layer (`AppPreferencesRepository` & `GameStatsRepository`)

User preferences (theme mode, Dynamic Color toggle, haptics, sound effects, and per-game last-played mode/difficulty) are persisted via `AppPreferencesRepository` so `PreGameSheet` automatically restores the player's last selection.

Stats persistence is abstracted behind `GameStatsRepository`:

```kotlin
interface GameStatsRepository {
    val allStats: StateFlow<Map<String, GameStats>>
    fun getStats(gameId: String): GameStats
    fun getDifficultyHighScore(gameId: String, difficulty: DifficultyTier): Long
    fun recordGameResult(gameId: String, difficulty: DifficultyTier, score: Long, won: Boolean)
    fun clearAll()
}
```

The current implementation is `OfflineGameStatsStore`, which uses Android `SharedPreferences` (`gamey_offline_stats`) for zero-KSP, minimal-dependency persistence with a reactive `StateFlow<Map<String, GameStats>>`.

### Key Schema & Room Migration Path

`OfflineGameStatsStore` stores keys in a flat, deterministic namespace:

- `registered_game_ids` (`StringSet`)
- `game_<id>_high_score` (`Long`)
- `game_<id>_wins` (`Int`)
- `game_<id>_played` (`Int`)
- `game_<id>_last_played` (`Long`)
- `game_<id>_diff_<DIFFICULTY>_high_score` (`Long`)

When relational analytics, match replays, or curated SQLite datasets (e.g., Chess Puzzles, Word Guess dictionaries) are added later, a `RoomGameStatsStore` implementing `GameStatsRepository` can drop in directly inside `GameyApp` with a one-time migration reading `registered_game_ids` and populating a `game_stats` Room entity table (`gameId`, `highScore`, `wins`, `gamesPlayed`, `lastPlayedEpochMs`) plus a `difficulty_scores` table (`gameId`, `difficulty`, `highScore`).
