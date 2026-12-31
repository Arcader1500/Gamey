package com.gamey.offline.core.engine.grid

/**
 * Reusable graph/traversal algorithms operating on any [Grid].
 */
object GridAlgorithms {

    /**
     * Breadth-first traversal starting from [start], visiting passable cells in layer order.
     */
    fun <T> bfs(
        grid: Grid<T>,
        start: CellPos,
        directions: List<GridDirection> = GridDirection.CARDINAL,
        isPassable: (CellPos, T) -> Boolean = { _, _ -> true },
        onVisit: (CellPos) -> Unit = {}
    ): List<CellPos> {
        if (!grid.isInBounds(start) || !isPassable(start, grid[start])) return emptyList()

        val visited = LinkedHashSet<CellPos>()
        val queue = ArrayDeque<CellPos>()
        visited.add(start)
        queue.addLast(start)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            onVisit(current)
            for (next in grid.neighbors(current, directions)) {
                if (next !in visited && isPassable(next, grid[next])) {
                    visited.add(next)
                    queue.addLast(next)
                }
            }
        }
        return visited.toList()
    }

    /**
     * Iterative depth-first traversal starting from [start].
     */
    fun <T> dfs(
        grid: Grid<T>,
        start: CellPos,
        directions: List<GridDirection> = GridDirection.CARDINAL,
        isPassable: (CellPos, T) -> Boolean = { _, _ -> true },
        onVisit: (CellPos) -> Unit = {}
    ): List<CellPos> {
        if (!grid.isInBounds(start) || !isPassable(start, grid[start])) return emptyList()

        val visited = LinkedHashSet<CellPos>()
        val stack = ArrayDeque<CellPos>()
        stack.addLast(start)

        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            if (!visited.add(current)) continue
            onVisit(current)
            val neighbors = grid.neighbors(current, directions)
            for (i in neighbors.indices.reversed()) {
                val next = neighbors[i]
                if (next !in visited && isPassable(next, grid[next])) {
                    stack.addLast(next)
                }
            }
        }
        return visited.toList()
    }

    /**
     * Finds a shortest unweighted path (inclusive of [start] and [goal]) using BFS,
     * or returns null if no path exists.
     */
    fun <T> shortestPath(
        grid: Grid<T>,
        start: CellPos,
        goal: CellPos,
        directions: List<GridDirection> = GridDirection.CARDINAL,
        isPassable: (CellPos, T) -> Boolean = { _, _ -> true }
    ): List<CellPos>? {
        if (!grid.isInBounds(start) || !grid.isInBounds(goal)) return null
        if (!isPassable(start, grid[start]) || !isPassable(goal, grid[goal])) return null
        if (start == goal) return listOf(start)

        val visited = HashSet<CellPos>()
        val parent = HashMap<CellPos, CellPos>()
        val queue = ArrayDeque<CellPos>()
        visited.add(start)
        queue.addLast(start)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (next in grid.neighbors(current, directions)) {
                if (next !in visited && isPassable(next, grid[next])) {
                    visited.add(next)
                    parent[next] = current
                    if (next == goal) {
                        val path = ArrayList<CellPos>()
                        var step: CellPos? = goal
                        while (step != null) {
                            path.add(step)
                            step = parent[step]
                        }
                        path.reverse()
                        return path
                    }
                    queue.addLast(next)
                }
            }
        }
        return null
    }

    /**
     * Returns the connected component containing [start] whose cells satisfy [matches].
     */
    fun <T> floodFill(
        grid: Grid<T>,
        start: CellPos,
        directions: List<GridDirection> = GridDirection.CARDINAL,
        matches: (CellPos, T) -> Boolean
    ): Set<CellPos> = bfs(grid, start, directions, matches).toSet()

    /**
     * Returns true if [goal] is reachable from [start] through cells satisfying [isPassable].
     */
    fun <T> isConnected(
        grid: Grid<T>,
        start: CellPos,
        goal: CellPos,
        directions: List<GridDirection> = GridDirection.CARDINAL,
        isPassable: (CellPos, T) -> Boolean = { _, _ -> true }
    ): Boolean = shortestPath(grid, start, goal, directions, isPassable) != null
}
