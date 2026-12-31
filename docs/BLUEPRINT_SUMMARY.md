# Blueprint Summary: 58 Offline Mini-Games

This document summarizes the complete **Offline Games App Blueprint** — a 100% offline, self-contained multi-game Android application spanning **58 titles** across **7 categories**.

- **Source Blueprint:** [Google Doc — Offline Games App Blueprint](https://docs.google.com/document/d/1ywj4Y0jQjmJXh0Iiovz83IrgaC7D2OvDmiNO4W7sjS8/edit?usp=drivesdk)
- **Local Reference Docs:** [Architecture](ARCHITECTURE.md) · [Core Engines](GAME_ENGINES.md) · [Implemented Starter Games](GAMES.md)

---

## Difficulty Scaling Paradigms

All 58 games standardize on **3-to-5 tier progression** (`EASY`, `MEDIUM`, `HARD`, `EXTRA_HARD`, `ULTRA_HARD`), powered by three algorithmic scaling paradigms:

1. **Logic & Puzzle Generation**
   - Scales board/grid dimensions ($N \times M$), symbol/color cardinality, initial clue density, and occlusion (e.g., hidden layers or fog-of-war).
   - Procedurally generated boards are validated by internal headless solvers to guarantee unique, deterministic solution paths without guesswork.
   - Logical deduction depth escalates from local elimination (naked singles, simple overlaps) to multi-step constraint chains (subsets, intersections, X-Wing/forcing chains).

2. **Arcade & Physics Games**
   - Scales continuous real-time parameters rather than discrete logic steps.
   - Axes include kinematic velocities, progressive acceleration curves, gravity, obstacle density, wind vectors, moving targets, and bounding-box / snap tolerances.
   - Spawn rates scale inversely with reaction-time thresholds, tightening the margin for error.

3. **2-Player / Vs. Bot AI**
   - **Perfect-information deterministic games:** Map difficulty to ply depth in Minimax / Alpha-Beta search or playout volume in MCTS, paired with heuristics (mobility, territory, center control, parity).
   - **Imperfect-information & stochastic games:** Scale card-counting arrays, opponent modeling, Expectiminimax dice rollouts, and Determinized ISMCTS.
   - **Blunder injection:** Easy and Medium tiers apply an $\epsilon$-greedy schedule introducing suboptimal moves; Hard/Ultra Hard execute optimal evaluations at maximum depth.

---

## Implementation Status Summary

| Category | Total Games | Implemented | Planned |
| :-- | --: | --: | --: |
| Logic & Grid | 9 | 3 | 6 |
| Sorting & Spatial | 10 | 2 | 8 |
| Merge & Falling-Block | 5 | 2 | 3 |
| Board & Strategy | 10 | 3 | 7 |
| Card & Dice | 8 | 1 | 7 |
| Word & Memory | 5 | 1 | 4 |
| Arcade & Physics | 11 | 2 | 9 |
| **Total** | **58** | **14** | **44** |

> **Implemented Starter Titles (v0.1.0):** **Sudoku**, **Tic Tac Toe**, **Solitaire**, and **Snake**.
> **Added in v0.1.5:** **Minesweeper**, **Sliding Puzzle**, **Water Sort**, **Maze Paint**, **Number Slide**, **Number Merge**, **4 in a Row**, **Reversi**, **Memory**, and **Flappy Jump**.

---

## Master 58-Game Catalog & Tracker

### Logic & Grid (9 Games)

| # | Game | Mode | Tiers | Status | Core Engine |
| --: | :-- | :-- | :-- | :-- | :-- |
| 2 | Petdoku | Solo | 4–5 | Planned | Grid & Logic |
| 7 | Nonograms | Solo | 4–5 | Planned | Grid & Logic |
| 8 | Shikaku | Solo | 4–5 | Planned | Grid & Logic |
| 9 | Matching Numbers | Solo | 3–4 | Planned | Grid & Logic |
| 31 | Cross Sums | Solo | 4–5 | Planned | Grid & Logic |
| 38 | **Sudoku** | Solo | 5 | **Implemented** | Grid & Logic |
| 49 | **Minesweeper** | Solo | 4–5 (4 impl.) | **Implemented** | Grid & Logic |
| 54 | Chess Puzzles | Solo | 4–5 | Planned | Grid & Logic |
| 58 | **Sliding Puzzle** | Solo | 4–5 (4 impl.) | **Implemented** | Grid & Logic |

### Sorting & Spatial (10 Games)

| # | Game | Mode | Tiers | Status | Core Engine |
| --: | :-- | :-- | :-- | :-- | :-- |
| 1 | Nuts and Bolts | Solo | 4–5 | Planned | Grid & Logic |
| 4 | Pointers | Solo | 4–5 | Planned | Grid & Logic |
| 5 | **Maze Paint** | Solo | 3–4 (4 impl.) | **Implemented** | Grid & Logic |
| 10 | Color Blocks | Solo | 3–4 | Planned | Grid & Logic |
| 13 | Escape | Solo | 4–5 | Planned | Grid & Logic |
| 15 | Multi-Color Fill | Solo | 4–5 | Planned | Grid & Logic |
| 17 | **Water Sort** | Solo | 4–5 (4 impl.) | **Implemented** | Grid & Logic |
| 21 | Block Fill | Solo | 4–5 | Planned | Grid & Logic |
| 34 | Color Connect | Solo | 4–5 | Planned | Grid & Logic |
| 41 | Tap Match | Solo | 4–5 | Planned | Grid & Logic / Physics (AABB) |

### Merge & Falling-Block (5 Games)

| # | Game | Mode | Tiers | Status | Core Engine |
| --: | :-- | :-- | :-- | :-- | :-- |
| 12 | Fruit Merge | Solo | 3 | Planned | Physics & Particle |
| 20 | Sand Fall | Solo | 3–4 | Planned | Physics & Particle |
| 30 | **Number Merge** | Solo | 3–4 (4 impl.) | **Implemented** | Grid & Logic |
| 32 | Number Connect | Solo | 3 | Planned | Grid & Logic |
| 44 | **Number Slide** | Solo | 3–4 (4 impl.) | **Implemented** | Grid & Logic |

### Board & Strategy (10 Games)

| # | Game | Mode | Tiers | Status | Core Engine |
| --: | :-- | :-- | :-- | :-- | :-- |
| 11 | Guess the Person | Solo / Vs. Bot / 2P | 3–4 | Planned | Game-Tree Search AI |
| 19 | Dominoes | Vs. Bot / 2P | 3–4 | Planned | Game-Tree Search AI |
| 36 | Ludo | Vs. Bot / 2–4P | 3–4 | Planned | Game-Tree Search AI |
| 40 | **Reversi** | Vs. Bot / 2P | 4–5 (4 impl.) | **Implemented** | Game-Tree Search AI |
| 42 | Sea Battle | Vs. Bot / 2P | 3–4 | Planned | Grid & Logic / AI |
| 45 | **4 in a Row** | Vs. Bot / 2P | 4–5 (4 impl.) | **Implemented** | Game-Tree Search AI |
| 46 | **Tic Tac Toe** | Vs. Bot / 2P | 3–4 (4 impl.) | **Implemented** | Game-Tree Search AI |
| 47 | Backgammon | Vs. Bot / 2P | 4–5 | Planned | Game-Tree Search AI (Expectiminimax) |
| 53 | Chess | Vs. Bot / 2P | 5 | Planned | Game-Tree Search AI |
| 55 | Checkers | Vs. Bot / 2P | 4–5 | Planned | Game-Tree Search AI |

### Card & Dice (8 Games)

| # | Game | Mode | Tiers | Status | Core Engine |
| --: | :-- | :-- | :-- | :-- | :-- |
| 23 | Spades | Vs. Bot (4P) | 3–4 | Planned | Card & Deck / AI |
| 24 | Spiderette | Solo | 3 (1/2/4 Suits) | Planned | Card & Deck |
| 25 | Spider Solitaire | Solo | 3 (1/2/4 Suits) | Planned | Card & Deck |
| 26 | Yatzy | Solo / Vs. Bot / 2P | 3–4 | Planned | Game-Tree Search AI |
| 33 | Color Cards | Vs. Bot (2–4P) | 3–4 | Planned | Card & Deck / AI |
| 35 | FreeCell | Solo | 3–4 | Planned | Card & Deck |
| 37 | **Solitaire** | Solo | 3–4 (4 impl.) | **Implemented** | Card & Deck |
| 39 | Hearts | Vs. Bot (4P) | 3–4 | Planned | Card & Deck / AI |

### Word & Memory (5 Games)

| # | Game | Mode | Tiers | Status | Core Engine |
| --: | :-- | :-- | :-- | :-- | :-- |
| 27 | Word Finder | Solo | 3–4 | Planned | Grid & Logic / Local SQLite |
| 48 | Word Guess | Solo | 3–4 | Planned | Local Word List |
| 50 | Hangman | Solo / 2P | 3–4 | Planned | Local Word List |
| 51 | Sound Memory | Solo | 3–4 | Planned | Android `AudioTrack` Synth |
| 57 | **Memory** | Solo / Vs. Bot / 2P | 4–5 (4 impl.) | **Implemented** | Grid & Logic / AI |

### Arcade & Physics (11 Games)

| # | Game | Mode | Tiers | Status | Core Engine |
| --: | :-- | :-- | :-- | :-- | :-- |
| 3 | Snakes | Solo (vs AI bots) | 3–4 | Planned | Physics & Particle |
| 6 | Bouncy Ball | Solo | 3–4 | Planned | Physics & Particle |
| 14 | Ball Run | Solo | 3–4 | Planned | Physics & Particle |
| 16 | Tower | Solo | 3 | Planned | Physics & Particle |
| 18 | Animal Stack | Solo | 3–4 | Planned | Physics & Particle |
| 22 | **Flappy Jump** | Solo | 3 | **Implemented** | Physics & Particle |
| 28 | Archery | Solo / Vs. Bot | 3–4 | Planned | Physics & Particle |
| 29 | Darts | Solo / Vs. Bot / 2P | 3–4 | Planned | Physics & Particle |
| 43 | Soccer Pool | Vs. Bot / 2P | 3–4 | Planned | Physics & Particle |
| 52 | **Snake** | Solo | 3–4 (4 impl.) | **Implemented** | Physics & Particle / Grid |
| 56 | Pool | Solo / Vs. Bot / 2P | 3–4 | Planned | Physics & Particle |

---

## Hybrid Content Strategy

- **Infinite Procedural Generation:** Games such as Sudoku, Water Sort, Nonograms, Maze Paint, and Snake run deterministic seed-based generators paired with automated difficulty verification on background worker threads.
- **Curated Local Datasets:** Games requiring curated problem sets (Chess Puzzles, Word Guess, Hangman, Word Finder) will bundle pre-indexed local SQLite databases or binary-packed JSON files so every title launches instantly with **zero network calls**.
