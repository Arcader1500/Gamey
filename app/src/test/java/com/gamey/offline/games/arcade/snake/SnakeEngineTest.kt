package com.gamey.offline.games.arcade.snake

import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.GridDirection
import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SnakeEngineTest {

    @Test
    fun difficultyConfigsMatchBlueprint() {
        val easy = SnakeConfig.forDifficulty(DifficultyTier.EASY)
        assertEquals(24, easy.rows)
        assertEquals(24, easy.cols)
        assertEquals(220L, easy.initialTickMs)
        assertTrue(easy.wrapAround)
        assertEquals(0, easy.obstacleCount)

        val medium = SnakeConfig.forDifficulty(DifficultyTier.MEDIUM)
        assertEquals(20, medium.rows)
        assertEquals(20, medium.cols)
        assertEquals(140L, medium.initialTickMs)
        assertFalse(medium.wrapAround)
        assertEquals(0, medium.obstacleCount)

        val hard = SnakeConfig.forDifficulty(DifficultyTier.HARD)
        assertEquals(85L, hard.initialTickMs)
        assertFalse(hard.wrapAround)
        assertTrue(hard.obstacleCount > 0)

        val extraHard = SnakeConfig.forDifficulty(DifficultyTier.EXTRA_HARD)
        assertEquals(120L, extraHard.initialTickMs)
        assertEquals(45L, extraHard.minTickMs)
        assertEquals(2L, extraHard.speedStepMs)
        assertFalse(extraHard.wrapAround)
        assertTrue(extraHard.obstacleCount > 0)
    }

    @Test
    fun inputBufferQueuesTwoRapidTurnsAndRejectsReverse() {
        val engine = SnakeEngine(DifficultyTier.EASY, seed = 42L)
        engine.start()
        val startHead = engine.snapshot().head

        // Immediate reversal opposite to RIGHT must be rejected
        assertFalse(engine.queueDirection(GridDirection.LEFT))
        // Diagonal must be rejected
        assertFalse(engine.queueDirection(GridDirection.UP_LEFT))

        // Queue two valid turns: UP then LEFT
        assertTrue(engine.queueDirection(GridDirection.UP))
        assertTrue(engine.queueDirection(GridDirection.LEFT))
        // Third turn exceeds capacity 2
        assertFalse(engine.queueDirection(GridDirection.DOWN))

        val afterFirst = engine.step()
        assertEquals(GridDirection.UP, afterFirst.direction)
        assertEquals(CellPos(startHead.row - 1, startHead.col), afterFirst.head)

        val afterSecond = engine.step()
        assertEquals(GridDirection.LEFT, afterSecond.direction)
        assertEquals(CellPos(startHead.row - 1, startHead.col - 1), afterSecond.head)
    }

    @Test
    fun easyWrapsAroundBoundary() {
        val engine = SnakeEngine(DifficultyTier.EASY, seed = 7L)
        engine.start()
        val cols = engine.config.cols
        val startHead = engine.snapshot().head

        // Move RIGHT until crossing right wall
        val stepsToCross = cols - startHead.col
        repeat(stepsToCross) {
            engine.step()
        }
        val wrapped = engine.snapshot()
        assertEquals(SnakeStatus.RUNNING, wrapped.status)
        assertEquals(0, wrapped.head.col)
        assertEquals(startHead.row, wrapped.head.row)
    }

    @Test
    fun mediumEndsOnSolidWallCollision() {
        val engine = SnakeEngine(DifficultyTier.MEDIUM, seed = 7L)
        engine.start()
        val cols = engine.config.cols
        val startHead = engine.snapshot().head

        repeat(cols - startHead.col) {
            engine.step()
        }
        assertEquals(SnakeStatus.GAME_OVER, engine.snapshot().status)
    }

    @Test
    fun eatingAppleGrowsSnakeIncreasesScoreAndAcceleratesExtraHard() {
        val engine = SnakeEngine(
            difficulty = DifficultyTier.EXTRA_HARD,
            seed = 1L,
            foodProvider = { openCells ->
                // Always spawn food directly ahead of the starting head if possible
                val center = CellPos(18 / 2, 18 / 2)
                val target = CellPos(center.row, center.col + 1)
                if (target in openCells) target else openCells.first()
            }
        )
        engine.start()
        val initial = engine.snapshot()
        assertEquals(3, initial.snake.size)
        assertEquals(120L, initial.tickIntervalMs)
        assertNotNull(initial.food)

        val afterEat = engine.step()
        assertEquals(4, afterEat.snake.size)
        assertEquals(1, afterEat.applesEaten)
        assertEquals(40L, afterEat.score) // 10 * EXTRA_HARD.level (4)
        assertEquals(118L, afterEat.tickIntervalMs)
    }

    @Test
    fun resetRestoresInitialState() {
        val engine = SnakeEngine(DifficultyTier.MEDIUM, seed = 5L)
        engine.start()
        repeat(15) { engine.step() }
        val reset = engine.reset(seed = 5L)
        assertEquals(SnakeStatus.READY, reset.status)
        assertEquals(0L, reset.score)
        assertEquals(0, reset.applesEaten)
        assertEquals(3, reset.snake.size)
        assertEquals(GridDirection.RIGHT, reset.direction)
    }
}
