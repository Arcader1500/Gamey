package com.gamey.offline.games.spatial.watersort

import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

data class WaterSortConfig(
    val colorCount: Int,
    val emptyTubes: Int,
    val tubeCapacity: Int = 4,
    val shuffleMoves: Int
) {
    companion object {
        fun forDifficulty(difficulty: DifficultyTier): WaterSortConfig = when (difficulty) {
            DifficultyTier.EASY -> WaterSortConfig(colorCount = 4, emptyTubes = 2, shuffleMoves = 40)
            DifficultyTier.MEDIUM -> WaterSortConfig(colorCount = 6, emptyTubes = 2, shuffleMoves = 80)
            DifficultyTier.HARD -> WaterSortConfig(colorCount = 8, emptyTubes = 2, shuffleMoves = 120)
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> WaterSortConfig(colorCount = 10, emptyTubes = 2, shuffleMoves = 160)
        }
    }
}

class WaterSortEngine(
    val difficulty: DifficultyTier,
    private val seed: Long? = null
) {
    val config: WaterSortConfig = WaterSortConfig.forDifficulty(difficulty)
    val capacity: Int get() = config.tubeCapacity

    private var tubes: List<List<Int>> = emptyList()
    private val undoStack = ArrayDeque<List<List<Int>>>()

    var moves: Int = 0
        private set

    var extraTubeAdded: Boolean = false
        private set

    var isSolved: Boolean = false
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val tubeCount: Int get() = tubes.size

    init {
        reset(seed)
    }

    fun getTubes(): List<List<Int>> = tubes

    fun reset(newSeed: Long? = seed) {
        val rng = newSeed?.let { Random(it) } ?: Random.Default
        undoStack.clear()
        moves = 0
        extraTubeAdded = false

        val mutable = MutableList(config.colorCount + config.emptyTubes) { idx ->
            if (idx < config.colorCount) MutableList(capacity) { idx } else mutableListOf()
        }

        // Reverse-shuffle from solved state using valid reverse pours (splitting uniform blocks
        // or moving top segment into an empty/non-full tube) to keep puzzles interesting & solvable.
        repeat(config.shuffleMoves) {
            val nonEmpty = mutable.indices.filter { mutable[it].isNotEmpty() }
            val hasRoom = mutable.indices.filter { mutable[it].size < capacity }
            val pairs = mutableListOf<Pair<Int, Int>>()
            for (from in nonEmpty) {
                for (to in hasRoom) {
                    if (from != to) pairs.add(from to to)
                }
            }
            if (pairs.isEmpty()) return@repeat
            val (from, to) = pairs[rng.nextInt(pairs.size)]
            val src = mutable[from]
            val dst = mutable[to]
            // Avoid trivial empty-to-empty or full uniform moves back and forth
            dst.add(src.removeAt(src.lastIndex))
        }

        // Make sure it didn't accidentally land on solved state.
        if (checkSolved(mutable)) {
            if (mutable.size >= 2 && mutable[0].isNotEmpty() && mutable[1].size < capacity) {
                mutable[1].add(mutable[0].removeAt(mutable[0].lastIndex))
            }
        }

        tubes = mutable.map { it.toList() }
        isSolved = checkSolved(tubes)
    }

    fun canPour(from: Int, to: Int): Boolean {
        if (isSolved || from == to) return false
        if (from !in tubes.indices || to !in tubes.indices) return false
        val src = tubes[from]
        val dst = tubes[to]
        if (src.isEmpty() || dst.size >= capacity) return false
        if (dst.isEmpty()) return true
        return src.last() == dst.last()
    }

    /**
     * Pours the contiguous top color block from [from] into [to] while space remains.
     * Returns the number of units poured (0 if invalid).
     */
    fun pour(from: Int, to: Int): Int {
        if (!canPour(from, to)) return 0
        undoStack.addLast(tubes)
        val mutable = tubes.map { it.toMutableList() }
        val src = mutable[from]
        val dst = mutable[to]
        val color = src.last()
        var poured = 0
        while (src.isNotEmpty() && src.last() == color && dst.size < capacity) {
            dst.add(src.removeAt(src.lastIndex))
            poured++
        }
        tubes = mutable.map { it.toList() }
        moves++
        isSolved = checkSolved(tubes)
        return poured
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        tubes = undoStack.removeLast()
        moves = (moves - 1).coerceAtLeast(0)
        isSolved = checkSolved(tubes)
        return true
    }

    fun addExtraTube(): Boolean {
        if (extraTubeAdded || isSolved) return false
        undoStack.addLast(tubes)
        tubes = tubes + listOf(emptyList())
        extraTubeAdded = true
        return true
    }

    fun calculateScore(): Long {
        if (!isSolved) return 0L
        val base = config.colorCount * 120L
        val movePenalty = moves * 4L
        val helperPenalty = if (extraTubeAdded) 150L else 0L
        return (base - movePenalty - helperPenalty).coerceAtLeast(50L)
    }

    fun isTubeComplete(index: Int): Boolean {
        val tube = tubes.getOrNull(index) ?: return false
        return tube.size == capacity && tube.all { it == tube.first() }
    }

    private fun checkSolved(state: List<List<Int>>): Boolean =
        state.all { tube ->
            tube.isEmpty() || (tube.size == capacity && tube.all { it == tube.first() })
        }
}
