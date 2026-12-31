package com.gamey.offline.core.engine.grid

/**
 * Immutable 2D grid coordinate using zero-based (row, col) indices.
 */
data class CellPos(val row: Int, val col: Int) {
    operator fun plus(direction: GridDirection): CellPos =
        CellPos(row + direction.dRow, col + direction.dCol)

    fun manhattanDistance(other: CellPos): Int =
        kotlin.math.abs(row - other.row) + kotlin.math.abs(col - other.col)

    fun chebyshevDistance(other: CellPos): Int =
        maxOf(kotlin.math.abs(row - other.row), kotlin.math.abs(col - other.col))
}

/**
 * Cardinal (4-way) and ordinal/diagonal (8-way) grid movement directions.
 */
enum class GridDirection(
    val dRow: Int,
    val dCol: Int,
    val isDiagonal: Boolean
) {
    UP(-1, 0, false),
    DOWN(1, 0, false),
    LEFT(0, -1, false),
    RIGHT(0, 1, false),
    UP_LEFT(-1, -1, true),
    UP_RIGHT(-1, 1, true),
    DOWN_LEFT(1, -1, true),
    DOWN_RIGHT(1, 1, true);

    val opposite: GridDirection
        get() = when (this) {
            UP -> DOWN
            DOWN -> UP
            LEFT -> RIGHT
            RIGHT -> LEFT
            UP_LEFT -> DOWN_RIGHT
            UP_RIGHT -> DOWN_LEFT
            DOWN_LEFT -> UP_RIGHT
            DOWN_RIGHT -> UP_LEFT
        }

    companion object {
        val CARDINAL: List<GridDirection> = listOf(UP, RIGHT, DOWN, LEFT)
        val ORDINAL: List<GridDirection> = listOf(UP_LEFT, UP_RIGHT, DOWN_LEFT, DOWN_RIGHT)
        val ALL: List<GridDirection> = CARDINAL + ORDINAL
    }
}

/**
 * Read-only view of a 2D rectangular grid backed by a flat array.
 */
open class Grid<T> protected constructor(
    val rows: Int,
    val cols: Int,
    protected val cells: Array<Any?>
) {
    init {
        require(rows >= 0) { "rows must be non-negative, got $rows" }
        require(cols >= 0) { "cols must be non-negative, got $cols" }
        require(cells.size == rows * cols) {
            "cells size (${cells.size}) must equal rows * cols (${rows * cols})"
        }
    }

    val size: Int
        get() = rows * cols

    fun isInBounds(row: Int, col: Int): Boolean =
        row in 0 until rows && col in 0 until cols

    fun isInBounds(pos: CellPos): Boolean =
        isInBounds(pos.row, pos.col)

    @Suppress("UNCHECKED_CAST")
    operator fun get(row: Int, col: Int): T {
        checkBounds(row, col)
        return cells[indexOf(row, col)] as T
    }

    operator fun get(pos: CellPos): T = get(pos.row, pos.col)

    @Suppress("UNCHECKED_CAST")
    fun getOrNull(row: Int, col: Int): T? =
        if (isInBounds(row, col)) cells[indexOf(row, col)] as T else null

    fun getOrNull(pos: CellPos): T? = getOrNull(pos.row, pos.col)

    fun neighbors(
        pos: CellPos,
        directions: List<GridDirection> = GridDirection.CARDINAL
    ): List<CellPos> = buildList(directions.size) {
        for (dir in directions) {
            val next = pos + dir
            if (isInBounds(next)) {
                add(next)
            }
        }
    }

    fun rowValues(row: Int): List<T> {
        require(row in 0 until rows) { "row $row out of bounds for $rows rows" }
        return List(cols) { col -> get(row, col) }
    }

    fun colValues(col: Int): List<T> {
        require(col in 0 until cols) { "col $col out of bounds for $cols cols" }
        return List(rows) { row -> get(row, col) }
    }

    fun allPositions(): List<CellPos> = buildList(size) {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                add(CellPos(r, c))
            }
        }
    }

    fun find(predicate: (CellPos, T) -> Boolean): CellPos? {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val pos = CellPos(r, c)
                if (predicate(pos, get(r, c))) return pos
            }
        }
        return null
    }

    fun findAll(predicate: (CellPos, T) -> Boolean): List<CellPos> = buildList {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val pos = CellPos(r, c)
                if (predicate(pos, get(r, c))) add(pos)
            }
        }
    }

    fun count(predicate: (CellPos, T) -> Boolean): Int {
        var total = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (predicate(CellPos(r, c), get(r, c))) total++
            }
        }
        return total
    }

    open fun copy(): Grid<T> = Grid(rows, cols, cells.copyOf())

    fun toMutableGrid(): MutableGrid<T> = MutableGrid(rows, cols, cells.copyOf())

    fun toImmutableGrid(): Grid<T> = Grid(rows, cols, cells.copyOf())

    fun <R> map(transform: (CellPos, T) -> R): Grid<R> {
        val next = arrayOfNulls<Any?>(size)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val idx = indexOf(r, c)
                next[idx] = transform(CellPos(r, c), get(r, c))
            }
        }
        return Grid(rows, cols, next)
    }

    protected fun indexOf(row: Int, col: Int): Int = row * cols + col

    protected fun checkBounds(row: Int, col: Int) {
        if (!isInBounds(row, col)) {
            throw IndexOutOfBoundsException("CellPos($row, $col) out of bounds for ${rows}x$cols grid")
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Grid<*>) return false
        return rows == other.rows && cols == other.cols && cells.contentEquals(other.cells)
    }

    override fun hashCode(): Int {
        var result = rows
        result = 31 * result + cols
        result = 31 * result + cells.contentHashCode()
        return result
    }

    override fun toString(): String = buildString {
        append("Grid(${rows}x$cols)[\n")
        for (r in 0 until rows) {
            append("  ")
            for (c in 0 until cols) {
                if (c > 0) append(", ")
                append(get(r, c))
            }
            append('\n')
        }
        append(']')
    }

    companion object {
        fun <T> of(rows: Int, cols: Int, initializer: (row: Int, col: Int) -> T): Grid<T> {
            require(rows >= 0) { "rows must be non-negative, got $rows" }
            require(cols >= 0) { "cols must be non-negative, got $cols" }
            val data = arrayOfNulls<Any?>(rows * cols)
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    data[r * cols + c] = initializer(r, c)
                }
            }
            return Grid(rows, cols, data)
        }

        fun <T> filled(rows: Int, cols: Int, value: T): Grid<T> =
            of(rows, cols) { _, _ -> value }
    }
}

/**
 * Mutable 2D rectangular grid supporting in-place cell updates.
 */
class MutableGrid<T> internal constructor(
    rows: Int,
    cols: Int,
    cells: Array<Any?>
) : Grid<T>(rows, cols, cells) {

    operator fun set(row: Int, col: Int, value: T) {
        checkBounds(row, col)
        cells[indexOf(row, col)] = value
    }

    operator fun set(pos: CellPos, value: T) {
        set(pos.row, pos.col, value)
    }

    fun fill(value: T) {
        cells.fill(value)
    }

    override fun copy(): MutableGrid<T> = MutableGrid(rows, cols, cells.copyOf())

    companion object {
        fun <T> of(rows: Int, cols: Int, initializer: (row: Int, col: Int) -> T): MutableGrid<T> {
            require(rows >= 0) { "rows must be non-negative, got $rows" }
            require(cols >= 0) { "cols must be non-negative, got $cols" }
            val data = arrayOfNulls<Any?>(rows * cols)
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    data[r * cols + c] = initializer(r, c)
                }
            }
            return MutableGrid(rows, cols, data)
        }

        fun <T> filled(rows: Int, cols: Int, value: T): MutableGrid<T> =
            of(rows, cols) { _, _ -> value }
    }
}
