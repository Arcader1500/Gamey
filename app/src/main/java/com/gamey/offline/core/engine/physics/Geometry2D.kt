package com.gamey.offline.core.engine.physics

import kotlin.math.sqrt

/**
 * Immutable 2D vector for arcade physics and geometry calculations.
 */
data class Vec2(val x: Float, val y: Float) {
    operator fun plus(other: Vec2): Vec2 = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2): Vec2 = Vec2(x - other.x, y - other.y)
    operator fun times(scalar: Float): Vec2 = Vec2(x * scalar, y * scalar)
    operator fun div(scalar: Float): Vec2 = Vec2(x / scalar, y / scalar)
    operator fun unaryMinus(): Vec2 = Vec2(-x, -y)

    fun dot(other: Vec2): Float = x * other.x + y * other.y

    fun lengthSquared(): Float = x * x + y * y

    fun length(): Float = sqrt(lengthSquared())

    fun normalized(): Vec2 {
        val len = length()
        return if (len == 0f) ZERO else Vec2(x / len, y / len)
    }

    fun distanceSquaredTo(other: Vec2): Float {
        val dx = x - other.x
        val dy = y - other.y
        return dx * dx + dy * dy
    }

    fun distanceTo(other: Vec2): Float = sqrt(distanceSquaredTo(other))

    companion object {
        val ZERO = Vec2(0f, 0f)
    }
}

/**
 * Axis-aligned bounding box.
 */
data class Aabb(
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float
) {
    init {
        require(minX <= maxX) { "minX ($minX) must be <= maxX ($maxX)" }
        require(minY <= maxY) { "minY ($minY) must be <= maxY ($maxY)" }
    }

    val width: Float get() = maxX - minX
    val height: Float get() = maxY - minY
    val center: Vec2 get() = Vec2((minX + maxX) * 0.5f, (minY + maxY) * 0.5f)

    fun contains(point: Vec2): Boolean =
        point.x in minX..maxX && point.y in minY..maxY

    fun intersects(other: Aabb): Boolean = Collision2D.aabbAabb(this, other)

    fun intersects(circle: Circle): Boolean = Collision2D.circleAabb(circle, this)

    companion object {
        fun fromCenterSize(center: Vec2, width: Float, height: Float): Aabb {
            val halfW = width * 0.5f
            val halfH = height * 0.5f
            return Aabb(center.x - halfW, center.y - halfH, center.x + halfW, center.y + halfH)
        }
    }
}

/**
 * 2D circle primitive.
 */
data class Circle(val center: Vec2, val radius: Float) {
    init {
        require(radius >= 0f) { "radius must be non-negative, got $radius" }
    }

    fun contains(point: Vec2): Boolean =
        center.distanceSquaredTo(point) <= radius * radius

    fun intersects(other: Circle): Boolean = Collision2D.circleCircle(this, other)

    fun intersects(aabb: Aabb): Boolean = Collision2D.circleAabb(this, aabb)
}

/**
 * Pure collision intersection helpers for 2D primitives.
 */
object Collision2D {
    fun circleCircle(a: Circle, b: Circle): Boolean {
        val radiiSum = a.radius + b.radius
        return a.center.distanceSquaredTo(b.center) <= radiiSum * radiiSum
    }

    fun aabbAabb(a: Aabb, b: Aabb): Boolean =
        a.minX <= b.maxX && a.maxX >= b.minX &&
            a.minY <= b.maxY && a.maxY >= b.minY

    fun circleAabb(circle: Circle, aabb: Aabb): Boolean {
        val closestX = circle.center.x.coerceIn(aabb.minX, aabb.maxX)
        val closestY = circle.center.y.coerceIn(aabb.minY, aabb.maxY)
        val dx = circle.center.x - closestX
        val dy = circle.center.y - closestY
        return dx * dx + dy * dy <= circle.radius * circle.radius
    }
}
