# Architecture

**Gamey** is a modular, 100% offline Android multi-game application built with **Kotlin**, **Jetpack Compose**, and **Material 3**. It implements the plugin/registry architecture from the [58-game Offline Games App Blueprint](BLUEPRINT_SUMMARY.md), keeping all game logic pure Kotlin (no Android framework dependencies) so engines and game rules are fast to unit test on the JVM.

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
    App["GameyApp / MainActivity"] --> Home["core/ui: HomeScreen"]
    App --> Store["core/data: OfflineGameStatsStore"]
    Home --> Registry["registry: GameRegistry"]
    Home --> Selector["core/ui: DifficultySelectorDialog"]
    Home --> Store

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
│   │   ├── Color.kt            # High-contrast dark & light palette
│   │   ├── Type.kt             # Material 3 typography scale
│   │   ├── Theme.kt            # GameyTheme composable
│   │   ├── GameHud.kt          # Reusable top bar / HUD for games
│   │   ├── DifficultySelectorDialog.kt # Bottom sheet for difficulty & Vs. Bot / 2P mode
│   │   └── HomeScreen.kt       # Dashboard: OFFLINE badge, summary stats, filter chips, 2-col cards
│   ├── data/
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

## Plugin / Registry Pattern

Every mini-game is a self-contained feature package implementing `com.gamey.offline.registry.MiniGame`:

```kotlin
interface MiniGame {
    val id: String
    val title: String
    val subtitle: String
    val category: GameCategory
    val supportedDifficulties: List<DifficultyTier>
    val supportsVsBot: Boolean
    val supportsLocal2P: Boolean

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

## Zero Network Permission Policy

`app/src/main/AndroidManifest.xml` explicitly omits **all** network permissions:

- No `android.permission.INTERNET`
- No `android.permission.ACCESS_NETWORK_STATE`

There are no analytics SDKs, ad SDKs, remote font downloads, or HTTP clients. All puzzles, AI search, shuffling, scoring, and state persistence execute strictly on-device.

---

## Offline-First Persistence Layer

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
