# Shared Core Engines & Plugin Guide

All four shared engines live under `app/src/main/java/com/gamey/offline/core/engine/` and are **100% pure Kotlin** with **zero Android framework imports**. This keeps simulation and search logic fast, deterministic, and directly unit-testable on the JVM with JUnit 4.

---

## 1. Grid & Logic Engine (`core/engine/grid/`)

Used by **Sudoku**, **Snake**, and planned grid/spatial/word games (Petdoku, Nonograms, Shikaku, Minesweeper, Water Sort, Maze Paint, Escape, etc.).

### Files & Key APIs

- **`Grid.kt`**
  - `CellPos(row: Int, col: Int)` — `plus(direction)`, `manhattanDistance(other)`, `chebyshevDistance(other)`.
  - `GridDirection` — 8-way enum (`UP`, `DOWN`, `LEFT`, `RIGHT`, `UP_LEFT`, `UP_RIGHT`, `DOWN_LEFT`, `DOWN_RIGHT`) with `opposite`, plus companion lists `CARDINAL`, `ORDINAL`, `ALL`.
  - `Grid<T>` — immutable 2D grid with `rows`, `cols`, `size`, `isInBounds`, `get`, `getOrNull`, `neighbors`, `rowValues`, `colValues`, `allPositions`, `find`, `findAll`, `count`, `copy`, `toMutableGrid`, `toImmutableGrid`, `map`, and factory helpers `Grid.of` / `Grid.filled`.
  - `MutableGrid<T>` — mutable subclass adding `set`, `fill`, `copy`, `MutableGrid.of`, and `MutableGrid.filled`.
- **`GridAlgorithms.kt`** (`object GridAlgorithms`)
  - `bfs(...)` — breadth-first traversal.
  - `dfs(...)` — depth-first traversal.
  - `shortestPath(...)` — shortest orthogonal/8-way path between cells.
  - `floodFill(...)` — contiguous region discovery.
  - `isConnected(...)` — connectivity check between positions.

**Tests:** `app/src/test/java/com/gamey/offline/core/engine/grid/GridEngineTest.kt`

---

## 2. Physics & Particle Automata Engine (`core/engine/physics/`)

Used by **Snake** and planned arcade/merge titles (Fruit Merge, Sand Fall, Bouncy Ball, Flappy Jump, Tower, Animal Stack, Archery, Darts, Pool, Soccer Pool).

### Files & Key APIs

- **`Geometry2D.kt`**
  - `Vec2(x, y)` — operators (`+`, `-`, `*`, `/`, unary `-`), `dot`, `lengthSquared`, `length`, `normalized`, `distanceSquaredTo`, `distanceTo`, `Vec2.ZERO`.
  - `Aabb(minX, minY, maxX, maxY)` — `width`, `height`, `center`, `contains`, `intersects`, `Aabb.fromCenterSize(...)`.
  - `Circle(center, radius)` — `contains`, `intersects`.
  - `object Collision2D` — `circleCircle`, `aabbAabb`, `circleAabb`.
- **`SimulationLoop.kt`**
  - `FixedTimestepAccumulator(stepSeconds, maxFrameSeconds)` — `advance`, `alpha`, `reset` for deterministic frame-rate-independent updates.
  - `InputBuffer<T>(capacity = 2)` — bounded FIFO queue (`enqueue` with optional `dropConsecutiveDuplicates`, `peek`, `peekLast`, `poll`, `clear`, `toList`, `size`, `isEmpty`, `isFull`) so rapid arcade turns are never dropped.
- **`ParticleAutomaton.kt`**
  - `FallingSandGrid(rows, cols)` — bottom-up cellular automaton (`EMPTY = 0`, `isInBounds`, `get`, `set`, `clear`, `clearCells`, `step(random)`, `findSpanningClusters()` for left-to-right color-cluster clearing).

**Tests:** `app/src/test/java/com/gamey/offline/core/engine/physics/PhysicsEngineTest.kt`

---

## 3. Game-Tree Search AI Engine (`core/engine/ai/`)

Used by **Tic Tac Toe** and planned board/strategy/card AI titles (Chess, Checkers, Reversi, 4 in a Row, Backgammon, Dominoes, Ludo, Guess the Person, Yatzy, Spades, Hearts).

### Files & Key APIs

- **`GameTree.kt`**
  - `interface TurnGameState<Move>` — `currentPlayer`, `isTerminal`, `winner`, `legalMoves()`, `applyMove(move)`, `evaluateFor(player)`, `stateKey(): Any? = null`.
  - `ScoredMove<Move>` — pairs a legal move with its evaluated score.
  - `MinimaxEngine(maxDepth)` — `findBestMove`, `scoreMoves`, `lastNodesEvaluated`.
  - `AlphaBetaEngine(maxDepth = 9, useTranspositionTable = true)` — `findBestMove`, `scoreMoves` (with `moveOrderer` hook), `clearTranspositionTable`, `lastNodesEvaluated`.
- **`DifficultyPolicy.kt`**
  - `AiSearchConfig(maxDepth, epsilon, seed, useAlphaBeta)`.
  - `EpsilonGreedyPolicy(epsilon, random / seed)` — `selectMove`, `choose` for deterministic seeded or randomized blunder injection on lower difficulty tiers.
  - `ChanceOutcome<Move>` & `interface StochasticGameState<Move>`.
  - `ExpectiminimaxEngine(maxDepth = 4)` — `findBestMove`, `scoreMoves`, `lastNodesEvaluated` for stochastic dice/chance games (e.g., Backgammon, Yatzy).

**Tests:** `app/src/test/java/com/gamey/offline/core/engine/ai/AiEngineTest.kt`

---

## 4. Card & Deck Engine (`core/engine/cards/`)

Used by **Solitaire** and planned card titles (Spiderette, Spider Solitaire, FreeCell, Spades, Hearts, Color Cards).

### Files & Key APIs

- **`Card.kt`**
  - `SuitColor` (`RED`, `BLACK`).
  - `Suit` (`SPADES`, `HEARTS`, `DIAMONDS`, `CLUBS`) — `symbol`, `color`, `isRed`, `isBlack`.
  - `Rank` (`ACE(1)` .. `KING(13)`) — `value`, `label`.
  - `Card(rank, suit)` — `color`, `isRed`, `isBlack`, `shortLabel`.
- **`Deck.kt`**
  - `object Shuffler` — seeded or unseeded Fisher-Yates `shuffle` / `shuffled`.
  - `Deck(initialCards)` — `remaining`, `isEmpty`, `draw`, `peek`, `shuffle`, `reset`, `toList`, plus factory builders:
    - `Deck.standard52()`
    - `Deck.double104()`
    - `Deck.spider1Suit()` / `Deck.spider2Suit()` / `Deck.spider4Suit()`
    - `Deck.bySuits(...)`
- **`Hand.kt`**
  - `Hand` — `cards`, `size`, `isEmpty`, `add`, `addAll`, `remove`, `removeAt`, `removeLast`, `clear`, `contains`, `sortBySuitThenRank`, `sortByRank`.
  - `object CardRunValidators` — `canStackDescendingAlternating`, `canStackDescendingSameSuit`, `canStackDescendingAnySuit`, `canStackAscendingSameSuit`, `isDescendingAlternatingRun`, `isDescendingSameSuitRun`, `isDescendingAnySuitRun`, `isAscendingSameSuitRun`.
- **`TrickEvaluator.kt`**
  - `PlayedCard(playerId, card)`.
  - `object TrickEvaluator` — `rankValue`, `winningPlay`, `winningPlayer` (supports lead suit, optional trump suit, and `aceHigh`).

**Tests:** `app/src/test/java/com/gamey/offline/core/engine/cards/CardsEngineTest.kt`

---

## How to Add a New Mini-Game

Adding a game from the [58-game blueprint](BLUEPRINT_SUMMARY.md) requires **zero changes** to `HomeScreen`, `MainActivity`, or `OfflineGameStatsStore`:

1. **Create a feature package** under the matching category folder in `app/src/main/java/com/gamey/offline/games/<category>/<game_name>/`:
   - `logic/` · `spatial/` · `falling/` · `board/` · `cards/` · `word/` · `arcade/`
2. **Build a pure-Kotlin engine** (`<Name>Engine.kt`) reusing `core/engine/{grid,physics,ai,cards}/`. Keep it free of `android.*` and Compose imports so it is fast to test.
3. **Implement `MiniGame`** (`<Name>Game.kt`) as an `object`:
   ```kotlin
   package com.gamey.offline.games.logic.minesweeper

   import androidx.compose.runtime.Composable
   import com.gamey.offline.registry.DifficultyTier
   import com.gamey.offline.registry.GameCategory
   import com.gamey.offline.registry.MiniGame

   object MinesweeperGame : MiniGame {
       override val id = "minesweeper"
       override val title = "Minesweeper"
       override val subtitle = "Flag hidden mines using logic"
       override val category = GameCategory.LOGIC_GRID
       override val rulesSummary =
           "Uncover every safe tile on the board without detonating a mine. Each revealed number shows how many mines touch that tile. Flag suspected mines, deduce safe neighbors, and clear the full grid to win."
       override val supportedDifficulties = listOf(
           DifficultyTier.EASY,
           DifficultyTier.MEDIUM,
           DifficultyTier.HARD,
           DifficultyTier.EXTRA_HARD
       )
       override val supportsVsBot = false
       override val supportsLocal2P = false
       override val supportsMidGameSave = false

       @Composable
       override fun GameScreen(
           difficulty: DifficultyTier,
           vsBot: Boolean,
           onExit: () -> Unit,
           onScoreRecorded: (score: Long, won: Boolean) -> Unit
       ) {
           MinesweeperScreen(difficulty = difficulty, onExit = onExit, onScoreRecorded = onScoreRecorded)
       }
   }
   ```
4. **Build the Compose UI** (`<Name>Screen.kt`) following [**`docs/DESIGN_SYSTEM.md`**](DESIGN_SYSTEM.md):
   - Provide a crisp mechanical **`rulesSummary`** (**30–55 words**).
   - Pull gameplay piece/tile/board colors exclusively from **`LocalGamePalette`** (never dynamic wallpaper colors).
   - Trigger tactile cues via **`LocalGameHaptics`** (`moveSnap`, `invalidAction`, `winComplete`).
   - Use **`GameHud`** with Exit, Title/subtitle, optional Undo, **Quick Rules** help trigger (`Icons.Rounded.HelpOutline`), and Restart.
   - Present end-game results in an `AlertDialog` with **`GameDialogShape`** and **`Play Again`** / **`Done`** actions, calling `onScoreRecorded(score, won)`.
   - Use **zero prohibited copy** (no `"offline"`, `"local"`, `"no Wi-Fi"`, `"ad-free"`, `"free"`, `"daily streak"`, `"HOT!"`, `"NEW!"`; use `"Pass & Play"` instead of `"Local 2P"`).
   - Respect `WindowInsets.safeDrawing` and cancel any coroutine loops on exit.
5. **Register it in `GameRegistry.kt`**:
   Append your `object` to `GameRegistry.games`. `HomeScreen` automatically discovers it, adds its category chip if needed, and tracks high scores and win counts.
6. **Add JVM unit tests** under `app/src/test/java/com/gamey/offline/games/<category>/<game_name>/<Name>EngineTest.kt` and update `docs/BLUEPRINT_SUMMARY.md` and `docs/GAMES.md`.
