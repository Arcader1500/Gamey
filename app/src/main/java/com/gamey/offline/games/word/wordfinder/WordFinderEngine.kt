package com.gamey.offline.games.word.wordfinder

import com.gamey.offline.registry.DifficultyTier
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import kotlin.random.Random

data class WordCell(val row: Int, val col: Int)

data class WordPlacement(
    val word: String,
    val cells: List<WordCell>,
    val colorIndex: Int
)

data class WordFinderConfig(
    val gridSize: Int,
    val wordCount: Int,
    val directions: List<Pair<Int, Int>>
)

enum class WordTheme(val displayName: String, val words: List<String>) {
    NATURE(
        "Nature",
        listOf(
            "FOREST", "RIVER", "MEADOW", "CANYON", "SUNSET", "BREEZE", "PEBBLE", "WILLOW",
            "GLACIER", "DESERT", "VALLEY", "GARDEN", "CLOVER", "FERN", "MOSS", "PINE",
            "LEAF", "BARK", "SEED", "RAIN", "MIST", "OAK", "IVY", "DEW", "FLOWER", "BROOK"
        )
    ),
    SPACE(
        "Space",
        listOf(
            "PLANET", "GALAXY", "COMET", "NEBULA", "ORBIT", "ROCKET", "METEOR", "SATURN",
            "JUPITER", "LUNAR", "SOLAR", "COSMOS", "QUASAR", "PULSAR", "STAR", "MARS",
            "MOON", "NOVA", "VOID", "DUST", "RING", "BEAM", "HALO", "SUN", "VENUS", "ECLIPSE"
        )
    ),
    OCEAN(
        "Ocean",
        listOf(
            "CORAL", "WHALE", "DOLPHIN", "SHARK", "TURTLE", "ANCHOR", "HARBOR", "LAGOON",
            "TIDE", "WAVE", "SHELL", "REEF", "KELP", "PEARL", "CRAB", "SEAL", "CLAM",
            "SAND", "SURF", "FOAM", "DEEP", "SAIL", "BUOY", "COVE", "SQUID", "OTTER"
        )
    ),
    FOOD(
        "Food",
        listOf(
            "PASTA", "PIZZA", "MANGO", "CHERRY", "WAFFLE", "MUFFIN", "PRETZEL", "TACO",
            "BAGEL", "HONEY", "LEMON", "MELON", "BERRY", "PEACH", "OLIVE", "BREAD",
            "SOUP", "RICE", "CORN", "CAKE", "PLUM", "FIG", "JAM", "PIE", "APPLE", "TOAST"
        )
    ),
    MUSIC(
        "Music",
        listOf(
            "GUITAR", "PIANO", "VIOLIN", "RHYTHM", "MELODY", "CHORD", "TEMPO", "DRUMS",
            "FLUTE", "CELLO", "BANJO", "HARP", "JAZZ", "SONG", "NOTE", "BEAT", "BASS",
            "TONE", "ECHO", "HORN", "LUTE", "TUBA", "REED", "ARIA", "CLEF", "LYRIC"
        )
    ),
    TECH(
        "Tech",
        listOf(
            "PIXEL", "BINARY", "CODING", "ROUTER", "SERVER", "SENSOR", "WIDGET", "KERNEL",
            "CACHE", "CLOUD", "LOGIC", "CHIP", "DATA", "BYTE", "CODE", "NODE", "LINK",
            "WIFI", "FILE", "DISK", "PORT", "GRID", "SYNC", "LOOP", "CHIP", "ARRAY"
        )
    ),
    ANIMALS(
        "Animals",
        listOf(
            "TIGER", "PANDA", "FALCON", "OTTER", "ZEBRA", "JAGUAR", "KOALA", "BADGER",
            "RABBIT", "BEAVER", "EAGLE", "HORSE", "LLAMA", "WOLF", "BEAR", "DEER", "FOX",
            "OWL", "LYNX", "CROW", "SEAL", "DUCK", "FROG", "HAWK", "SWAN", "MOOSE"
        )
    ),
    SPORTS(
        "Sports",
        listOf(
            "SOCCER", "TENNIS", "HOCKEY", "SPRINT", "TROPHY", "MEDAL", "COURT", "TRACK",
            "VAULT", "RELAY", "RUGBY", "SKATE", "GOLF", "SWIM", "DIVE", "RACE", "GOAL",
            "PASS", "KICK", "JUMP", "TEAM", "BALL", "SURF", "BOWL", "PUNT", "DART"
        )
    )
}

class WordFinderEngine(
    val difficulty: DifficultyTier,
    seed: Long = System.currentTimeMillis(),
    preferredTheme: WordTheme? = null
) {
    val config: WordFinderConfig = configFor(difficulty)
    val gridSize: Int get() = config.gridSize

    private var random = Random(seed)

    var theme: WordTheme = preferredTheme ?: WordTheme.entries[random.nextInt(WordTheme.entries.size)]
        private set

    var grid: List<List<Char>> = emptyList()
        private set

    var targetWords: List<String> = emptyList()
        private set

    var placements: Map<String, WordPlacement> = emptyMap()
        private set

    private val _foundWords = mutableSetOf<String>()
    val foundWords: Set<String> get() = _foundWords

    private val _foundPaths = mutableMapOf<String, WordPlacement>()
    val foundPaths: Map<String, WordPlacement> get() = _foundPaths

    var hintCell: WordCell? = null
        private set

    var hintedWord: String? = null
        private set

    var hintsUsed: Int = 0
        private set

    var score: Long = 0L
        private set

    val isComplete: Boolean
        get() = targetWords.isNotEmpty() && _foundWords.size == targetWords.size

    init {
        generatePuzzle(preferredTheme)
    }

    fun restart(
        newSeed: Long = System.currentTimeMillis(),
        newTheme: WordTheme? = null
    ) {
        random = Random(newSeed)
        generatePuzzle(newTheme)
    }

    private fun generatePuzzle(preferredTheme: WordTheme?) {
        _foundWords.clear()
        _foundPaths.clear()
        hintCell = null
        hintedWord = null
        hintsUsed = 0
        score = 0L

        theme = preferredTheme ?: WordTheme.entries[random.nextInt(WordTheme.entries.size)]
        val pool = buildCandidatePool(theme, config.gridSize)

        var placedResult: Pair<Array<CharArray>, Map<String, WordPlacement>>? = null
        for (attempt in 0 until MAX_GENERATION_ATTEMPTS) {
            val selected = pool.shuffled(random).take(config.wordCount)
                .sortedByDescending { it.length }
            val attemptResult = tryPlaceAll(selected)
            if (attemptResult != null) {
                placedResult = attemptResult
                break
            }
        }

        // Fallback: relax by picking shorter words from the entire pool.
        val (board, placementMap) = placedResult ?: run {
            val shortFirst = pool.sortedBy { it.length }.take(config.wordCount)
                .sortedByDescending { it.length }
            tryPlaceAll(shortFirst, allowExtraRetries = true)
                ?: forcePlaceSequentially(shortFirst)
        }

        for (r in 0 until config.gridSize) {
            for (c in 0 until config.gridSize) {
                if (board[r][c] == EMPTY_CELL) {
                    board[r][c] = ALPHABET[random.nextInt(ALPHABET.length)]
                }
            }
        }

        grid = board.map { it.toList() }
        placements = placementMap
        targetWords = placementMap.keys.sorted()
    }

    private fun buildCandidatePool(primaryTheme: WordTheme, maxLen: Int): List<String> {
        val seen = LinkedHashSet<String>()
        primaryTheme.words
            .map { it.uppercase() }
            .filter { it.length in 3..maxLen && it.all { ch -> ch in 'A'..'Z' } }
            .forEach { seen.add(it) }

        if (seen.size < config.wordCount) {
            for (other in WordTheme.entries) {
                if (other == primaryTheme) continue
                other.words
                    .map { it.uppercase() }
                    .filter { it.length in 3..maxLen && it.all { ch -> ch in 'A'..'Z' } }
                    .forEach { seen.add(it) }
                if (seen.size >= config.wordCount * 2) break
            }
        }
        return seen.toList()
    }

    private fun tryPlaceAll(
        words: List<String>,
        allowExtraRetries: Boolean = false
    ): Pair<Array<CharArray>, Map<String, WordPlacement>>? {
        val board = Array(config.gridSize) { CharArray(config.gridSize) { EMPTY_CELL } }
        val result = LinkedHashMap<String, WordPlacement>()
        val triesPerWord = if (allowExtraRetries) 400 else 140

        words.forEachIndexed { index, word ->
            val cells = tryPlaceWord(board, word, triesPerWord) ?: return null
            cells.forEachIndexed { i, cell ->
                board[cell.row][cell.col] = word[i]
            }
            result[word] = WordPlacement(
                word = word,
                cells = cells,
                colorIndex = index % PALETTE_COLOR_COUNT
            )
        }
        return board to result
    }

    private fun tryPlaceWord(
        board: Array<CharArray>,
        word: String,
        maxTries: Int
    ): List<WordCell>? {
        val n = config.gridSize
        val dirs = config.directions

        var bestOverlapCells: List<WordCell>? = null
        var bestOverlapCount = -1

        for (t in 0 until maxTries) {
            val (dr, dc) = dirs[random.nextInt(dirs.size)]
            val rowRange = validStartRange(n, word.length, dr)
            val colRange = validStartRange(n, word.length, dc)
            if (rowRange.isEmpty() || colRange.isEmpty()) continue

            val startRow = rowRange.first + random.nextInt(rowRange.last - rowRange.first + 1)
            val startCol = colRange.first + random.nextInt(colRange.last - colRange.first + 1)

            var overlaps = 0
            var valid = true
            val candidate = ArrayList<WordCell>(word.length)
            for (i in word.indices) {
                val r = startRow + dr * i
                val c = startCol + dc * i
                val existing = board[r][c]
                if (existing != EMPTY_CELL && existing != word[i]) {
                    valid = false
                    break
                }
                if (existing == word[i]) overlaps++
                candidate.add(WordCell(r, c))
            }

            if (valid) {
                if (overlaps > 0) return candidate
                if (overlaps > bestOverlapCount) {
                    bestOverlapCount = overlaps
                    bestOverlapCells = candidate
                }
                if (t > maxTries / 2) return candidate
            }
        }
        return bestOverlapCells
    }

    private fun forcePlaceSequentially(words: List<String>): Pair<Array<CharArray>, Map<String, WordPlacement>> {
        val board = Array(config.gridSize) { CharArray(config.gridSize) { EMPTY_CELL } }
        val result = LinkedHashMap<String, WordPlacement>()
        words.forEachIndexed { index, word ->
            val placed = findAnyValidPlacement(board, word) ?: return@forEachIndexed
            placed.forEachIndexed { i, cell ->
                board[cell.row][cell.col] = word[i]
            }
            result[word] = WordPlacement(
                word = word,
                cells = placed,
                colorIndex = index % PALETTE_COLOR_COUNT
            )
        }
        return board to result
    }

    private fun findAnyValidPlacement(board: Array<CharArray>, word: String): List<WordCell>? {
        val n = config.gridSize
        for ((dr, dc) in config.directions) {
            val rowRange = validStartRange(n, word.length, dr)
            val colRange = validStartRange(n, word.length, dc)
            for (sr in rowRange) {
                for (sc in colRange) {
                    var ok = true
                    val cells = ArrayList<WordCell>(word.length)
                    for (i in word.indices) {
                        val r = sr + dr * i
                        val c = sc + dc * i
                        val existing = board[r][c]
                        if (existing != EMPTY_CELL && existing != word[i]) {
                            ok = false
                            break
                        }
                        cells.add(WordCell(r, c))
                    }
                    if (ok) return cells
                }
            }
        }
        return null
    }

    private fun validStartRange(gridSize: Int, length: Int, delta: Int): IntRange {
        return when {
            delta > 0 -> 0..(gridSize - length)
            delta < 0 -> (length - 1) until gridSize
            else -> 0 until gridSize
        }
    }

    fun letterAt(cell: WordCell): Char = grid[cell.row][cell.col]

    /**
     * Checks if the dragged straight-line [cells] match any unfound target word
     * (forward or backward). Returns the matched word, or null if no match.
     */
    fun submitSelection(cells: List<WordCell>): String? {
        if (isComplete || cells.size < 2) return null
        if (cells.any { it.row !in 0 until gridSize || it.col !in 0 until gridSize }) return null
        if (!isStraightLine(cells)) return null

        val forward = buildString(cells.size) { cells.forEach { append(letterAt(it)) } }
        val backward = forward.reversed()

        val matched = when {
            forward in placements && forward !in _foundWords -> forward
            backward in placements && backward !in _foundWords -> backward
            else -> null
        } ?: return null

        val colorIndex = placements.getValue(matched).colorIndex
        _foundWords.add(matched)
        _foundPaths[matched] = WordPlacement(
            word = matched,
            cells = cells.toList(),
            colorIndex = colorIndex
        )
        score += matched.length * 10L
        if (hintedWord == matched) {
            hintCell = null
            hintedWord = null
        }
        if (isComplete) {
            val hintPenalty = hintsUsed * 15L
            val diffBonus = difficulty.level * 25L
            score = (score + 100L + diffBonus - hintPenalty).coerceAtLeast(matched.length * 10L)
        }
        return matched
    }

    /**
     * Highlights the first letter of an unfound word as a hint.
     */
    fun requestHint(): WordCell? {
        if (isComplete) return null
        val nextWord = targetWords.firstOrNull { it !in _foundWords } ?: return null
        val firstCell = placements[nextWord]?.cells?.firstOrNull() ?: return null
        hintCell = firstCell
        hintedWord = nextWord
        hintsUsed++
        return firstCell
    }

    fun clearHint() {
        hintCell = null
        hintedWord = null
    }

    companion object {
        private const val EMPTY_CELL = '\u0000'
        private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        private const val MAX_GENERATION_ATTEMPTS = 12
        const val PALETTE_COLOR_COUNT = 6

        fun configFor(difficulty: DifficultyTier): WordFinderConfig {
            return when (difficulty) {
                DifficultyTier.EASY -> WordFinderConfig(
                    gridSize = 8,
                    wordCount = 6,
                    directions = listOf(0 to 1, 1 to 0)
                )
                DifficultyTier.MEDIUM -> WordFinderConfig(
                    gridSize = 10,
                    wordCount = 8,
                    directions = listOf(0 to 1, 1 to 0, 1 to 1, -1 to 1)
                )
                DifficultyTier.HARD -> WordFinderConfig(
                    gridSize = 11,
                    wordCount = 10,
                    directions = listOf(0 to 1, 0 to -1, 1 to 0, -1 to 0, 1 to 1, -1 to 1)
                )
                DifficultyTier.EXTRA_HARD,
                DifficultyTier.ULTRA_HARD -> WordFinderConfig(
                    gridSize = 12,
                    wordCount = 12,
                    directions = listOf(
                        0 to 1, 0 to -1,
                        1 to 0, -1 to 0,
                        1 to 1, 1 to -1,
                        -1 to 1, -1 to -1
                    )
                )
            }
        }

        /**
         * Snaps the line from [start] to [end] to the nearest horizontal, vertical,
         * or 45-degree diagonal path inside a `[0, gridSize)` square board.
         */
        fun computeSnappedPath(
            start: WordCell,
            end: WordCell,
            gridSize: Int
        ): List<WordCell> {
            if (start.row !in 0 until gridSize || start.col !in 0 until gridSize) return emptyList()
            val clampedEndRow = end.row.coerceIn(0, gridSize - 1)
            val clampedEndCol = end.col.coerceIn(0, gridSize - 1)
            val dr = clampedEndRow - start.row
            val dc = clampedEndCol - start.col
            if (dr == 0 && dc == 0) return listOf(start)

            val absDr = abs(dr)
            val absDc = abs(dc)

            val stepR: Int
            val stepC: Int
            val steps: Int
            when {
                absDr * 2 < absDc -> {
                    stepR = 0
                    stepC = dc.sign
                    steps = absDc
                }
                absDc * 2 < absDr -> {
                    stepR = dr.sign
                    stepC = 0
                    steps = absDr
                }
                else -> {
                    stepR = dr.sign
                    stepC = dc.sign
                    steps = max(absDr, absDc)
                }
            }

            val path = ArrayList<WordCell>(steps + 1)
            for (i in 0..steps) {
                val r = start.row + stepR * i
                val c = start.col + stepC * i
                if (r !in 0 until gridSize || c !in 0 until gridSize) break
                path.add(WordCell(r, c))
            }
            return path
        }

        fun isStraightLine(cells: List<WordCell>): Boolean {
            if (cells.size <= 1) return true
            val dr = (cells[1].row - cells[0].row).sign
            val dc = (cells[1].col - cells[0].col).sign
            if (dr == 0 && dc == 0) return false
            for (i in 1 until cells.size) {
                val stepR = cells[i].row - cells[i - 1].row
                val stepC = cells[i].col - cells[i - 1].col
                if (stepR != dr || stepC != dc) return false
            }
            return true
        }
    }
}
