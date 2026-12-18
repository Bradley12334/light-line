package lightline.rules

import lightline.geometry.Polygon
import lightline.geometry.Vec2
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tan

/**
 * A window in the neighbouring home. The user places it, because no open data has window positions.
 *
 * @param midpoint the middle of the window on the plan.
 * @param facing the way the window looks out, away from the room.
 * @param habitable true for kitchens, living rooms, dining rooms and bedrooms.
 */
data class NeighbourWindow(
    val label: String,
    val midpoint: Vec2,
    val facing: Vec2,
    val habitable: Boolean = true,
) {
    /** Unit vector the window looks along. */
    val outward: Vec2 = facing.normalized()

    /** Unit vector along the wall the window sits in. */
    val alongWall: Vec2 = outward.perpendicularClockwise()
}

/** One of the two rule lines, as a ray on the plan. The headset app draws these as the light lines. */
data class RuleLine(val origin: Vec2, val direction: Vec2) {
    fun pointAt(distance: Double): Vec2 = origin + direction * distance
}

data class LightLineResult(
    val window: NeighbourWindow,
    val angleFromWallDegrees: Double,
    val lines: List<RuleLine>,
    /**
     * How far the extension reaches past the line, measured straight out from the window.
     * For a normal rear extension this is how much depth would need to come off to pass. Zero when it stays behind.
     */
    val overshootMetres: Double,
) {
    val passes: Boolean get() = overshootMetres <= LightLineRule.TOLERANCE_METRES
}

/**
 * The 45 and 60 degree test, done on the plan.
 *
 * Two lines run out from the middle of the window, one each side, at the given angle to the window wall.
 * The extension must not reach into the wedge between them, in front of the window.
 */
object LightLineRule {
    /** Anything within a millimetre of the line counts as on it. */
    const val TOLERANCE_METRES = 0.001

    fun lines(window: NeighbourWindow, angleFromWallDegrees: Double): List<RuleLine> {
        val theta = validRadians(angleFromWallDegrees)
        val sideways = window.alongWall * cos(theta)
        val forwards = window.outward * sin(theta)
        return listOf(
            RuleLine(window.midpoint, (forwards + sideways).normalized()),
            RuleLine(window.midpoint, (forwards - sideways).normalized()),
        )
    }

    fun check(extension: Polygon, window: NeighbourWindow, angleFromWallDegrees: Double): LightLineResult {
        val slope = tan(validRadians(angleFromWallDegrees))

        // In window terms, a point is "across" metres to the side and "out" metres in front.
        // It is inside the wedge when out > |across| x slope, and the difference is how far past the line it is.
        fun overshootAt(point: Vec2): Double {
            val relative = point - window.midpoint
            val across = relative dot window.alongWall
            val out = relative dot window.outward
            return out - abs(across) * slope
        }

        // That measure is straight on each side of the window's centre line, so its highest value over the
        // footprint is at a corner or where an edge crosses the centre line. Checking those points is exact.
        val candidates = extension.vertices + centreLineCrossings(extension, window)
        val worst = candidates.maxOf { overshootAt(it) }

        return LightLineResult(
            window = window,
            angleFromWallDegrees = angleFromWallDegrees,
            lines = lines(window, angleFromWallDegrees),
            overshootMetres = max(0.0, worst),
        )
    }

    /** Points where the footprint's edges cross the line straight out from the window. */
    private fun centreLineCrossings(extension: Polygon, window: NeighbourWindow): List<Vec2> =
        extension.edges.mapNotNull { edge ->
            val a = (edge.start - window.midpoint) dot window.alongWall
            val b = (edge.end - window.midpoint) dot window.alongWall
            if ((a < 0.0 && b > 0.0) || (a > 0.0 && b < 0.0)) edge.pointAt(a / (a - b)) else null
        }

    private fun validRadians(degrees: Double): Double {
        require(degrees > 0.0 && degrees < 90.0) { "Angle must be between 0 and 90 degrees, got $degrees" }
        return Math.toRadians(degrees)
    }
}
