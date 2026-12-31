package com.gamey.offline.core.engine.physics

/**
 * Accumulator for deterministic fixed-timestep simulation loops.
 *
 * Clamps incoming frame delta to [maxFrameSeconds] to prevent the spiral of death
 * after app backgrounding or GC pauses.
 */
class FixedTimestepAccumulator(
    val stepSeconds: Double,
    val maxFrameSeconds: Double = 0.25
) {
    init {
        require(stepSeconds > 0.0) { "stepSeconds must be > 0, got $stepSeconds" }
        require(maxFrameSeconds >= stepSeconds) {
            "maxFrameSeconds ($maxFrameSeconds) must be >= stepSeconds ($stepSeconds)"
        }
    }

    private var accumulator: Double = 0.0

    /**
     * Normalized interpolation factor in `[0.0, 1.0)` representing leftover time.
     */
    val alpha: Double
        get() = accumulator / stepSeconds

    /**
     * Advances the accumulator by [deltaSeconds] and invokes [onStep] once per fixed step.
     * Returns the number of fixed steps executed.
     */
    fun advance(deltaSeconds: Double, onStep: (Double) -> Unit): Int {
        if (deltaSeconds <= 0.0) return 0
        accumulator += deltaSeconds.coerceAtMost(maxFrameSeconds)
        var steps = 0
        while (accumulator + 1e-12 >= stepSeconds) {
            accumulator = (accumulator - stepSeconds).coerceAtLeast(0.0)
            onStep(stepSeconds)
            steps++
        }
        return steps
    }

    fun reset() {
        accumulator = 0.0
    }
}

/**
 * Bounded FIFO input buffer for queuing rapid arcade turns (e.g., Snake directional inputs).
 */
class InputBuffer<T>(val capacity: Int = 2) {
    init {
        require(capacity > 0) { "capacity must be > 0, got $capacity" }
    }

    private val queue = ArrayDeque<T>(capacity)

    val size: Int get() = queue.size
    val isEmpty: Boolean get() = queue.isEmpty()
    val isFull: Boolean get() = queue.size >= capacity

    /**
     * Adds [input] to the back of the buffer if there is room.
     * When [dropConsecutiveDuplicates] is true, ignores inputs equal to the last buffered item.
     * Returns true if the input was enqueued.
     */
    fun enqueue(input: T, dropConsecutiveDuplicates: Boolean = false): Boolean {
        if (dropConsecutiveDuplicates && queue.isNotEmpty() && queue.last() == input) {
            return false
        }
        if (isFull) return false
        queue.addLast(input)
        return true
    }

    fun peek(): T? = queue.firstOrNull()

    fun peekLast(): T? = queue.lastOrNull()

    fun poll(): T? = queue.removeFirstOrNull()

    fun clear() {
        queue.clear()
    }

    fun toList(): List<T> = queue.toList()
}
