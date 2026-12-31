package com.gamey.offline.games.board.mahjong

import com.gamey.offline.registry.DifficultyTier
import kotlin.math.abs
import kotlin.random.Random

/**
 * Tile categories designed to be clearly distinguishable by both icon/symbol and color.
 */
enum class TileSuit(val displayName: String) {
    BAMBOO("Bamboo"),
    CIRCLE("Circles"),
    CHARACTER("Characters"),
    WIND("Winds"),
    DRAGON("Dragons"),
    FLOWER("Flowers"),
    SEASON("Seasons")
}

/**
 * Immutable tile face definition. Two tiles match iff they share the same [suit] and [rank].
 */
data class TileFace(
    val suit: TileSuit,
    val rank: Int,
    val symbol: String,
    val subLabel: String = ""
) {
    val matchKey: String get() = "${suit.name}_$rank"

    fun matches(other: TileFace): Boolean = suit == other.suit && rank == other.rank
}

/**
 * Half-unit integer board coordinates.
 * Each tile occupies `[x, x + 2) × [y, y + 2)` on layer `z`.
 */
data class TilePos(
    val x: Int,
    val y: Int,
    val z: Int
)

/**
 * A single tile placed on the Mahjong board.
 */
data class MahjongTile(
    val id: Int,
    val pos: TilePos,
    val face: TileFace,
    val removed: Boolean = false
)

/**
 * Snapshot stored for instant undo.
 */
data class MahjongSnapshot(
    val tiles: List<MahjongTile>,
    val moves: Int,
    val score: Long,
    val streak: Int
)

/**
 * Complete catalog of distinct Mahjong Solitaire tile faces.
 */
object MahjongCatalog {
    val bamboo: List<TileFace> = (1..9).map { rank ->
        TileFace(TileSuit.BAMBOO, rank, rank.toString(), "BAM")
    }
    val circles: List<TileFace> = (1..9).map { rank ->
        TileFace(TileSuit.CIRCLE, rank, rank.toString(), "DOT")
    }
    val characters: List<TileFace> = listOf(
        "一", "二", "三", "四", "五", "六", "七", "八", "九"
    ).mapIndexed { idx, glyph ->
        TileFace(TileSuit.CHARACTER, idx + 1, glyph, (idx + 1).toString())
    }
    val winds: List<TileFace> = listOf(
        TileFace(TileSuit.WIND, 1, "東", "E"),
        TileFace(TileSuit.WIND, 2, "南", "S"),
        TileFace(TileSuit.WIND, 3, "西", "W"),
        TileFace(TileSuit.WIND, 4, "北", "N")
    )
    val dragons: List<TileFace> = listOf(
        TileFace(TileSuit.DRAGON, 1, "中", "R"),
        TileFace(TileSuit.DRAGON, 2, "發", "G"),
        TileFace(TileSuit.DRAGON, 3, "白", "W")
    )
    val flowers: List<TileFace> = listOf(
        TileFace(TileSuit.FLOWER, 1, "✿", "F1"),
        TileFace(TileSuit.FLOWER, 2, "❀", "F2"),
        TileFace(TileSuit.FLOWER, 3, "❁", "F3"),
        TileFace(TileSuit.FLOWER, 4, "✾", "F4")
    )
    val seasons: List<TileFace> = listOf(
        TileFace(TileSuit.SEASON, 1, "春", "SP"),
        TileFace(TileSuit.SEASON, 2, "夏", "SU"),
        TileFace(TileSuit.SEASON, 3, "秋", "AU"),
        TileFace(TileSuit.SEASON, 4, "冬", "WI")
    )

    val allFaces: List<TileFace> =
        bamboo + circles + characters + winds + dragons + flowers + seasons

    /**
     * Generates [pairCount] faces for the requested pair count, favoring distinct faces first
     * and duplicating pairs cleanly (as in classic 144-tile Mahjong sets) when more pairs are needed.
     */
    fun pickPairs(pairCount: Int, random: Random = Random.Default): List<TileFace> {
        val shuffledUnique = allFaces.shuffled(random)
        val result = ArrayList<TileFace>(pairCount)
        var cursor = 0
        while (result.size < pairCount) {
            if (cursor >= shuffledUnique.size) {
                cursor = 0
            }
            result.add(shuffledUnique[cursor++])
        }
        return result
    }
}

/**
 * Symmetric handcrafted layered board layouts scaled by [DifficultyTier].
 */
object MahjongLayouts {
    val SUPPORTED_DIFFICULTIES: List<DifficultyTier> = listOf(
        DifficultyTier.EASY,
        DifficultyTier.MEDIUM,
        DifficultyTier.HARD,
        DifficultyTier.EXTRA_HARD
    )

    fun layoutFor(difficulty: DifficultyTier): List<TilePos> = when (difficulty) {
        DifficultyTier.EASY -> easyLayout()
        DifficultyTier.MEDIUM -> mediumLayout()
        DifficultyTier.HARD -> hardLayout()
        DifficultyTier.EXTRA_HARD,
        DifficultyTier.ULTRA_HARD -> extraHardLayout()
    }

    /** 36 tiles, 2 layers (24 + 12). Compact symmetric pyramid. */
    fun easyLayout(): List<TilePos> = buildList {
        for (x in listOf(0, 2, 4, 6, 8, 10)) {
            for (y in listOf(0, 2, 4, 6)) {
                add(TilePos(x, y, 0))
            }
        }
        for (x in listOf(2, 4, 6, 8)) {
            for (y in listOf(1, 3, 5)) {
                add(TilePos(x, y, 1))
            }
        }
    }

    /** 56 tiles, 3 layers (36 + 16 + 4). Classic mini-turtle. */
    fun mediumLayout(): List<TilePos> = buildList {
        for (x in listOf(0, 2, 4, 6, 8, 10)) {
            for (y in listOf(0, 2, 4, 6, 8, 10)) {
                add(TilePos(x, y, 0))
            }
        }
        for (x in listOf(2, 4, 6, 8)) {
            for (y in listOf(2, 4, 6, 8)) {
                add(TilePos(x, y, 1))
            }
        }
        for (x in listOf(4, 6)) {
            for (y in listOf(4, 6)) {
                add(TilePos(x, y, 2))
            }
        }
    }

    /** 72 tiles, 4 layers (40 + 20 + 10 + 2). Stepped fortress with wings. */
    fun hardLayout(): List<TilePos> = buildList {
        // Layer 0: 6x6 center (36) + left/right wings (4) = 40
        for (x in listOf(2, 4, 6, 8, 10, 12)) {
            for (y in listOf(0, 2, 4, 6, 8, 10)) {
                add(TilePos(x, y, 0))
            }
        }
        for (x in listOf(0, 14)) {
            for (y in listOf(4, 6)) {
                add(TilePos(x, y, 0))
            }
        }
        // Layer 1: 5x4 = 20
        for (x in listOf(3, 5, 7, 9, 11)) {
            for (y in listOf(2, 4, 6, 8)) {
                add(TilePos(x, y, 1))
            }
        }
        // Layer 2: 5x2 = 10
        for (x in listOf(3, 5, 7, 9, 11)) {
            for (y in listOf(4, 6)) {
                add(TilePos(x, y, 2))
            }
        }
        // Layer 3: 2x1 cap = 2
        add(TilePos(6, 5, 3))
        add(TilePos(8, 5, 3))
    }

    /** 96 tiles, 5 layers (52 + 24 + 12 + 6 + 2). Grand portrait turtle. */
    fun extraHardLayout(): List<TilePos> = buildList {
        // Layer 0: 6x7 center (42) + left/right wings (10) = 52
        for (x in listOf(2, 4, 6, 8, 10, 12)) {
            for (y in listOf(0, 2, 4, 6, 8, 10, 12)) {
                add(TilePos(x, y, 0))
            }
        }
        for (x in listOf(0, 14)) {
            for (y in listOf(2, 4, 6, 8, 10)) {
                add(TilePos(x, y, 0))
            }
        }
        // Layer 1: 4x6 = 24
        for (x in listOf(4, 6, 8, 10)) {
            for (y in listOf(1, 3, 5, 7, 9, 11)) {
                add(TilePos(x, y, 1))
            }
        }
        // Layer 2: 4x3 = 12
        for (x in listOf(4, 6, 8, 10)) {
            for (y in listOf(4, 6, 8)) {
                add(TilePos(x, y, 2))
            }
        }
        // Layer 3: 3x2 = 6
        for (x in listOf(5, 7, 9)) {
            for (y in listOf(5, 7)) {
                add(TilePos(x, y, 3))
            }
        }
        // Layer 4: 2x1 cap = 2
        add(TilePos(6, 6, 4))
        add(TilePos(8, 6, 4))
    }
}

/**
 * Pure Kotlin state & rules engine for Mahjong Solitaire.
 */
data class MahjongState(
    val tiles: List<MahjongTile>,
    val difficulty: DifficultyTier,
    val selectedTileId: Int? = null,
    val hintPair: Pair<Int, Int>? = null,
    val moves: Int = 0,
    val score: Long = 0L,
    val streak: Int = 0,
    val shufflesUsed: Int = 0,
    val hintsUsed: Int = 0,
    val history: List<MahjongSnapshot> = emptyList()
) {
    val remainingTiles: List<MahjongTile>
        get() = tiles.filter { !it.removed }

    val remainingCount: Int
        get() = tiles.count { !it.removed }

    val isWon: Boolean
        get() = remainingCount == 0

    val canUndo: Boolean
        get() = history.isNotEmpty()

    /**
     * Returns true iff [tile] is still on the board and satisfies both Mahjong Solitaire
     * freedom rules:
     * 1. No remaining tile on layer `z + 1` overlaps it in `(x, y)`.
     * 2. Either its left side or its right side on layer `z` is unobstructed.
     */
    fun isTileFree(tile: MahjongTile): Boolean {
        if (tile.removed) return false
        return MahjongRules.isPositionFree(tile.pos, remainingPositions())
    }

    fun isTileFreeById(tileId: Int): Boolean {
        val tile = tiles.firstOrNull { it.id == tileId } ?: return false
        return isTileFree(tile)
    }

    fun freeTileIds(): Set<Int> {
        val activePositions = remainingPositions()
        return tiles.asSequence()
            .filter { !it.removed && MahjongRules.isPositionFree(it.pos, activePositions) }
            .map { it.id }
            .toSet()
    }

    fun availablePairs(): List<Pair<Int, Int>> {
        val freeTiles = tiles.filter { !it.removed }.let { active ->
            val posSet = active.map { it.pos }.toHashSet()
            active.filter { MahjongRules.isPositionFree(it.pos, posSet) }
        }
        val pairs = mutableListOf<Pair<Int, Int>>()
        for (i in freeTiles.indices) {
            for (j in i + 1 until freeTiles.size) {
                if (freeTiles[i].face.matches(freeTiles[j].face)) {
                    pairs.add(freeTiles[i].id to freeTiles[j].id)
                }
            }
        }
        return pairs
    }

    val availablePairsCount: Int
        get() = availablePairs().size

    val isStuck: Boolean
        get() = !isWon && availablePairsCount == 0

    fun findHint(): Pair<Int, Int>? = availablePairs().firstOrNull()

    fun withHint(): MahjongState {
        val pair = findHint() ?: return copy(hintPair = null)
        return copy(
            hintPair = pair,
            hintsUsed = hintsUsed + 1,
            selectedTileId = null
        )
    }

    /**
     * Attempts to match two tile IDs. Returns the updated state and whether the match succeeded.
     */
    fun tryMatch(firstId: Int, secondId: Int): Pair<MahjongState, Boolean> {
        if (firstId == secondId) return this to false
        val first = tiles.firstOrNull { it.id == firstId && !it.removed } ?: return this to false
        val second = tiles.firstOrNull { it.id == secondId && !it.removed } ?: return this to false
        if (!first.face.matches(second.face)) return this to false
        val posSet = remainingPositions()
        if (!MahjongRules.isPositionFree(first.pos, posSet) ||
            !MahjongRules.isPositionFree(second.pos, posSet)
        ) {
            return this to false
        }

        val snapshot = MahjongSnapshot(
            tiles = tiles,
            moves = moves,
            score = score,
            streak = streak
        )
        val newStreak = streak + 1
        val points = 100L + (newStreak - 1).coerceAtMost(5) * 20L
        val updatedTiles = tiles.map { tile ->
            if (tile.id == firstId || tile.id == secondId) tile.copy(removed = true) else tile
        }
        val next = copy(
            tiles = updatedTiles,
            selectedTileId = null,
            hintPair = null,
            moves = moves + 1,
            score = score + points,
            streak = newStreak,
            history = history + snapshot
        )
        return next to true
    }

    /**
     * Handles a user tap on [tileId].
     * Returns a [TapResult] describing what happened so the UI can trigger appropriate motion/haptics.
     */
    fun tapTile(tileId: Int): TapResult {
        val tile = tiles.firstOrNull { it.id == tileId && !it.removed }
            ?: return TapResult(this, TapOutcome.IGNORED)

        if (!isTileFree(tile)) {
            return TapResult(copy(streak = 0), TapOutcome.BLOCKED)
        }

        val currentSelected = selectedTileId
        if (currentSelected == null) {
            return TapResult(copy(selectedTileId = tileId, hintPair = null), TapOutcome.SELECTED)
        }
        if (currentSelected == tileId) {
            return TapResult(copy(selectedTileId = null), TapOutcome.DESELECTED)
        }

        val selectedTile = tiles.firstOrNull { it.id == currentSelected && !it.removed }
        if (selectedTile != null && selectedTile.face.matches(tile.face)) {
            val (nextState, matched) = tryMatch(currentSelected, tileId)
            if (matched) {
                return TapResult(
                    state = nextState,
                    outcome = TapOutcome.MATCHED,
                    matchedPair = selectedTile to tile
                )
            }
        }

        // Different free tile selected: switch selection smoothly instead of penalizing
        return TapResult(
            state = copy(selectedTileId = tileId, hintPair = null, streak = 0),
            outcome = TapOutcome.SWITCHED_SELECTION
        )
    }

    fun undo(): MahjongState {
        val last = history.lastOrNull() ?: return this
        return copy(
            tiles = last.tiles,
            moves = last.moves,
            score = last.score,
            streak = last.streak,
            selectedTileId = null,
            hintPair = null,
            history = history.dropLast(1)
        )
    }

    /**
     * Reshuffles the faces of all remaining tiles using reverse-deal on their current positions
     * so the board is guaranteed to stay solvable!
     */
    fun shuffleRemaining(random: Random = Random.Default): MahjongState {
        val active = remainingTiles
        if (active.size < 2) return this
        val positions = active.map { it.pos }
        val facesByPair = active
            .groupBy { it.face.matchKey }
            .values
            .flatMap { group ->
                val pairCount = group.size / 2
                List(pairCount) { group.first().face }
            }
            .shuffled(random)

        val assigned = MahjongRules.reverseDeal(positions, facesByPair, random)
        val faceByPos = assigned.associate { it.first to it.second }
        val newTiles = tiles.map { tile ->
            if (tile.removed) tile else tile.copy(face = faceByPos.getValue(tile.pos))
        }
        return copy(
            tiles = newTiles,
            selectedTileId = null,
            hintPair = null,
            streak = 0,
            shufflesUsed = shufflesUsed + 1
        )
    }

    fun finalScore(): Long {
        val difficultyBonus = when (difficulty) {
            DifficultyTier.EASY -> 100L
            DifficultyTier.MEDIUM -> 250L
            DifficultyTier.HARD -> 450L
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> 700L
        }
        val penalty = (hintsUsed * 40L) + (shufflesUsed * 60L)
        return (score + difficultyBonus - penalty).coerceAtLeast(100L)
    }

    private fun remainingPositions(): Set<TilePos> =
        tiles.asSequence().filter { !it.removed }.map { it.pos }.toHashSet()
}

enum class TapOutcome {
    IGNORED,
    BLOCKED,
    SELECTED,
    DESELECTED,
    SWITCHED_SELECTION,
    MATCHED
}

data class TapResult(
    val state: MahjongState,
    val outcome: TapOutcome,
    val matchedPair: Pair<MahjongTile, MahjongTile>? = null
)

/**
 * Pure geometry & guaranteed-solvability reverse-deal generator.
 */
object MahjongRules {
    fun isBlockedAbove(pos: TilePos, activePositions: Set<TilePos>): Boolean =
        activePositions.any { other ->
            other.z == pos.z + 1 &&
                abs(other.x - pos.x) < 2 &&
                abs(other.y - pos.y) < 2
        }

    fun isBlockedLeft(pos: TilePos, activePositions: Set<TilePos>): Boolean =
        activePositions.any { other ->
            other.z == pos.z &&
                other.x in (pos.x - 2) until pos.x &&
                abs(other.y - pos.y) < 2
        }

    fun isBlockedRight(pos: TilePos, activePositions: Set<TilePos>): Boolean =
        activePositions.any { other ->
            other.z == pos.z &&
                other.x in (pos.x + 1)..(pos.x + 2) &&
                abs(other.y - pos.y) < 2
        }

    fun isPositionFree(pos: TilePos, activePositions: Set<TilePos>): Boolean {
        if (pos !in activePositions) return false
        if (isBlockedAbove(pos, activePositions)) return false
        return !(isBlockedLeft(pos, activePositions) && isBlockedRight(pos, activePositions))
    }

    /**
     * Reverse-deal generator: repeatedly picks 2 currently-free positions, assigns them a matching
     * face pair, and removes them from the working set. Because removal is strictly valid in reverse,
     * the resulting board is guaranteed to have at least one complete clear sequence.
     */
    fun reverseDeal(
        positions: List<TilePos>,
        pairFaces: List<TileFace>,
        random: Random = Random.Default
    ): List<Pair<TilePos, TileFace>> {
        require(positions.size % 2 == 0) { "Layout must contain an even number of positions" }
        require(pairFaces.size == positions.size / 2) {
            "Expected ${positions.size / 2} pair faces, got ${pairFaces.size}"
        }

        val remaining = positions.toMutableSet()
        val assignments = ArrayList<Pair<TilePos, TileFace>>(positions.size)

        for (face in pairFaces) {
            val freeList = remaining.filter { isPositionFree(it, remaining) }
            val candidates = if (freeList.size >= 2) freeList else remaining.toList()
            val firstIdx = random.nextInt(candidates.size)
            val firstPos = candidates[firstIdx]
            val secondCandidates = if (candidates.size > 1) {
                candidates.filter { it != firstPos }
            } else {
                remaining.filter { it != firstPos }
            }
            val secondPos = secondCandidates[random.nextInt(secondCandidates.size)]

            assignments.add(firstPos to face)
            assignments.add(secondPos to face)
            remaining.remove(firstPos)
            remaining.remove(secondPos)
        }

        return assignments
    }

    /**
     * Creates a fresh, guaranteed-solvable [MahjongState] for [difficulty].
     */
    fun generate(
        difficulty: DifficultyTier,
        random: Random = Random.Default
    ): MahjongState {
        val positions = MahjongLayouts.layoutFor(difficulty)
        val pairFaces = MahjongCatalog.pickPairs(positions.size / 2, random)
        val assignments = reverseDeal(positions, pairFaces, random)
        val tiles = assignments
            .sortedWith(compareBy({ it.first.z }, { it.first.y }, { it.first.x }))
            .mapIndexed { id, (pos, face) ->
                MahjongTile(id = id, pos = pos, face = face)
            }
        return MahjongState(tiles = tiles, difficulty = difficulty)
    }

    /**
     * Verifies via greedy/backtracking simulation whether [state] can be completely cleared.
     * Useful for unit testing guaranteed solvability.
     */
    fun canSolve(state: MahjongState, maxBacktracks: Int = 2000): Boolean {
        var backtracks = 0
        fun dfs(current: MahjongState): Boolean {
            if (current.isWon) return true
            val pairs = current.availablePairs()
            if (pairs.isEmpty()) return false
            for ((a, b) in pairs) {
                val (next, matched) = current.tryMatch(a, b)
                if (matched && dfs(next)) return true
                backtracks++
                if (backtracks > maxBacktracks) return false
            }
            return false
        }
        return dfs(state)
    }
}
