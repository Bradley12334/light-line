package lightline.geometry

import kotlin.math.abs

/** A straight line between two points on the plan. */
data class Segment(val start: Vec2, val end: Vec2) {
    val length: Double get() = start.distanceTo(end)

    /** The point a fraction [t] of the way from [start] to [end]. */
    fun pointAt(t: Double): Vec2 = start + (end - start) * t
}

/**
 * A simple polygon on the plan, such as the footprint of an extension.
 * Corners go round the edge in order, either way round, without repeating the first one.
 */
class Polygon(vertices: List<Vec2>) {
    val vertices: List<Vec2> = vertices.toList()

    init {
        require(this.vertices.size >= 3) { "A polygon needs at least 3 corners, got ${this.vertices.size}" }
    }

    val edges: List<Segment> = this.vertices.indices.map { i ->
        Segment(this.vertices[i], this.vertices[(i + 1) % this.vertices.size])
    }

    /** Shoelace formula. Positive when the corners run anticlockwise. */
    val signedArea: Double = 0.5 * edges.sumOf { it.start cross it.end }

    /** Floor area in square metres. */
    val area: Double get() = abs(signedArea)

    init {
        require(area > MIN_AREA) { "Polygon has no area" }
    }

    fun translated(offset: Vec2): Polygon = Polygon(vertices.map { it + offset })

    override fun equals(other: Any?): Boolean = other is Polygon && other.vertices == vertices

    override fun hashCode(): Int = vertices.hashCode()

    override fun toString(): String = "Polygon($vertices)"

    companion object {
        private const val MIN_AREA = 1e-6

        /**
         * A rectangle that runs out from a stretch of wall by [depth] metres, like a simple rear extension.
         * [outward] only picks the side. The rectangle is always square to the wall.
         */
        fun fromWall(wallStart: Vec2, wallEnd: Vec2, outward: Vec2, depth: Double): Polygon {
            require(depth > 0.0) { "Depth must be more than zero, got $depth" }
            var square = (wallEnd - wallStart).normalized().perpendicularClockwise()
            if (square dot outward < 0.0) square = -square
            val out = square * depth
            return Polygon(listOf(wallStart, wallEnd, wallEnd + out, wallStart + out))
        }
    }
}
