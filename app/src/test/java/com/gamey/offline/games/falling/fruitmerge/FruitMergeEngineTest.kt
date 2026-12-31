package com.gamey.offline.games.falling.fruitmerge

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FruitMergeEngineTest {

    @Test
    fun dropFruitSpawnsBodyAndAdvancesQueue() {
        val engine = FruitMergeEngine(DifficultyTier.EASY, Random(42))
        val initialCurrent = engine.currentTier
        val initialNext = engine.nextTier

        engine.setAimX(0.5f)
        assertTrue(engine.dropFruit())
        assertEquals(1, engine.fruitCount())
        assertEquals(initialCurrent, engine.fruits().first().tier)
        assertEquals(initialNext, engine.currentTier)
        assertFalse(engine.canDrop)
    }

    @Test
    fun sameTierCollisionMergesAndAwardsScore() {
        val engine = FruitMergeEngine(DifficultyTier.MEDIUM, Random(7))
        val r0 = FruitMergeEngine.TIERS[0].radius
        engine.addFruitForTest(tier = 0, x = 0.48f, y = 1.0f)
        engine.addFruitForTest(tier = 0, x = 0.48f + r0 * 0.8f, y = 1.0f)

        engine.step(0.016f)

        assertEquals(1, engine.fruitCount())
        assertEquals(1, engine.fruits().first().tier)
        assertEquals(FruitMergeEngine.TIERS[1].mergePoints.toLong(), engine.score)
        assertEquals(1, engine.mergesCount)
        val events = engine.consumeMergeEvents()
        assertEquals(1, events.size)
        assertEquals(1, events.first().newTier)
        assertTrue(engine.consumeMergeEvents().isEmpty())
    }

    @Test
    fun twoMaxTierMelonsBurstForMegaBonus() {
        val engine = FruitMergeEngine(DifficultyTier.HARD, Random(11))
        val rMax = FruitMergeEngine.TIERS[FruitMergeEngine.MAX_TIER].radius
        engine.addFruitForTest(tier = FruitMergeEngine.MAX_TIER, x = 0.45f, y = 1.0f)
        engine.addFruitForTest(tier = FruitMergeEngine.MAX_TIER, x = 0.45f + rMax * 0.9f, y = 1.0f)

        engine.step(0.016f)

        assertEquals(0, engine.fruitCount())
        assertEquals(2048L, engine.score)
        val events = engine.consumeMergeEvents()
        assertEquals(1, events.size)
        assertNull(events.first().newTier)
    }

    @Test
    fun fruitsStayContainedWithinContainerBounds() {
        val engine = FruitMergeEngine(DifficultyTier.MEDIUM, Random(19))
        engine.addFruitForTest(tier = 2, x = 0.5f, y = 0.6f, vx = -4f, vy = 2f)
        repeat(120) {
            engine.step(1f / 60f)
        }
        val fruit = engine.fruits().first()
        assertTrue(fruit.x - fruit.radius >= -0.001f)
        assertTrue(fruit.x + fruit.radius <= FruitMergeEngine.CONTAINER_WIDTH + 0.001f)
        assertTrue(fruit.y + fruit.radius <= FruitMergeEngine.CONTAINER_HEIGHT + 0.001f)
    }

    @Test
    fun settledFruitAboveDangerLineTriggersGameOverAfterGraceTimer() {
        val engine = FruitMergeEngine(DifficultyTier.HARD, Random(3))
        engine.addFruitForTest(
            tier = 3,
            x = 0.5f,
            y = FruitMergeEngine.DANGER_LINE_Y,
            ageSeconds = FruitMergeEngine.MIN_DANGER_AGE_SECONDS + 0.2f
        )
        // Hold it up with a big stack beneath so it remains above the danger line.
        engine.addFruitForTest(tier = 9, x = 0.5f, y = FruitMergeEngine.CONTAINER_HEIGHT - 0.205f, ageSeconds = 2f)
        engine.addFruitForTest(tier = 8, x = 0.5f, y = FruitMergeEngine.CONTAINER_HEIGHT - 0.588f, ageSeconds = 2f)
        engine.addFruitForTest(tier = 7, x = 0.5f, y = FruitMergeEngine.CONTAINER_HEIGHT - 0.922f, ageSeconds = 2f)

        var steps = 0
        while (!engine.isGameOver && steps < 200) {
            engine.step(0.02f)
            steps++
        }
        assertTrue(engine.isGameOver)
    }

    @Test
    fun resetClearsBoardAndKeepsBestScore() {
        val engine = FruitMergeEngine(DifficultyTier.EASY, Random(5))
        val r0 = FruitMergeEngine.TIERS[0].radius
        engine.addFruitForTest(tier = 0, x = 0.5f, y = 1.0f)
        engine.addFruitForTest(tier = 0, x = 0.5f + r0 * 0.5f, y = 1.0f)
        engine.step(0.016f)
        val prevScore = engine.score
        assertTrue(prevScore > 0L)

        engine.reset(keepBest = true)
        assertEquals(0L, engine.score)
        assertEquals(prevScore, engine.bestScore)
        assertEquals(0, engine.fruitCount())
        assertFalse(engine.isGameOver)
        assertNotNull(FruitMergeEngine.TIERS[engine.currentTier])
    }
}
