package lightline.demo

import lightline.rules.Assessment
import lightline.rules.CheckOutcome
import lightline.rules.DepthCheck
import lightline.rules.DistanceCheck
import lightline.rules.DistanceKind
import java.util.Locale

/** The checks that are drawn in the street as boxes. The light lines are drawn by [LightWedge]. */
enum class MarkKind { DEPTH, DISTANCE, SIDE_GAP }

/** One piece of a check's drawing, coloured by how the check came out. A [glow] is a see through patch, the rest are solid lines. */
data class CheckMark(val kind: MarkKind, val outcome: CheckOutcome, val box: SceneBox, val glow: Boolean = false)

/**
 * The council's depth guide and its distances, as boxes to draw in the street.
 *
 * The depth guide is a frame the extension passes through when it gets too deep. The distance down the garden is a
 * strip the extension has to stay out of, measured back from the house behind or from the garden fence, with a line
 * showing what is being measured. The gap at the side is a strip along the boundary.
 */
object CheckMarks {
    private const val LINE = 0.16
    private const val FRAME_GAP = 0.2
    private const val STRIP_OVERHANG = 0.4
    private const val FENCE_HEIGHT = 1.8

    // Above the light wedge's glow, so the two patches don't flicker through each other.
    private const val STRIP_BOTTOM = 0.16
    private const val STRIP_TOP = 0.22
    private const val MEASURE_HEIGHT = 3.5

    /** The marks for one proposal. The ids stay the same from one depth to the next, so the app can move them. */
    fun forAssessment(assessment: Assessment): List<CheckMark> = buildList {
        val depth = assessment.proposal.depthMetres
        assessment.depth?.let { addAll(depthFrame(it, assessment.proposal.storeys)) }
        gardenDistance(assessment)?.let { addAll(gardenStrip(it, depth)) }
        assessment.distances.firstOrNull { it.kind == DistanceKind.SIDE_TO_BOUNDARY }?.let { add(sideGap(it, depth)) }
    }

    /** The distance measured down the garden. On this street no council has more than one. */
    fun gardenDistance(assessment: Assessment): DistanceCheck? =
        assessment.distances.singleOrNull { it.kind != DistanceKind.SIDE_TO_BOUNDARY }

    private fun depthFrame(check: DepthCheck, storeys: Int): List<CheckMark> {
        val y = check.limitMetres
        val west = DemoStreet.EXTENSION_WEST_METRES - FRAME_GAP
        val east = DemoStreet.EXTENSION_EAST_METRES + FRAME_GAP
        val top = storeys * DemoStreetScene.STOREY_HEIGHT_METRES + FRAME_GAP
        fun piece(id: String, minX: Double, maxX: Double, bottom: Double, top: Double) = CheckMark(
            MarkKind.DEPTH, check.outcome, box("depth guide $id", minX, maxX, y - LINE / 2, y + LINE / 2, bottom, top),
        )
        return listOf(
            piece("near post", west - LINE, west, 0.0, top),
            piece("far post", east, east + LINE, 0.0, top),
            piece("top", west - LINE, east + LINE, top, top + LINE),
            piece("ground line", west, east, 0.0, LINE),
        )
    }

    private fun gardenStrip(check: DistanceCheck, depthMetres: Double): List<CheckMark> {
        val fromFence = check.kind == DistanceKind.WINDOW_TO_BOUNDARY
        val end = if (fromFence) DemoStreet.GARDEN_FENCE_METRES else DemoStreet.HOUSE_BEHIND_METRES
        val limit = end - check.minimumMetres
        val east = DemoStreetScene.HOUSE_WIDTH_METRES
        val centre = (DemoStreet.EXTENSION_WEST_METRES + DemoStreet.EXTENSION_EAST_METRES) / 2
        fun mark(id: String, box: SceneBox, glow: Boolean = false) =
            CheckMark(MarkKind.DISTANCE, check.outcome, box.copy(id = "distance $id"), glow)
        return buildList {
            add(mark("strip", box("", 0.0, east, limit, end, STRIP_BOTTOM, STRIP_TOP), glow = true))
            add(mark("limit", box("", -STRIP_OVERHANG, east + STRIP_OVERHANG, limit, limit + LINE, STRIP_BOTTOM, STRIP_TOP + LINE)))
            add(
                mark(
                    "line",
                    box("", centre - LINE / 2, centre + LINE / 2, depthMetres, end, MEASURE_HEIGHT, MEASURE_HEIGHT + LINE),
                ),
            )
            // Only drawn when it is what the distance is measured to.
            if (fromFence) add(mark("fence", box("", 0.0, east, end, end + LINE, 0.0, FENCE_HEIGHT)))
        }
    }

    /** The ground next to the boundary that has to stay clear. Any part under the extension is hidden by it. */
    private fun sideGap(check: DistanceCheck, depthMetres: Double) = CheckMark(
        MarkKind.SIDE_GAP, check.outcome,
        box("side gap", 0.0, check.minimumMetres, 0.0, depthMetres, STRIP_BOTTOM, STRIP_TOP),
    )

    private fun box(id: String, minX: Double, maxX: Double, minY: Double, maxY: Double, bottom: Double, top: Double) =
        SceneBox(id, BoxKind.CHECK_MARK, minX, maxX, minY, maxY, bottom, top)
}

/** The words on one of the labels floating in the street. Kept to one short line, as the panel has the detail. */
data class CheckLabel(val text: String, val outcome: CheckOutcome) {
    companion object {
        fun lightLine(assessment: Assessment): CheckLabel {
            // The demo street has one habitable window. With more, the label shows the worst one.
            val check = assessment.lightLines.maxByOrNull { it.line.overshootMetres }
                ?: return CheckLabel("No window to test", CheckOutcome.NOT_TESTED)
            val line = "${check.line.angleFromWallDegrees.toInt()}° line"
            return CheckLabel(if (check.line.passes) "$line clear" else "$line crossed", check.outcome)
        }

        fun depth(assessment: Assessment): CheckLabel = CheckLabel(
            "${metres(assessment.proposal.depthMetres)} deep",
            assessment.depth?.outcome ?: CheckOutcome.NOT_TESTED,
        )

        /** How far the extension is from the house behind, or from the fence if that is what the council measures. */
        fun distance(assessment: Assessment): CheckLabel {
            val check = CheckMarks.gardenDistance(assessment)
                ?: return CheckLabel(
                    "${metres(DemoStreet.HOUSE_BEHIND_METRES - assessment.proposal.depthMetres)} apart",
                    CheckOutcome.NOT_TESTED,
                )
            val to = if (check.kind == DistanceKind.WINDOW_TO_BOUNDARY) "to fence" else "apart"
            return CheckLabel("${metres(check.metres)} $to", check.outcome)
        }

        private fun metres(value: Double) = String.format(Locale.UK, "%.1f m", value)
    }
}
