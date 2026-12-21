package lightline.geometry

/**
 * A flat shape on the plan pulled up into a solid, as points and triangles the headset app can draw.
 *
 * Each point is x east, y north and a height, in metres. Triangles run anticlockwise seen from outside.
 */
class Prism private constructor(val points: List<Point>, val triangles: List<Int>) {
    data class Point(val x: Double, val y: Double, val height: Double)

    companion object {
        /** The [footprint] has to be convex, which triangles and rectangles always are. */
        fun of(footprint: Polygon, bottom: Double, top: Double): Prism {
            require(top > bottom) { "A prism needs its top above its bottom" }
            val corners = if (footprint.signedArea > 0) footprint.vertices else footprint.vertices.reversed()
            val n = corners.size
            val points = corners.map { Point(it.x, it.y, bottom) } + corners.map { Point(it.x, it.y, top) }
            val triangles = buildList {
                for (i in 1 until n - 1) {
                    addAll(listOf(0, i + 1, i)) // underneath
                    addAll(listOf(n, n + i, n + i + 1)) // on top
                }
                for (i in 0 until n) {
                    val next = (i + 1) % n
                    addAll(listOf(i, next, n + next))
                    addAll(listOf(i, n + next, n + i))
                }
            }
            return Prism(points, triangles)
        }

        /** A thin wall along [line], [thickness] metres wide. */
        fun wall(line: Segment, thickness: Double, bottom: Double, top: Double): Prism {
            require(thickness > 0) { "A wall needs a thickness" }
            val side = (line.end - line.start).normalized().perpendicularClockwise() * (thickness / 2)
            return of(
                Polygon(listOf(line.start + side, line.end + side, line.end - side, line.start - side)),
                bottom, top,
            )
        }
    }
}
