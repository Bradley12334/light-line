package lightline.rules

import lightline.geometry.Polygon
import lightline.geometry.Vec2
import lightline.rulebook.LineStart
import lightline.rulebook.Outcome
import lightline.rulebook.RuleKind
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

/** What is round the extension. The rules are tested against this. */
data class Site(
    val windows: List<NeighbourWindow>,
    /** The distances known here, with the extension in place. A rule about any other distance isn't tested. */
    val distances: Map<DistanceKind, Double>,
    /** The kinds of rule that apply here, as well as the ones that always do. */
    val conditions: Set<AppliesWhen>,
)

/** How a check came out. [FLAG] is over the guide's figure, but the guide leaves room for a good reason. */
enum class CheckOutcome { PASS, FLAG, FAIL, NOT_TESTED }

private fun outcomeOf(passes: Boolean, otherwise: Outcome): CheckOutcome = when {
    passes -> CheckOutcome.PASS
    otherwise == Outcome.FLAG -> CheckOutcome.FLAG
    else -> CheckOutcome.FAIL
}

data class LightLineCheck(val line: LightLineResult, val rule: CouncilRule) {
    val outcome: CheckOutcome get() = outcomeOf(line.passes, rule.outcome)
}

data class DepthCheck(val depthMetres: Double, val limitMetres: Double, val rule: CouncilRule) {
    val outcome: CheckOutcome
        get() = outcomeOf(depthMetres <= limitMetres + LightLineRule.TOLERANCE_METRES, rule.outcome)
}

data class DistanceCheck(val kind: DistanceKind, val metres: Double, val minimumMetres: Double, val rule: CouncilRule) {
    val outcome: CheckOutcome
        get() = outcomeOf(metres >= minimumMetres - LightLineRule.TOLERANCE_METRES, rule.outcome)
}

/** One check in words, short enough for half the width of the checks panel, with the council's rule behind it. */
data class SummaryLine(val text: String, val outcome: CheckOutcome, val rule: CouncilRule)

data class Assessment(
    val guide: CouncilGuide,
    val proposal: Proposal,
    val lightLines: List<LightLineCheck>,
    /** Windows that were not tested because they are not habitable rooms. */
    val skippedWindows: List<NeighbourWindow>,
    /** Null when the guide gives no depth for this height of extension. */
    val depth: DepthCheck?,
    val distances: List<DistanceCheck>,
    /** Rules that cover this extension but need something the site doesn't have, such as a facing blank wall. */
    val untested: List<CouncilRule>,
) {
    /** The worst result of any check. */
    val outcome: CheckOutcome
        get() {
            val results = lightLines.map { it.outcome } + listOfNotNull(depth?.outcome) + distances.map { it.outcome }
            return when {
                results.isEmpty() -> CheckOutcome.NOT_TESTED
                CheckOutcome.FAIL in results -> CheckOutcome.FAIL
                CheckOutcome.FLAG in results -> CheckOutcome.FLAG
                else -> CheckOutcome.PASS
            }
        }

    /** One plain line per check, for the panel in the app. */
    fun summaryLines(): List<SummaryLine> = buildList {
        for (check in lightLines) {
            val line = check.line
            val words = when {
                !line.passes -> "crossed by ${metres("%.2f", line.overshootMetres)}"
                else -> "clear"
            }
            add(SummaryLine("${line.angleFromWallDegrees.toInt()}° light line: $words", check.outcome, check.rule))
        }
        depth?.let {
            val words = if (it.outcome == CheckOutcome.PASS) "within" else "over"
            add(SummaryLine("Depth ${metres("%.1f", it.depthMetres)}: $words the ${plain(it.limitMetres)} m guide", it.outcome, it.rule))
        }
        for (check in distances) {
            val distance = metres("%.1f", check.metres)
            val measured = when (check.kind) {
                DistanceKind.BACK_TO_BACK -> "Back to back $distance"
                DistanceKind.WINDOW_TO_WINDOW -> "Windows $distance apart"
                DistanceKind.WINDOW_TO_OTHER_ROOM -> "Window to other room $distance"
                DistanceKind.WINDOW_TO_BLANK_WALL -> "Window to blank wall $distance"
                DistanceKind.WINDOW_TO_BOUNDARY -> "Window to fence $distance"
                DistanceKind.SIDE_TO_BOUNDARY -> "Gap at the side $distance"
            }
            val words = if (check.outcome == CheckOutcome.PASS) "meets" else "under"
            add(SummaryLine("$measured: $words ${plain(check.minimumMetres)} m", check.outcome, check.rule))
        }
    }

    private fun metres(pattern: String, value: Double): String = String.format(Locale.UK, pattern, value) + " m"

    private fun plain(value: Double): String = value.toString().removeSuffix(".0")
}

/** Runs every one of a council's checks that fits the proposal and its site. */
object CouncilAssessor {
    fun assess(guide: CouncilGuide, proposal: Proposal, site: Site): Assessment {
        val storeys = proposal.storeys
        val rules = guide.rules.filter {
            storeys in it.storeys && (it.appliesWhen == AppliesWhen.ALWAYS || it.appliesWhen in site.conditions)
        }
        val (habitable, skipped) = site.windows.partition { it.habitable }
        val (testable, untested) = rules.filter { it.kind == RuleKind.MIN_DISTANCE }.partition { it.distance in site.distances }
        return Assessment(
            guide = guide,
            proposal = proposal,
            lightLines = rules.filter { it.kind == RuleKind.LIGHT_LINE }.flatMap { rule ->
                habitable.map { LightLineCheck(LightLineRule.check(proposal.footprint, it, testFor(rule)), rule) }
            },
            skippedWindows = skipped,
            // If a guide ever gives two that apply, the stricter one counts.
            depth = rules.filter { it.kind == RuleKind.MAX_DEPTH }.minByOrNull { it.figureFor(storeys) }
                ?.let { DepthCheck(proposal.depthMetres, it.figureFor(storeys), it) },
            distances = testable.map {
                val kind = checkNotNull(it.distance)
                DistanceCheck(kind, site.distances.getValue(kind), it.figureFor(storeys), it)
            },
            untested = untested,
        )
    }

    private fun testFor(rule: CouncilRule) = LightLineTest(
        angleFromWallDegrees = rule.value,
        fromNearestEdge = when (rule.lineStart) {
            LineStart.WINDOW_MIDDLE -> false
            LineStart.WINDOW_NEAREST_EDGE -> true
            LineStart.NOT_STATED, LineStart.NOT_APPLICABLE -> error("The rule doesn't say where its light line starts")
        },
        allowedPastMetres = rule.allowedPastLineMetres ?: 0.0,
    )
}
