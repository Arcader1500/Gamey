package com.gamey.offline.games.board.mahjong

import com.gamey.offline.registry.DifficultyTier
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MahjongEngineTest {

    @Test
    fun allLayoutsHaveEvenCountsAndNoSameLayerOverlaps() {
        val expectedCounts = mapOf(
            DifficultyTier.EASY to 36,
            DifficultyTier.MEDIUM to 56,
            DifficultyTier.HARD to 72,
            DifficultyTier.EXTRA_HARD to 96
        )

        for ((difficulty, expected) in expectedCounts) {
            val layout = MahjongLayouts.layoutFor(difficulty)
            assertEquals("Layout size mismatch for $difficulty", expected, layout.size)
            assertEquals("Layout count must be even for $difficulty", 0, layout.size % 2)
            assertEquals("Duplicate positions in $difficulty", layout.size, layout.toSet().size)

            // Verify zero same-layer overlaps
            val byLayer = layout.groupBy { it.z }
            for ((z, tiles) in byLayer) {
                for (i in tiles.indices) {
                    for (j in i + 1 until tiles.size) {
                        val a = tiles[i]
                        val b = tiles[j]
                        val overlaps = abs(a.x - b.x) < 2 && abs(a.y - b.y) < 2
                        assertFalse(
                            "Overlap on layer $z for $difficulty between $a and $b",
                            overlaps
                        )
                    }
                }
            }
        }
    }

    @Test
    fun freeTileRulesRespectAboveAndSideBlocking() {
        val left = TilePos(0, 0, 0)
        val center = TilePos(2, 0, 0)
        val right = TilePos(4, 0, 0)
        val activeRow = setOf(left, center, right)

        // Center blocked on both left and right -> NOT free
        assertFalse(MahjongRules.isPositionFree(center, activeRow))
        // Ends have one open side -> FREE
        assertTrue(MahjongRules.isPositionFree(left, activeRow))
        assertTrue(MahjongRules.isPositionFree(right, activeRow))

        // Removing left unblocks center
        val afterLeftRemoved = setOf(center, right)
        assertTrue(MahjongRules.isPositionFree(center, afterLeftRemoved))

        // Covering center with a half-unit shifted tile on layer z + 1 blocks it
        val cap = TilePos(3, 1, 1)
        val withCap = setOf(center, cap)
        assertFalse(MahjongRules.isPositionFree(center, withCap))
        assertTrue(MahjongRules.isPositionFree(cap, withCap))
    }

    @Test
    fun reverseDealAssignsExactMatchingPairs() {
        for (difficulty in MahjongLayouts.SUPPORTED_DIFFICULTIES) {
            val state = MahjongRules.generate(difficulty, Random(42))
            assertEquals(MahjongLayouts.layoutFor(difficulty).size, state.tiles.size)
            val grouped = state.tiles.groupBy { it.face.matchKey }
            for ((key, group) in grouped) {
                assertEquals(
                    "Tile face $key must appear in pairs for $difficulty",
                    0,
                    group.size % 2
                )
            }
        }
    }

    @Test
    fun generatedEasyAndMediumBoardsAreSolvable() {
        for (seed in listOf(1, 7, 13, 99)) {
            val easy = MahjongRules.generate(DifficultyTier.EASY, Random(seed))
            assertTrue(
                "EASY board seed $seed should be solvable",
                MahjongRules.canSolve(easy, maxBacktracks = 5000)
            )
            assertTrue(easy.availablePairsCount > 0)
        }
        val medium = MahjongRules.generate(DifficultyTier.MEDIUM, Random(42))
        assertTrue(
            "MEDIUM board should be solvable",
            MahjongRules.canSolve(medium, maxBacktracks = 8000)
        )
    }

    @Test
    fun matchingRemovesBothTilesAndUndoRestoresThem() {
        val initial = MahjongRules.generate(DifficultyTier.EASY, Random(12))
        val pair = initial.findHint()
        assertNotNull("Fresh board must have at least one available pair", pair)
        val (firstId, secondId) = pair!!

        val firstTap = initial.tapTile(firstId)
        assertEquals(TapOutcome.SELECTED, firstTap.outcome)
        assertEquals(firstId, firstTap.state.selectedTileId)

        val secondTap = firstTap.state.tapTile(secondId)
        assertEquals(TapOutcome.MATCHED, secondTap.outcome)
        assertEquals(initial.remainingCount - 2, secondTap.state.remainingCount)
        assertEquals(1, secondTap.state.moves)
        assertTrue(secondTap.state.score > 0L)
        assertTrue(secondTap.state.canUndo)

        val undone = secondTap.state.undo()
        assertEquals(initial.remainingCount, undone.remainingCount)
        assertEquals(0, undone.moves)
        assertEquals(0L, undone.score)
        assertFalse(undone.canUndo)
    }

    @Test
    fun tappingBlockedTileReturnsBlockedOutcome() {
        val face = TileFace(TileSuit.BAMBOO, 1, "1", "BAM")
        val tiles = listOf(
            MahjongTile(0, TilePos(0, 0, 0), face),
            MahjongTile(1, TilePos(2, 0, 0), face),
            MahjongTile(2, TilePos(4, 0, 0), face),
            MahjongTile(3, TilePos(2, 0, 1), face)
        )
        val state = MahjongState(tiles = tiles, difficulty = DifficultyTier.EASY)
        val result = state.tapTile(1)
        assertEquals(TapOutcome.BLOCKED, result.outcome)
        assertEquals(4, result.state.remainingCount)
    }

    @Test
    fun shuffleRemainingPreservesTileCountAndRemainsSolvable() {
        val initial = MahjongRules.generate(DifficultyTier.EASY, Random(21))
        val pair = initial.findHint()!!
        val (afterMatch, matched) = initial.tryMatch(pair.first, pair.second)
        assertTrue(matched)

        val shuffled = afterMatch.shuffleRemaining(Random(99))
        assertEquals(afterMatch.remainingCount, shuffled.remainingCount)
        assertEquals(1, shuffled.shufflesUsed)
        assertTrue("Shuffled board should stay solvable", MahjongRules.canSolve(shuffled, 5000))
        assertNotNull("Shuffled board should expose a hint", shuffled.findHint())
    }
}
