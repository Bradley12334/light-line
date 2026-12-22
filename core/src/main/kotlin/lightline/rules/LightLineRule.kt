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
 * @param widthMetres how wide the window is. Some councils measure from its nearest edge.
 * @param habitable true for kitchens, living rooms, dining rooms and bedrooms.
 */
data class NeighbourWindow(
    val label: String,
    val midpoint: Vec2,
    val facing: Vec2,
    val widthMetres: Double,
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

/**
 * How a council draws its light line.
 *
 * @param fromNearestEdge true to start at the window's edge nearest the extension, false for its middle.
 * @param allowedPastMetres how far past the line an extension may go. The line then starts this far straight out from
 * the window, which is how Sefton's own drawings show it.
 */
data class LightLineTest(
    val angleFromWallDegrees: Double,
    val fromNearestEdge: Boolean = false,
    val allowedPastMetres: Double = 0.0,
) {
    init {
        require(angleFromWallDegrees > 0.0 && angleFromWallDegrees < 90.0) {
            "Angle must be between 0 and 90 degrees, got $angleFromWallDegrees"
        }
        require(allowedPastMetres >= 0.0) { "The allowance can't be negative" }
    }

    /** Metres out from the window wall for each metre along it. */
    internal val slope: Double get() = tan(Math.toRadians(angleFromWallDegrees))

    /** How far to each side of the window's middle the lines start. */
    internal fun startAcross(window: NeighbourWindow): Double = if (fromNearestEdge) window.widthMetres / 2 else 0.0
}

data class LightLineResult(
    val window: NeighbourWindow,
    val test: LightLineTest,
    /** The line on each side of the window. */
    val lines: List<RuleLine>,
    /**
     * How far the extension reaches past the line, measured straight out from the window.
     * For a normal rear extension this is how much depth would need to come off to pass. Zero when it stays behind.
     */
    val overshootMetres: Double,
) {
    val angleFromWallDegrees: Double get() = test.angleFromWallDegrees
    val passes: Boolean get() = overshootMetres <= LightLineRule.TOLERANCE_METRES
}

/**
 * The 45 and 60 degree test, done on the plan.
 *
 * Two lines run out from the window, one each side, at the given angle to the window wall.
 * The extension must not reach into the space between them, in front of the window.
 */
object LightLineRule {
    /** Anything within a millimetre of the line counts as on it. */
    const val TOLERANCE_METRES = 0.001

    fun lines(window: NeighbourWindow, test: LightLineTest): List<RuleLine> {
        val theta = Math.toRadians(test.angleFromWallDegrees)
        val sideways = window.alongWall * cos(theta)
        val forwards = window.outward * sin(theta)
        val start = window.midpoint + window.outward * test.allowedPastMetres
        val toEdge = window.alongWall * test.startAcross(window)
        return listOf(
            RuleLine(start + toEdge, (forwards + sideways).normalized()),
            RuleLine(start - toEdge, (forwards - sideways).normalized()),
        )
    }

    fun check(extension: Polygon, window: NeighbourWindow, test: LightLineTest): LightLineResult {
        val startAcross = test.startAcross(window)

        // In window terms, a point is "across" metres to the side and "out" metres in front.
        // It is past the line when out is more than the line's own distance out at that point.
        fun overshootAt(point: Vec2): Double {
            val relative = point - window.midpoint
            val across = relative dot window.alongWall
            val out = relative dot window.outward
            return out - test.allowedPastMetres - max(0.0, abs(across) - startAcross) * test.slope
        }

        // That measure is straight apart from where the lines start, so its highest value over the footprint is at a
        // corner or where an edge passes one of those places. Checking those points is exact.
        val candidates = extension.vertices + crossings(extension, window, startAcross) + crossings(extension, window, -startAcross)
        val worst = candidates.maxOf { overshootAt(it) }

        return LightLineResult(
            window = window,
            test = test,
            lines = lines(window, test),
            overshootMetres = max(0.0, worst),
        )
    }

    /** Points where the footprint's edges cross the line straight out from [across] metres along the window wall. */
    private fun crossings(extension: Polygon, window: NeighbourWindow, across: Double): List<Vec2> =
        extension.edges.mapNotNull { edge ->
            val a = ((edge.start - window.midpoint) dot window.alongWall) - across
            val b = ((edge.end - window.midpoint) dot window.alongWall) - across
            if ((a < 0.0 && b > 0.0) || (a > 0.0 && b < 0.0)) edge.pointAt(a / (a - b)) else null
        }
}
