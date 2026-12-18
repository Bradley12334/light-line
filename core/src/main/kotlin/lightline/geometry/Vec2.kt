package lightline.geometry

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A point or a direction on the ground plan, in metres.
 * x runs east and y runs north, like British National Grid eastings and northings.
 */
data class Vec2(val x: Double, val y: Double) {
    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2) = Vec2(x - other.x, y - other.y)
    operator fun times(k: Double) = Vec2(x * k, y * k)
    operator fun unaryMinus() = Vec2(-x, -y)

    infix fun dot(other: Vec2): Double = x * other.x + y * other.y

    /** Positive when [other] is anticlockwise from this vector. */
    infix fun cross(other: Vec2): Double = x * other.y - y * other.x

    val length: Double get() = hypot(x, y)

    fun distanceTo(other: Vec2): Double = (this - other).length

    fun normalized(): Vec2 {
        val len = length
        require(len > EPSILON) { "Cannot normalise a zero length vector" }
        return Vec2(x / len, y / len)
    }

    /** This vector turned anticlockwise by [radians]. */
    fun rotated(radians: Double): Vec2 {
        val c = cos(radians)
        val s = sin(radians)
        return Vec2(x * c - y * s, x * s + y * c)
    }

    /** This vector turned a quarter turn clockwise. */
    fun perpendicularClockwise(): Vec2 = Vec2(y, -x)

    fun isCloseTo(other: Vec2, tolerance: Double = EPSILON): Boolean =
        abs(x - other.x) <= tolerance && abs(y - other.y) <= tolerance

    companion object {
        /** Geometry tolerance in metres: a tenth of a millimetre. */
        const val EPSILON = 1e-4
    }
}
