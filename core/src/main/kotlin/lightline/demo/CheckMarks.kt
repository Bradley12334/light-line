package lightline.demo

import lightline.rules.Assessment
import lightline.rules.ReadingSpd
import java.util.Locale

/** The two distance checks that are drawn in the street. The light lines are drawn by [LightWedge]. */
enum class DistanceCheck { DEPTH, BACK_TO_BACK }

/** One piece of a distance check's drawing. A [glow] is a see through patch, the rest are solid lines. */
data class CheckMark(val check: DistanceCheck, val box: SceneBox, val glow: Boolean = false)

/**
 * The 4 m depth guide and the 20 m back to back minimum, as boxes to draw in the street.
 *
 * The 4 m guide is a frame the extension passes through when it gets too deep. The 20 m minimum is a strip of
 * garden, measured back from the house behind, that a two storey extension has to stay out of. A line from the
 * extension to that house shows the distance being measured.
 */
object CheckMarks {
    private const val LINE = 0.16
    private const val FRAME_GAP = 0.2
    private const val STRIP_OVERHANG = 0.4

    // Above the light wedge's glow, so the two patches don't flicker through each other.
    private const val STRIP_BOTTOM = 0.16
    private const val STRIP_TOP = 0.22
    private const val MEASURE_HEIGHT = 3.5

    /** The marks for one proposal. The ids stay the same from one depth to the next, so the app can move them. */
    fun forProposal(depthMetres: Double, storeys: Int): List<CheckMark> = buildList {
        addAll(depthFrame(storeys))
        ReadingSpd.minimumBackToBackMetres(storeys)?.let { addAll(backToBack(depthMetres, it)) }
    }

    private fun depthFrame(storeys: Int): List<CheckMark> {
        val y = ReadingSpd.DEPTH_FLAG_METRES
        val west = -FRAME_GAP
        val east = DemoStreet.EXTENSION_WIDTH_METRES + FRAME_GAP
        val top = storeys * DemoStreetScene.STOREY_HEIGHT_METRES + FRAME_GAP
        fun piece(id: String, minX: Double, maxX: Double, bottom: Double, top: Double) =
            CheckMark(DistanceCheck.DEPTH, box("depth guide $id", minX, maxX, y - LINE / 2, y + LINE / 2, bottom, top))
        return listOf(
            piece("near post", west - LINE, west, 0.0, top),
            piece("far post", east, east + LINE, 0.0, top),
            piece("top", west - LINE, east + LINE, top, top + LINE),
            piece("ground line", west, east, 0.0, LINE),
        )
    }

    private fun backToBack(depthMetres: Double, minimumMetres: Double): List<CheckMark> {
        val behind = DemoStreet.HOUSE_BEHIND_METRES
        val limit = behind - minimumMetres
        val east = DemoStreetScene.HOUSE_WIDTH_METRES
        val centre = DemoStreet.EXTENSION_WIDTH_METRES / 2
        fun mark(id: String, box: SceneBox, glow: Boolean = false) =
            CheckMark(DistanceCheck.BACK_TO_BACK, box.copy(id = "back to back $id"), glow)
        return listOf(
            mark("strip", box("", 0.0, east, limit, behind, STRIP_BOTTOM, STRIP_TOP), glow = true),
            mark("limit", box("", -STRIP_OVERHANG, east + STRIP_OVERHANG, limit, limit + LINE, STRIP_BOTTOM, STRIP_TOP + LINE)),
            mark(
                "distance",
                box("", centre - LINE / 2, centre + LINE / 2, depthMetres, behind, MEASURE_HEIGHT, MEASURE_HEIGHT + LINE),
            ),
        )
    }

    private fun box(id: String, minX: Double, maxX: Double, minY: Double, maxY: Double, bottom: Double, top: Double) =
        SceneBox(id, BoxKind.CHECK_MARK, minX, maxX, minY, maxY, bottom, top)
}

/** How a check came out. [FLAG] is the 4 m guide, which needs justifying but isn't a fail. */
enum class CheckOutcome { PASS, FLAG, FAIL, NOT_TESTED }

/** The words on one of the labels floating in the street. */
data class CheckLabel(val title: String, val detail: String, val outcome: CheckOutcome) {
    companion object {
        fun lightLine(assessment: Assessment): CheckLabel {
            // The demo street has one habitable window. With more, the label shows the worst one.
            val result = assessment.lightLines.maxByOrNull { it.overshootMetres }
                ?: return CheckLabel("Light line", "No window to test", CheckOutcome.NOT_TESTED)
            val title = "${result.angleFromWallDegrees.toInt()}° light line"
            return if (result.passes) {
                CheckLabel(title, "Clear", CheckOutcome.PASS)
            } else {
                CheckLabel(title, "Crossed by ${metres("%.1f", result.overshootMetres)}", CheckOutcome.FAIL)
            }
        }

        fun depth(assessment: Assessment): CheckLabel {
            val title = "${metres("%.1f", assessment.depth.depthMetres)} deep"
            val guide = "the ${metres("%.0f", assessment.depth.guideMetres)} guide"
            return if (assessment.depth.flagged) {
                CheckLabel(title, "Over $guide", CheckOutcome.FLAG)
            } else {
                CheckLabel(title, "Within $guide", CheckOutcome.PASS)
            }
        }

        fun backToBack(assessment: Assessment): CheckLabel {
            val distance = DemoStreet.HOUSE_BEHIND_METRES - assessment.depth.depthMetres
            val title = "${metres("%.1f", distance)} back to back"
            val result = assessment.backToBack
                ?: return CheckLabel(title, "No single storey limit", CheckOutcome.NOT_TESTED)
            val minimum = "the ${metres("%.0f", result.minimumMetres)} minimum"
            return if (result.passes) {
                CheckLabel(title, "Meets $minimum", CheckOutcome.PASS)
            } else {
                CheckLabel(title, "Under $minimum", CheckOutcome.FAIL)
            }
        }

        private fun metres(pattern: String, value: Double) = String.format(Locale.UK, pattern, value) + " m"
    }
}
