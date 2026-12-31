# Implemented Games

Gamey ships with **14 playable mini-games** covering all **7 categories** from the [58-game blueprint](BLUEPRINT_SUMMARY.md). All games follow the [**Design System**](DESIGN_SYSTEM.md): each defines a concise `rulesSummary`, renders gameplay pieces using `LocalGamePalette`, emits tactile feedback via `LocalGameHaptics`, uses the shared `GameHud` with a Quick Rules help trigger, and displays `GameDialogShape` terminal dialogs with `Play Again` / `Done`.

| Game | ID | Category | Mode | Difficulty Tiers | Engine |
| :-- | :-- | :-- | :-- | :-- | :-- |
| **Sudoku** | `sudoku` | Logic & Grid | Solo | 5 (`EASY`–`ULTRA_HARD`) | Grid & Logic (`core/engine/grid`) |
| **Minesweeper** | `minesweeper` | Logic & Grid | Solo | 4 (`EASY`–`EXTRA_HARD`) | Grid & Logic (`core/engine/grid`) |
| **Sliding Puzzle** | `sliding_puzzle` | Logic & Grid | Solo | 4 (`EASY`–`EXTRA_HARD`) | Grid & Logic (`core/engine/grid`) |
| **Water Sort** | `water_sort` | Sorting & Spatial | Solo | 4 (`EASY`–`EXTRA_HARD`) | Pure Kotlin stack/undo engine |
| **Maze Paint** | `maze_paint` | Sorting & Spatial | Solo | 4 (`EASY`–`EXTRA_HARD`) | Grid & Logic (`core/engine/grid`) |
| **Number Slide** | `number_slide` | Merge & Falling-Block | Solo | 4 (`EASY`–`EXTRA_HARD`) | Grid & Logic (`core/engine/grid`) |
| **Number Merge** | `number_merge` | Merge & Falling-Block | Solo | 4 (`EASY`–`EXTRA_HARD`) | Grid & Logic (`core/engine/grid`) |
| **Tic Tac Toe** | `tic_tac_toe` | Board & Strategy | Vs. Bot & Pass & Play | 4 (`EASY`–`EXTRA_HARD`) | Game-Tree Search AI (`core/engine/ai`) |
| **4 in a Row** | `four_in_a_row` | Board & Strategy | Vs. Bot & Pass & Play | 4 (`EASY`–`EXTRA_HARD`) | Game-Tree Search AI (`core/engine/ai`) |
| **Reversi** | `reversi` | Board & Strategy | Vs. Bot & Pass & Play | 4 (`EASY`–`EXTRA_HARD`) | Game-Tree Search AI (`core/engine/ai`) |
| **Solitaire** | `solitaire` | Card & Dice | Solo | 4 (`EASY`–`EXTRA_HARD`) | Card & Deck (`core/engine/cards`) |
| **Memory** | `memory` | Word & Memory | Vs. Bot & Pass & Play | 4 (`EASY`–`EXTRA_HARD`) | Grid & recall-buffer AI |
| **Snake** | `snake` | Arcade & Physics | Solo | 4 (`EASY`–`EXTRA_HARD`) | Physics & Grid (`core/engine/physics`, `grid`) |
| **Flappy Jump** | `flappy_jump` | Arcade & Physics | Solo | 3 (`EASY`–`HARD`) | Physics (`core/engine/physics`) |

---

## 1. Sudoku

- **Package:** `com.gamey.offline.games.logic.sudoku`
- **Files:** `SudokuEngine.kt`, `SudokuGame.kt`, `SudokuScreen.kt`, `SudokuEngineTest.kt`
- **Core Engine:** `core/engine/grid` (`CellPos`, `Grid`, `MutableGrid`)

### Mechanics & Controls
- Standard 9×9 placement puzzle divided into nine 3×3 subgrids; each row, column, and 3×3 box must contain digits `1–9` without repeats.
- Tap any cell to highlight its **row, column, 3×3 box, matching digits, and conflicts**.
- Number pad `1–9` displays remaining digit counts.
- Supports **Notes / pencil marks** (3×3 mini-grid inside cells with auto-clear on valid placement), **Erase**, **Undo stack**, **Hint**, **New Game**, and a live **timer**.
- Victory dialog calls `onScoreRecorded(score, won)` to persist results offline.

### Difficulty Scaling

| Tier | Initial Clues | Notes |
| :-- | :-- | :-- |
| `EASY` | 38–45 | Gentle clue density; ideal for local singles |
| `MEDIUM` | 32–37 | Moderate clue removal |
| `HARD` | 28–31 | Fewer clues requiring deeper elimination |
| `EXTRA_HARD` | 24–27 | Sparse grid; multi-step deduction |
| `ULTRA_HARD` | 17–23 | Minimal clue floor |

### Architecture Notes
- Puzzle generation runs off the main thread on `Dispatchers.Default`.
- Uses a seeded DFS complete-board generator, an MRV (Minimum Remaining Values) backtracking solver, and uniqueness-preserving symmetric clue removal (`countSolutions`).
- Covered by **8 JUnit 4 unit tests** in `SudokuEngineTest.kt` (generation validity, seed determinism, all-tier uniqueness & solvability, protected givens, conflict detection, notes & undo, hint, full solve scoring).

---

## 2. Tic Tac Toe

- **Package:** `com.gamey.offline.games.board.tictactoe`
- **Files:** `TicTacToeEngine.kt`, `TicTacToeGame.kt`, `TicTacToeScreen.kt`, `TicTacToeEngineTest.kt`
- **Core Engine:** `core/engine/ai` (`TurnGameState`, `MinimaxEngine`, `EpsilonGreedyPolicy`)

### Mechanics & Controls
- Classic 3×3 alignment game supporting both **Vs. Bot** and **Pass & Play** modes (per the *Silent Utility* copy rule in [`DESIGN_SYSTEM.md`](DESIGN_SYSTEM.md)).
- Crisp animated X/O strokes, animated winning-line strike-through, turn indicator, session score tally pills, and instant restart/exit controls.
- Calls `onScoreRecorded(score, won)` using `matchScore` upon match completion.

### Difficulty Scaling (Bot AI)

| Tier | AI Behavior |
| :-- | :-- |
| `EASY` | $\epsilon$-greedy: **70% random**, **30% optimal** |
| `MEDIUM` | Takes immediate win or blocks immediate opponent 2-in-a-row; otherwise **40% suboptimal** |
| `HARD` | **90% optimal** Minimax evaluation |
| `EXTRA_HARD` | **Unbeatable** full-depth Minimax search to terminal leaves |

### Architecture Notes
- `TicTacToeState` implements `TurnGameState<Int>` over cells `0..8` with `winningLine`, `isDraw`, and depth-weighted terminal evaluation so the bot prefers faster wins and slower losses.
- Covered by **8 JUnit 4 unit tests** in `TicTacToeEngineTest.kt`, including exhaustive game-tree proofs verifying `EXTRA_HARD` never loses as either `X` or `O` and `MEDIUM` always blocks immediate threats.

---

## 3. Snake

- **Package:** `com.gamey.offline.games.arcade.snake`
- **Files:** `SnakeEngine.kt`, `SnakeGame.kt`, `SnakeScreen.kt`, `SnakeEngineTest.kt`
- **Core Engine:** `core/engine/physics` (`InputBuffer`) & `core/engine/grid` (`CellPos`, `GridDirection`)

### Mechanics & Controls
- Steer the snake in 4 cardinal directions to eat apples, grow, and avoid self-collision (and walls/obstacles on higher tiers).
- Rendered with Jetpack Compose `Canvas` supporting **swipe gestures** and a **toggleable compact D-pad**.
- HUD shows Score, Best, Speed, and Apples with **Pause/Resume**, **Restart**, and a Game Over / Win dialog calling `onScoreRecorded(score, won)`.

### Difficulty Scaling (`SnakeConfig`)

| Tier | Grid | Tick Interval | Walls | Obstacles |
| :-- | :-- | :-- | :-- | :-- |
| `EASY` | 24×24 | 220 ms | Wrap-around | None |
| `MEDIUM` | 20×20 | 140 ms | Solid walls | None |
| `HARD` | 20×20 | 85 ms | Solid walls | 12 pillar obstacles |
| `EXTRA_HARD` | 18×18 | 120 ms → 45 ms (`-2 ms`/apple) | Solid walls | 14 pillar obstacles |

### Architecture Notes
- Models the body with an `ArrayDeque<CellPos>` paired with a `HashSet<CellPos>` for $O(1)$ self-collision detection.
- Uses `InputBuffer<GridDirection>(capacity = 2)` so rapid consecutive direction changes are queued cleanly while rejecting 180° reversals.
- Covered by **6 JUnit 4 unit tests** in `SnakeEngineTest.kt` (difficulty configs, 2-turn buffering & reversal rejection, wrap-around, wall collision, apple growth/score/speed ramp, and reset).

---

## 4. Solitaire (Klondike)

- **Package:** `com.gamey.offline.games.cards.solitaire`
- **Files:** `SolitaireEngine.kt`, `SolitaireGame.kt`, `SolitaireScreen.kt`, `SolitaireEngineTest.kt`
- **Core Engine:** `core/engine/cards` (`Deck`, `Card`, `Rank`, `Suit`, `CardRunValidators`)

### Mechanics & Controls
- Classic 52-card Klondike Solitaire with 7 cascading tableau columns, 4 suit foundations (Ace → King), and stock/waste piles.
- **Tap-to-select & tap-to-place**, plus **double-tap auto-move** (`autoMoveFrom`).
- High-contrast red/black card visuals with rank & suit glyphs on a felt-table Compose UI.
- Action bar includes **Undo**, **Hint** (`findHint`), **Auto-Home** (`findSafeAutoHomeMove`), **Auto-Finish** (`autoCompleteStep`), and **New Deal**.
- Victory dialog calls `onScoreRecorded(score, won)`.

### Difficulty Scaling (`SolitaireConfig`)

| Tier | Stock Draw | Stock Passes |
| :-- | :-- | :-- |
| `EASY` | Draw-1 | Unlimited |
| `MEDIUM` | Draw-1 | Unlimited |
| `HARD` | Draw-3 | Unlimited |
| `EXTRA_HARD` | Draw-3 | **Vegas max 3 passes** |

### Architecture Notes
- Pure-Kotlin engine validating tableau and foundation stacks via `CardRunValidators`.
- Maintains an immutable undo stack for full move reversal.
- Covered by **7 JUnit 4 unit tests** in `SolitaireEngineTest.kt` (52-card layout, difficulty configs, Draw-1 stock & undo, Vegas 3-pass limit, Hard unlimited Draw-3 recycles, placement validation, and hint generation).
