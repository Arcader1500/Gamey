package com.gamey.offline.core.engine.grid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GridEngineTest {

    @Test
    fun `grid creation bounds neighbors and copy work correctly`() {
        val grid = MutableGrid.of(3, 4) { r, c -> r * 10 + c }
        assertEquals(3, grid.rows)
        assertEquals(4, grid.cols)
        assertEquals(12, grid.size)
        assertTrue(grid.isInBounds(0, 0))
        assertTrue(grid.isInBounds(CellPos(2, 3)))
        assertFalse(grid.isInBounds(-1, 0))
        assertFalse(grid.isInBounds(3, 0))
        assertNull(grid.getOrNull(99, 99))

        assertEquals(listOf(0, 1, 2, 3), grid.rowValues(0))
        assertEquals(listOf(1, 11, 21), grid.colValues(1))

        val corner4 = grid.neighbors(CellPos(0, 0), GridDirection.CARDINAL)
        assertEquals(setOf(CellPos(0, 1), CellPos(1, 0)), corner4.toSet())

        val center8 = grid.neighbors(CellPos(1, 1), GridDirection.ALL)
        assertEquals(8, center8.size)

        val immutable = grid.toImmutableGrid()
        grid[0, 0] = 999
        assertEquals(0, immutable[0, 0])
        assertEquals(999, grid[0, 0])

        val mapped = immutable.map { _, v -> v * 2 }
        assertEquals(24, mapped[1, 2])
    }

    @Test
    fun `cell distances and direction opposites`() {
        val a = CellPos(1, 2)
        val b = CellPos(4, 6)
        assertEquals(7, a.manhattanDistance(b))
        assertEquals(4, a.chebyshevDistance(b))
        assertEquals(GridDirection.DOWN, GridDirection.UP.opposite)
        assertEquals(GridDirection.UP_RIGHT, GridDirection.DOWN_LEFT.opposite)
    }

    @Test
    fun `bfs dfs shortestPath floodFill and isConnected`() {
        // 0 = open, 1 = wall
        val maze = Grid.of(4, 4) { r, c ->
            when {
                r == 1 && c < 3 -> 1
                r == 3 && c == 1 -> 1
                else -> 0
            }
        }

        val start = CellPos(0, 0)
        val goal = CellPos(2, 0)
        val passable: (CellPos, Int) -> Boolean = { _, v -> v == 0 }

        val bfsOrder = GridAlgorithms.bfs(maze, start, isPassable = passable)
        val dfsOrder = GridAlgorithms.dfs(maze, start, isPassable = passable)
        assertEquals(bfsOrder.toSet(), dfsOrder.toSet())
        assertEquals(start, bfsOrder.first())

        val path = GridAlgorithms.shortestPath(maze, start, goal, isPassable = passable)
        assertNotNull(path)
        assertEquals(start, path!!.first())
        assertEquals(goal, path.last())
        assertEquals(9, path.size)

        assertTrue(GridAlgorithms.isConnected(maze, start, goal, isPassable = passable))
        assertFalse(GridAlgorithms.isConnected(maze, start, CellPos(1, 0), isPassable = passable))

        val region = GridAlgorithms.floodFill(maze, CellPos(1, 0)) { _, v -> v == 1 }
        assertEquals(setOf(CellPos(1, 0), CellPos(1, 1), CellPos(1, 2)), region)
    }
}
