# Design System & UI/UX Guide

This document is the permanent UI/UX and visual specification for **Gamey**. Every screen and every mini-game — both the 4 starter titles and future games #5–#58 — must follow these rules.

> **Source of Truth:** [Android Mini-Games App — UI/UX & Technical Design Document](https://docs.google.com/document/d/1xaOXVlIbPuO67-Qk_9rxHme979AlovY84EQlVkEo93U/edit)

---

## 1. Core Design Principles

1. **Radical Simplicity**
   - Adhere strictly to Material Design 3 guidelines.
   - Zero interstitials, rewarded banners, coin/gem economies, stamina meters, or daily login nagging.
   - Zero deceptive novelty badges (`HOT!`, `NEW!`, `POPULAR!`, `UPDATED!`).
   - Flat navigation: deliberately omit bottom navigation bars to keep focus on the catalog.

2. **Silent Utility (Strict UI Copy Rule)**
   - On-device execution is treated as an inherent default, **never** a marketed feature.
   - UI copy, titles, dialogs, menus, and metadata **strictly omit** words such as `"offline"`, `"local"`, `"no Wi-Fi"`, `"airplane mode"`, `"ad-free"`, and `"free"`.
   - Note: Developer architecture docs (like [`ARCHITECTURE.md`](ARCHITECTURE.md)) still document technical facts such as zero network permissions in `AndroidManifest.xml`. That is strictly separate from user-facing UI copy.

3. **Fast Time-to-Play (≤ 2 Taps)**
   - *Tap 1:* Select any Game Card on the Home grid to open the **Pre-Game Launch Sheet**.
   - *Tap 2:* Tap **Play** (or **Resume**) to enter the active game canvas.

4. **Adaptive & Tactile**
   - Native Light and Dark themes using tonal M3 surfaces and system-wide Dynamic Color on Android 12+ (API 31+).
   - Discrete, lightweight system haptics for valid moves, invalid actions, and terminal win/complete events.

5. **Modular Extensibility**
   - Every game implements the unified `MiniGame` contract and registers in `GameRegistry`.
   - Adding game #59 requires zero edits to the home screen, search/filter bar, navigation, or persistence layers.

---

## 2. Visual System (Material 3 / Material You)

### Color System & Fallback Palette

On **Android 12+ (API 31+)** with Dynamic Color enabled, the app shell uses `dynamicLightColorScheme` / `dynamicDarkColorScheme`. On earlier versions or when Dynamic Color is toggled off in Settings, it uses the slate-indigo fallback palette engineered for WCAG AA contrast:

| Theme Role | Light Mode Hex | Dark Mode Hex | Usage |
| :-- | :-- | :-- | :-- |
| Primary | `#3E5A99` | `#ADC6FF` | High-emphasis interactive elements, primary CTAs |
| On Primary | `#FFFFFF` | `#102F60` | Text and icons on primary surfaces |
| Primary Container | `#D8E2FF` | `#25427F` | Selected filter chip backgrounds, subtle accents |
| On Primary Container | `#001944` | `#D8E2FF` | Text and icons on primary containers |
| Surface Lowest | `#FFFFFF` | `#0E141B` | App base canvas |
| Surface Low | `#F7F9FC` | `#161C24` | Game cards, unselected chips |
| Surface Container | `#F0F4F8` | `#1E2530` | Top app bar, modal bottom sheet containers |
| Surface High | `#E8EDF4` | `#28303D` | Dialog backdrops, nested surfaces |
| Outline / Outline Variant | `#74777F` / `#C4C6D0` | `#8E919A` / `#43474E` | Dividers, card borders, unselected outlines |

### Dedicated 8-Color Semantic In-Game Palette (`LocalGamePalette`)

> [!IMPORTANT]
> **Never map gameplay pieces, tiles, liquids, or board tokens directly to Material You wallpaper colors.** Dynamic wallpaper hues cannot guarantee contrast between neighboring game pieces.

All in-game canvases read gameplay colors from `LocalGamePalette`, a colorblind-safe 8-color semantic palette tuned for WCAG 2.1 AA contrast in both Light and Dark modes:

| Semantic Slot | Light Mode Hex | Dark Mode Hex | Example Usage |
| :-- | :-- | :-- | :-- |
| Game Accent 1 (Blue) | `#1D63B8` | `#6CA8F7` | Player 1 / X, Water Sort liquid, Connect 4 |
| Game Accent 2 (Coral) | `#C84032` | `#FF7A6B` | Player 2 / O, Checkers dark, heart/diamond suits |
| Game Accent 3 (Amber) | `#B77200` | `#FFBA43` | Highlights, hints, Solitaire gold |
| Game Accent 4 (Teal) | `#008272` | `#4EDCC5` | Connected pipes, active paths |
| Game Accent 5 (Purple) | `#6E49A6` | `#B99AF7` | Match-3 gems, block puzzles |
| Game Accent 6 (Sage) | `#3E7A44` | `#78CE81` | Valid placements, Snake body, Wordle correct |
| Neutral Piece Light | `#F8FAFC` | `#E2E8F0` | Card faces, Chess/Reversi light pieces |
| Neutral Piece Dark | `#1E293B` | `#0F172A` | Spade/club suits, Chess/Reversi dark pieces |

---

## 3. Typography & Shape Tokens

### Typography (`GameyTypography`)

Uses the system default sans-serif font (Roboto / Google Sans) mapped to standard Material 3 roles:

| UI Element | M3 Role | Spec |
| :-- | :-- | :-- |
| Top App Bar Title | `headlineSmall` | 24sp, SemiBold, 32sp line height |
| Game Card Title | `titleMedium` | 16sp, Medium, 24sp line height |
| Pre-Game Sheet Rules | `bodyMedium` | 14sp, Regular, 20sp line height |
| Filter Chips & Buttons | `labelLarge` | 14sp, Medium, 20sp line height |
| Sub-labels & Badges | `labelSmall` | 11sp, Medium, 16sp line height |

### Shape Tokens (`GameyShapes`)

| Token | Value | Usage |
| :-- | :-- | :-- |
| `GameCardShape` | `RoundedCornerShape(20.dp)` | Home grid game cards |
| `PreGameSheetShape` | `RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)` | Pre-game launch modal bottom sheet |
| `GameDialogShape` | `RoundedCornerShape(24.dp)` | End-game victory/loss, Quick Rules, and confirmation dialogs |
| `PillShape` | `CircleShape` | Primary action buttons, filter chips, status pills |

---

## 4. Motion & Haptics

### Motion
- **Bottom Sheet Spring (`PreGameSheetSpring`):** `spring(dampingRatio = 0.82f, stiffness = 380f)`.
- **Touch Feedback:** Standard bounded M3 surface ripples on cards, buttons, and interactive cells.

### Haptics (`LocalGameHaptics`)
All tactile feedback flows through `LocalGameHaptics`, which automatically respects the user's **Haptic Feedback** toggle in Settings:

| Method | Behavior | Usage |
| :-- | :-- | :-- |
| `moveSnap()` | Soft click (`TextHandleMove`) | Valid moves, digit/card placement, tile snap |
| `invalidAction()` | Dull reject buzz (`LongPress`) | Illegal move, conflict, blocked turn |
| `winComplete()` | Two light pulses separated by **80 ms** | Match win, puzzle solved, milestone clear |

---

## 5. The 4 UI Surfaces

Navigation stays flat across exactly four surfaces (plus one nested Statistics sub-surface inside Settings):

```mermaid
flowchart TD
    Home["Surface 1: HomeScreen<br/>(Top bar, Search, Category strip, Adaptive grid)"]
    Sheet["Surface 2: PreGameSheet<br/>(Icon, Title, Rules, Mode, Difficulty, Play / Resume)"]
    Game["Surface 3: Active Game Screen<br/>(GameHud, safeDrawing canvas, Terminal dialog)"]
    Settings["Surface 4: SettingsScreen<br/>(Appearance, Feedback, Data, Statistics entry)"]
    Stats["Sub-surface: StatisticsScreen<br/>(Overview totals, per-game breakdown)"]

    Home -->|"Tap game card"| Sheet
    Sheet -->|"Tap Play / Resume"| Game
    Home -->|"Tap Settings icon"| Settings
    Settings -->|"Tap Gameplay Statistics"| Stats
```

### Surface 1 — Home Screen (`HomeScreen`)
- **Top App Bar:** Pinned `TopAppBar` titled **"Games"** with inline **Search** toggle and **Settings** gear icon.
- **Category Filter Strip:** Horizontal `LazyRow` of `FilterChip`s (`All`, plus active blueprint categories).
- **Adaptive Grid:** `LazyVerticalGrid(columns = GridCells.Adaptive(minSize = 156.dp))`.
- **Game Card:** `surfaceContainerLow` card (`GameCardShape`) containing a centered vector glyph, title, and a subtle dot indicator when mid-game saved state exists.

### Surface 2 — Pre-Game Launch Sheet (`PreGameSheet`)
- M3 `ModalBottomSheet` using `PreGameSheetShape` and `PreGameSheetSpring`.
- Contains: drag handle, game icon + title (`headlineSmall`) + category badge (`labelMedium`), concise `rulesSummary` (30–55 words), conditional **Mode** selector (`Vs. Bot` / `Pass & Play`), conditional **Difficulty** selector (pre-populated with the user's last-played preference), and full-width **Play** CTA (or **Resume** + **New Game** when saved state exists).

### Surface 3 — Active Game View (`GameHud` + Game Canvas)
- **Top Bar (`GameHud`):** 48dp compact bar with Exit/Back button, Game Title + subtitle (`difficulty` / mode), optional Undo action, **Quick Rules** help trigger (`Icons.Rounded.HelpOutline`), and Restart button (`Icons.Rounded.Refresh`).
- **Game Area:** Occupies 85%+ of viewport height using `Modifier.fillMaxSize()` inside `WindowInsets.safeDrawing`.
- **Terminal Dialog:** Non-intrusive `AlertDialog` with `GameDialogShape` presenting the result (Win/Loss/Draw, Score, Time, Best) and actions **`Play Again`** and **`Done`**.

### Surface 4 — Settings & Hidden Statistics (`SettingsScreen`, `StatisticsScreen`)
- **Settings Screen:** M3 `ListItem` rows organized into:
  - **Appearance:** Theme Mode (`System Default`, `Light`, `Dark`) and Dynamic Color switch (API 31+).
  - **Feedback:** Haptic Feedback switch and Sound Effects switch.
  - **Statistics:** Entry row (`Gameplay Statistics`) with trailing chevron.
  - **Data Management:** Reset All In-Progress Sessions and Clear All Gameplay History (with confirmation dialogs).
- **Statistics Sub-Surface (Hidden from Home):**
  - Completely invisible on `HomeScreen` to avoid gamification pressure.
  - Overview summary card (`Total Plays`, `Explored`) plus a scrollable per-game breakdown (wins, win rate, high scores, per-difficulty bests).

---

## 6. Copywriting Guidelines & Anti-Patterns

| Context | Approved Copy (Do) | Prohibited Copy (Don't) | Rationale |
| :-- | :-- | :-- | :-- |
| Network State | *(No copy at all)* | "Offline Mode", "Play Local", "No Wi-Fi Needed", "Airplane Ready" | Connectivity independence is silent by default. |
| Monetization | *(No copy at all)* | "100% Free", "Ad-Free Version", "Unlock Full Game", "No IAP" | Avoids implying transactional tension. |
| Engagement | "Games", "Resume", "Play Again", "Done" | "Daily Streak!", "Come Back Tomorrow", "Claim Reward!" | Ambient utility, not a retention trap. |
| Game Rules | Mechanical summary, 30–55 words | Lore, narrative fluff, multi-page tutorials | Objective must be clear in seconds. |
| Card Labels | Game Title (e.g., "Minesweeper") | "HOT!", "NEW!", "POPULAR!", "UPDATED!" | Eliminates visual noise and false urgency. |
| Player Mode | "Vs. Bot", "Pass & Play" | "Local 2P", "Offline Multiplayer" | Keeps UI copy free of "local"/"offline". |
| Difficulty | "Difficulty", "Easy", "Medium", "Hard", "Extra Hard", "Ultra Hard" | "Casual Gamer", "Nightmare", "Impossible" | Neutral, consistent tier names. |

---

## 7. New Game UI Checklist (Games #5–#58)

When adding any new mini-game, verify every item before opening a PR:

- [ ] Implements `MiniGame` with a concise, mechanical `rulesSummary` (**30–55 words**) and accurate `supportsMidGameSave`.
- [ ] Zero prohibited UI copy (`offline`, `local`, `no Wi-Fi`, `ad-free`, `free`, `daily streak`, `HOT!`, `NEW!`). Uses `"Pass & Play"` (never `"Local 2P"`) for shared-device multiplayer.
- [ ] Reads gameplay piece/tile/board colors exclusively from `LocalGamePalette` — never from Material You wallpaper/dynamic primary tokens.
- [ ] Triggers tactile cues through `LocalGameHaptics` (`moveSnap`, `invalidAction`, `winComplete`) so the Settings toggle governs the entire game.
- [ ] Uses `GameHud` with Exit, Title/subtitle, optional Undo, Quick Rules help trigger (`HelpOutline`), and Restart.
- [ ] Uses `GameDialogShape` for the terminal end-game `AlertDialog` with **`Play Again`** and **`Done`** actions, calling `onScoreRecorded(score, won)`.
- [ ] Respects `WindowInsets.safeDrawing` and maintains consistent aspect ratios across tall phones and foldables.
- [ ] Cancels all coroutines, timers, and animation loops automatically when exiting to `HomeScreen` or backgrounding.
- [ ] Registers in `GameRegistry` without modifying `HomeScreen`, `PreGameSheet`, or `MainActivity`.

---

## 8. Technical & Layout Safeguards

- **Zero Background Leaks:** Every active `LaunchedEffect`, timer loop, or animation coroutine must be scoped to the game composable so it cancels immediately on exit or lifecycle stop.
- **Safe Drawing Insets:** All full-screen game canvases respect `WindowInsets.safeDrawing` (cutouts, gesture bars, system bars).
- **Deterministic Aspect Ratios:** Board and arcade canvases calculate bounded/letterboxed playfields inside the available viewport so gameplay feels identical from 16:9 to 22:9 phones and foldables.
