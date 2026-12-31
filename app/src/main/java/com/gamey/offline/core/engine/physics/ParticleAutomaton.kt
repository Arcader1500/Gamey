package com.gamey.offline.core.engine.physics

import com.gamey.offline.core.engine.grid.CellPos
import com.gamey.offline.core.engine.grid.GridDirection
import kotlin.random.Random

/**
 * Bottom-up cellular automaton for falling-sand / Sandtrix-style games.
 *
 * Cell value `0` denotes empty space; any positive integer denotes a sand color ID.
 */
class FallingSandGrid(val rows: Int, val cols: Int) {
    init {
        require(rows > 0) { "rows must be > 0, got $rows" }
        require(cols > 0) { "cols must be > 0, got $cols" }
    }

    private val cells = IntArray(rows * cols)

    fun isInBounds(row: Int, col: Int): Boolean =
        row in 0 until rows && col in 0 until cols

    operator fun get(row: Int, col: Int): Int {
        require(isInBounds(row, col)) { "Cell ($row, $col) out of bounds for ${rows}x$cols" }
        return cells[index(row, col)]
    }

    operator fun set(row: Int, col: Int, colorId: Int) {
        require(isInBounds(row, col)) { "Cell ($row, $col) out of bounds for ${rows}x$cols" }
        require(colorId >= 0) { "colorId must be >= 0, got $colorId" }
        cells[index(row, col)] = colorId
    }

    fun clear() {
        cells.fill(EMPTY)
    }

    fun clearCells(positions: Iterable<CellPos>) {
        for (pos in positions) {
            if (isInBounds(pos.row, pos.col)) {
                cells[index(pos.row, pos.col)] = EMPTY
            }
        }
    }

    /**
     * Advances the simulation by one bottom-up step:
     * tries straight down, then down-left / down-right (randomized tie-break).
     * Returns true if at least one grain moved.
     */
    fun step(random: Random = Random.Default): Boolean {
        var moved = false
        for (row in rows - 2 downTo 0) {
            val leftToRight = random.nextBoolean()
            for (i in 0 until cols) {
                val col = if (leftToRight) i else cols - 1 - i
                val color = cells[index(row, col)]
                if (color == EMPTY) continue

                val belowIdx = index(row + 1, col)
                if (cells[belowIdx] == EMPTY) {
                    cells[belowIdx] = color
                    cells[index(row, col)] = EMPTY
                    moved = true
                    continue
                }

                val firstOffset = if (random.nextBoolean()) -1 else 1
                val secondOffset = -firstOffset

                val firstCol = col + firstOffset
                if (firstCol in 0 until cols && cells[index(row + 1, firstCol)] == EMPTY) {
                    cells[index(row + 1, firstCol)] = color
                    cells[index(row, col)] = EMPTY
                    moved = true
                    continue
                }

                val secondCol = col + secondOffset
                if (secondCol in 0 until cols && cells[index(row + 1, secondCol)] == EMPTY) {
                    cells[index(row + 1, secondCol)] = color
                    cells[index(row, col)] = EMPTY
                    moved = true
                }
            }
        }
        return moved
    }

    /**
     * Detects all orthogonally connected same-color sand clusters that span from
     * the left wall (`col == 0`) to the right wall (`col == cols - 1`).
     */
    fun findSpanningClusters(): Set<CellPos> {
        val visited = BooleanArray(rows * cols)
        val result = LinkedHashSet<CellPos>()
        val queue = ArrayDeque<CellPos>()

        for (startRow in 0 until rows) {
            val startIdx = index(startRow, 0)
            val color = cells[startIdx]
            if (color == EMPTY || visited[startIdx]) continue

            val cluster = ArrayList<CellPos>()
            var touchesRightWall = false
            visited[startIdx] = true
            queue.addLast(CellPos(startRow, 0))

            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                cluster.add(cur)
                if (cur.col == cols - 1) touchesRightWall = true

                for (dir in GridDirection.CARDINAL) {
                    val nr = cur.row + dir.dRow
                    val nc = cur.col + dir.dCol
                    if (!isInBounds(nr, nc)) continue
                    val nIdx = index(nr, nc)
                    if (!visited[nIdx] && cells[nIdx] == color) {
                        visited[nIdx] = true
                        queue.addLast(CellPos(nr, nc))
                    }
                }
            }

            if (touchesRightWall) {
                result.addAll(cluster)
            }
        }
        return result
    }

    private fun index(row: Int, col: Int): Int = row * cols + col

    companion object {
        const val EMPTY: Int = 0
    }
}
