package com.gamey.offline.games.arcade.flappyjump

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlappyJumpEngineTest {
    @Test
    fun flapStartsGameAndSpawnsPipe() {
        val engine = FlappyJumpEngine(DifficultyTier.EASY, seed = 3L)
        assertEquals(FlappyStatus.READY, engine.status)
        engine.flap()
        assertEquals(FlappyStatus.PLAYING, engine.status)
        assertTrue(engine.pipes.isNotEmpty())
        assertTrue(engine.birdVelocityY < 0f)
    }

    @Test
    fun fallingWithoutFlappingHitsFloor() {
        val engine = FlappyJumpEngine(DifficultyTier.MEDIUM, seed = 3L)
        engine.flap()
        repeat(180) {
            engine.advance(1.0 / 60.0)
        }
        assertEquals(FlappyStatus.GAME_OVER, engine.status)
    }

    @Test
    fun resetRestoresInitialState() {
        val engine = FlappyJumpEngine(DifficultyTier.HARD, seed = 3L)
        engine.flap()
        repeat(120) { engine.advance(1.0 / 60.0) }
        engine.reset()
        assertEquals(FlappyStatus.READY, engine.status)
        assertEquals(0L, engine.score)
        assertTrue(engine.pipes.isEmpty())
    }
}
