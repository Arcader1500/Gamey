package com.gamey.offline.games.arcade.pool

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class PoolEngineTest {

    @Test
    fun rackSizesMatchDifficulty() {
        assertEquals(6, PoolEngine(DifficultyTier.EASY).objectBallCount)
        assertEquals(10, PoolEngine(DifficultyTier.MEDIUM).objectBallCount)
        assertEquals(15, PoolEngine(DifficultyTier.HARD).objectBallCount)
        assertEquals(6, PoolEngine(DifficultyTier.EASY).remainingObjectBalls)
    }

    @Test
    fun shootStartsMovementAndEventuallyStopsViaFriction() {
        val engine = PoolEngine(DifficultyTier.EASY)
        assertEquals(PoolStatus.READY, engine.status)

        assertTrue(engine.shoot(0f, -1f, 0.5f))
        assertEquals(PoolStatus.MOVING, engine.status)
        assertEquals(1, engine.shots)
        assertTrue(engine.isMoving)

        // Advance simulation long enough for friction to bring all balls to rest
        repeat(400) {
            if (engine.status == PoolStatus.MOVING) {
                engine.advance(1.0 / 60.0)
            }
        }
        assertFalse(engine.isMoving)
        assertTrue(engine.status == PoolStatus.READY || engine.status == PoolStatus.WON)
    }

    @Test
    fun shootRejectsZeroPowerOrWhileMoving() {
        val engine = PoolEngine(DifficultyTier.EASY)
        assertFalse(engine.shoot(0f, -1f, 0.01f))
        assertEquals(PoolStatus.READY, engine.status)
        assertEquals(0, engine.shots)

        assertTrue(engine.shoot(0f, -1f, 0.6f))
        assertFalse(engine.shoot(1f, 0f, 0.6f))
        assertEquals(1, engine.shots)
    }

    @Test
    fun breakShotTransfersMomentumToRack() {
        val engine = PoolEngine(DifficultyTier.EASY)
        val initialY = engine.balls.first { it.id == 1 }.y
        assertTrue(engine.shoot(0f, -1f, 0.9f))

        repeat(180) {
            if (engine.status == PoolStatus.MOVING) {
                engine.advance(1.0 / 60.0)
            }
        }

        val movedAny = engine.balls.any { !it.isCue && (it.pocketed || it.y != initialY) }
        assertTrue("Break shot should disturb or pocket rack balls", movedAny)
    }

    @Test
    fun aimPreviewHitsApexBallStraightAhead() {
        val engine = PoolEngine(DifficultyTier.EASY)
        val preview = engine.computeAimPreview(0f, -1f)
        assertNotNull(preview)
        assertEquals(1, preview!!.targetBallId)
        assertTrue(preview.objectDirY < -0.9f)
    }

    @Test
    fun cueBallScratchResetsBallAndAddsFoulPenalty() {
        val engine = PoolEngine(DifficultyTier.EASY)
        // Aim directly toward the bottom-left corner pocket (0.0, 1.85)
        val cue = engine.cueBall
        val dx = 0f - cue.x
        val dy = PoolEngine.TABLE_HEIGHT - cue.y
        val len = hypot(dx, dy)

        assertTrue(engine.shoot(dx / len, dy / len, 0.85f))

        val events = mutableListOf<PocketEvent>()
        repeat(300) {
            if (engine.status == PoolStatus.MOVING) {
                events += engine.advance(1.0 / 60.0)
            }
        }

        assertTrue("Expected a cue scratch event", events.any { it.isCue })
        assertEquals(1, engine.fouls)
        assertEquals(2, engine.shots) // 1 shot + 1 penalty shot
        assertEquals(1, engine.scratchFlashCount)
        assertFalse(engine.cueBall.pocketed)
        assertEquals(PoolStatus.READY, engine.status)
    }

    @Test
    fun resetRestoresInitialState() {
        val engine = PoolEngine(DifficultyTier.MEDIUM)
        engine.shoot(0f, -1f, 0.8f)
        repeat(100) { engine.advance(1.0 / 60.0) }
        engine.reset()
        assertEquals(PoolStatus.READY, engine.status)
        assertEquals(0, engine.shots)
        assertEquals(0, engine.fouls)
        assertEquals(0L, engine.score)
        assertEquals(10, engine.remainingObjectBalls)
        assertFalse(engine.isMoving)
    }
}
