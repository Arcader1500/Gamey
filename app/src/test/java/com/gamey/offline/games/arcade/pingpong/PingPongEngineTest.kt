package com.gamey.offline.games.arcade.pingpong

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class PingPongEngineTest {

    @Test
    fun serveTransitionsFromServingToPlaying() {
        val engine = PingPongEngine(DifficultyTier.MEDIUM, seed = 7L)
        assertEquals(PingPongStatus.SERVING, engine.status)

        repeat(60) {
            engine.advance(1.0 / 60.0)
        }
        assertEquals(PingPongStatus.PLAYING, engine.status)
        assertTrue(hypot(engine.ballVx, engine.ballVy) > 0f)
    }

    @Test
    fun paddleMovementClampsToArenaBounds() {
        val engine = PingPongEngine(DifficultyTier.HARD)
        val halfW = engine.paddleWidth * 0.5f

        engine.moveBottomPaddle(-5f)
        assertEquals(halfW, engine.bottomPaddleX, 1e-4f)

        engine.moveBottomPaddle(5f)
        assertEquals(PingPongEngine.ARENA_WIDTH - halfW, engine.bottomPaddleX, 1e-4f)

        engine.moveTopPaddle(-1f)
        assertEquals(halfW, engine.topPaddleX, 1e-4f)
    }

    @Test
    fun pauseAndResumePreserveState() {
        val engine = PingPongEngine(DifficultyTier.EASY)
        repeat(60) { engine.advance(1.0 / 60.0) }
        assertEquals(PingPongStatus.PLAYING, engine.status)

        val bx = engine.ballX
        val by = engine.ballY
        engine.togglePause()
        assertEquals(PingPongStatus.PAUSED, engine.status)
        engine.advance(0.1)
        assertEquals(bx, engine.ballX, 1e-5f)
        assertEquals(by, engine.ballY, 1e-5f)

        engine.togglePause()
        assertEquals(PingPongStatus.PLAYING, engine.status)
    }

    @Test
    fun missingBallScoresPointForOpponent() {
        val engine = PingPongEngine(DifficultyTier.EASY, twoPlayerMode = true, seed = 1L)
        // Park bottom paddle far away from center so initial serve scores for top
        engine.moveBottomPaddle(0f)

        var scored = false
        for (i in 0 until 240) {
            val ev = engine.advance(1.0 / 60.0)
            if (ev.scoredTop) {
                scored = true
                break
            }
        }
        assertTrue("Expected top player to score when bottom paddle stays away", scored)
        assertEquals(1, engine.topScore)
        assertEquals(0, engine.bottomScore)
    }

    @Test
    fun matchEndsWhenPlayerReachesTargetScore() {
        val engine = PingPongEngine(DifficultyTier.MEDIUM, twoPlayerMode = true, seed = 5L)
        engine.moveBottomPaddle(0f)

        repeat(2500) {
            if (engine.status == PingPongStatus.GAME_OVER) return@repeat
            engine.advance(1.0 / 60.0)
        }
        assertEquals(PingPongStatus.GAME_OVER, engine.status)
        assertEquals(PingPongSide.TOP, engine.winner)
        assertEquals(PingPongEngine.TARGET_SCORE, engine.topScore)
    }

    @Test
    fun resetRestoresScoresAndServingStatus() {
        val engine = PingPongEngine(DifficultyTier.EXTRA_HARD, twoPlayerMode = true, seed = 9L)
        engine.moveBottomPaddle(0f)
        repeat(300) { engine.advance(1.0 / 60.0) }

        engine.reset()
        assertEquals(PingPongStatus.SERVING, engine.status)
        assertEquals(0, engine.bottomScore)
        assertEquals(0, engine.topScore)
        assertEquals(0, engine.rally)
        assertEquals(0, engine.bestRally)
        assertEquals(null, engine.winner)
        assertTrue(engine.trail.isEmpty())
    }
}
