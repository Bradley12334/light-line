package lightline.rulebook

/** What a rule limits. */
enum class RuleKind { LIGHT_LINE, MAX_DEPTH, MIN_DISTANCE }

/** Where on the neighbour's window a light line starts. */
enum class LineStart { WINDOW_MIDDLE, WINDOW_NEAREST_EDGE, NOT_STATED, NOT_APPLICABLE }

/** The two things a minimum distance is measured between. */
enum class DistanceBetween { BACK_TO_BACK, WINDOW_TO_WINDOW, WINDOW_TO_BLANK_WALL, WINDOW_TO_BOUNDARY, OTHER, NOT_APPLICABLE }

/** FAIL when the guide rules it out, FLAG when it leaves room for a good reason. */
enum class Outcome { FAIL, FLAG }

/** Words copied from the guide, and the PDF page they are said to be on. Pages count from 1 at the front of the file. */
data class Quote(val pdfPage: Int, val text: String)

/** One rule as the AI model read it. Nothing here is trusted until [RuleChecker] has checked it. */
data class ProposedRule(
    val kind: RuleKind,
    /** The extension heights it covers: 1, 2 or 3 storeys. */
    val storeys: List<Int>,
    /** Degrees for a light line, metres for the rest. */
    val value: Double,
    val lineStart: LineStart = LineStart.NOT_APPLICABLE,
    /** Metres an extension may go past the light line before it breaks the rule. Null when the guide gives none. */
    val allowedPastLineMetres: Double? = null,
    val distanceBetween: DistanceBetween = DistanceBetween.NOT_APPLICABLE,
    val outcome: Outcome,
    /** The guide's paragraph or section number, as printed. */
    val paragraph: String,
    /** When the rule applies, in plain words. Empty when it always does. */
    val condition: String,
    val quotes: List<Quote>,
)

data class RejectedRule(val rule: ProposedRule, val reasons: List<String>)

/** The rules that passed every check, and the ones that didn't with the reasons. */
data class CheckedRules(val accepted: List<ProposedRule>, val rejected: List<RejectedRule>)
