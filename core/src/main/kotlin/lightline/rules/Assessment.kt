package lightline.rules

import lightline.geometry.Polygon
import lightline.geometry.Vec2
import java.util.Locale
import kotlin.math.max

/** The existing rear wall of the home being extended: any point on it, and the way it faces. */
data class RearWall(val pointOnWall: Vec2, val facing: Vec2) {
    val outward: Vec2 = facing.normalized()
}

/** A proposed rear extension: its footprint on the plan and its height in storeys. */
data class Proposal(val footprint: Polygon, val storeys: Int, val rearWall: RearWall) {
    init {
        require(storeys >= 1) { "An extension has at least one storey" }
    }

    /** How far the extension reaches out from the existing rear wall. */
    val depthMetres: Double
        get() = max(0.0, footprint.vertices.maxOf { (it - rearWall.pointOnWall) dot rearWall.outward })
}

data class DepthResult(val depthMetres: Double, val guideMetres: Double) {
    /** A flag, not a fail. The guide says a deeper extension needs justifying. */
    val flagged: Boolean get() = depthMetres > guideMetres + LightLineRule.TOLERANCE_METRES
}

data class BackToBackResult(val distanceMetres: Double, val minimumMetres: Double) {
    val passes: Boolean get() = distanceMetres >= minimumMetres - LightLineRule.TOLERANCE_METRES
}

data class Assessment(
    val proposal: Proposal,
    val lightLines: List<LightLineResult>,
    /** Windows that were not tested because they are not habitable rooms. */
    val skippedWindows: List<NeighbourWindow>,
    val depth: DepthResult,
    /** Null when no distance was given or the guide sets no minimum. */
    val backToBack: BackToBackResult?,
) {
    /** True when no rule fails. A depth flag on its own doesn't fail the proposal. */
    val passes: Boolean
        get() = lightLines.all { it.passes } && (backToBack == null || backToBack.passes)

    /** One plain line per check, for the checks window in the app and for the agent to read. */
    fun summaryLines(): List<String> = buildList {
        for (result in lightLines) {
            val line = "${result.angleFromWallDegrees.toInt()}° line from ${result.window.label}"
            add(if (result.passes) "$line: clear" else "$line: crossed by ${format("%.2f", result.overshootMetres)} m")
        }
        for (window in skippedWindows) {
            add("${window.label}: skipped, not a habitable room")
        }
        val depthText = "Depth ${format("%.2f", depth.depthMetres)} m"
        val guideText = "${format("%.0f", depth.guideMetres)} m guide"
        add(if (depth.flagged) "$depthText: over the $guideText, needs justifying" else "$depthText: within the $guideText")
        backToBack?.let {
            val distanceText = "Back to back ${format("%.1f", it.distanceMetres)} m"
            val minimumText = "${format("%.0f", it.minimumMetres)} m minimum"
            add(if (it.passes) "$distanceText: meets the $minimumText" else "$distanceText: under the $minimumText")
        }
    }

    private fun format(pattern: String, value: Double): String = String.format(Locale.UK, pattern, value)
}

/** Runs every Reading check on a proposal. */
object ReadingAssessor {
    fun assess(
        proposal: Proposal,
        neighbourWindows: List<NeighbourWindow>,
        backToBackMetres: Double? = null,
    ): Assessment {
        val angle = ReadingSpd.lightLineAngleDegrees(proposal.storeys)
        val (habitable, skipped) = neighbourWindows.partition { it.habitable }
        val minimum = ReadingSpd.minimumBackToBackMetres(proposal.storeys)
        return Assessment(
            proposal = proposal,
            lightLines = habitable.map { LightLineRule.check(proposal.footprint, it, angle) },
            skippedWindows = skipped,
            depth = DepthResult(proposal.depthMetres, ReadingSpd.DEPTH_FLAG_METRES),
            backToBack = if (backToBackMetres != null && minimum != null) BackToBackResult(backToBackMetres, minimum) else null,
        )
    }
}
