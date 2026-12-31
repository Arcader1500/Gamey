package com.gamey.offline.core.engine.physics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PhysicsEngineTest {

    @Test
    fun `vec2 and collision intersections`() {
        val a = Vec2(3f, 4f)
        assertEquals(5f, a.length(), 1e-4f)
        assertEquals(1f, a.normalized().length(), 1e-4f)
        assertEquals(Vec2(4f, 6f), a + Vec2(1f, 2f))

        val c1 = Circle(Vec2(0f, 0f), 2f)
        val c2 = Circle(Vec2(3f, 0f), 2f)
        val c3 = Circle(Vec2(10f, 0f), 2f)
        assertTrue(Collision2D.circleCircle(c1, c2))
        assertFalse(Collision2D.circleCircle(c1, c3))

        val b1 = Aabb.fromCenterSize(Vec2(0f, 0f), 4f, 4f)
        val b2 = Aabb(1f, 1f, 5f, 5f)
        val b3 = Aabb(10f, 10f, 12f, 12f)
        assertTrue(Collision2D.aabbAabb(b1, b2))
        assertFalse(Collision2D.aabbAabb(b1, b3))

        assertTrue(Collision2D.circleAabb(Circle(Vec2(3f, 0f), 1.5f), b1))
        assertFalse(Collision2D.circleAabb(Circle(Vec2(4f, 0f), 1f), b1))
    }

    @Test
    fun `fixed timestep accumulator clamps delta and steps deterministically`() {
        val acc = FixedTimestepAccumulator(stepSeconds = 0.05, maxFrameSeconds = 0.2)
        var ticks = 0
        val executed = acc.advance(0.12) { ticks++ }
        assertEquals(2, executed)
        assertEquals(2, ticks)
        assertEquals(0.4, acc.alpha, 1e-6)

        val clampedSteps = acc.advance(10.0) { ticks++ }
        // maxFrameSeconds = 0.2 + leftover 0.02 = 0.22 -> 4 steps
        assertEquals(4, clampedSteps)
        acc.reset()
        assertEquals(0.0, acc.alpha, 1e-6)
    }

    @Test
    fun `input buffer respects capacity and duplicate filtering`() {
        val buf = InputBuffer<String>(capacity = 2)
        assertTrue(buf.isEmpty)
        assertTrue(buf.enqueue("UP", dropConsecutiveDuplicates = true))
        assertFalse(buf.enqueue("UP", dropConsecutiveDuplicates = true))
        assertTrue(buf.enqueue("RIGHT", dropConsecutiveDuplicates = true))
        assertTrue(buf.isFull)
        assertFalse(buf.enqueue("DOWN"))

        assertEquals("UP", buf.poll())
        assertEquals("RIGHT", buf.poll())
        assertNull(buf.poll())
    }

    @Test
    fun `falling sand settles and detects spanning cluster`() {
        val sand = FallingSandGrid(rows = 5, cols = 5)
        sand[0, 2] = 1
        val moved = sand.step(Random(42))
        assertTrue(moved)
        assertEquals(0, sand[0, 2])
        assertEquals(1, sand[1, 2])

        sand.clear()
        // Build a horizontal color-1 bridge across the bottom row
        for (c in 0 until 5) sand[4, c] = 1
        sand[3, 2] = 1
        // Color-2 grain that does not span
        sand[4, 0] = 2
        val spanning = sand.findSpanningClusters()
        assertTrue(spanning.isEmpty())

        sand[4, 0] = 1
        val spanningNow = sand.findSpanningClusters()
        assertEquals(6, spanningNow.size)
        sand.clearCells(spanningNow)
        assertTrue(sand.findSpanningClusters().isEmpty())
    }
}
