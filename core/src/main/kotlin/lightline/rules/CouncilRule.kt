package lightline.rules

import lightline.rulebook.DistanceBetween
import lightline.rulebook.LineStart
import lightline.rulebook.Outcome
import lightline.rulebook.ProposedRule
import lightline.rulebook.Quote
import lightline.rulebook.RuleKind

/** What a council's minimum distance is measured between. */
enum class DistanceKind(internal val asRead: DistanceBetween) {
    BACK_TO_BACK(DistanceBetween.BACK_TO_BACK),
    WINDOW_TO_WINDOW(DistanceBetween.WINDOW_TO_WINDOW),
    WINDOW_TO_OTHER_ROOM(DistanceBetween.OTHER),
    WINDOW_TO_BLANK_WALL(DistanceBetween.WINDOW_TO_BLANK_WALL),
    WINDOW_TO_BOUNDARY(DistanceBetween.WINDOW_TO_BOUNDARY),
    SIDE_TO_BOUNDARY(DistanceBetween.OTHER),
}

/** What has to be true of the homes for a rule to apply. */
enum class AppliesWhen { ALWAYS, TERRACED_OR_SEMI, DETACHED, NEXT_DOOR_HAS_SINGLE_STOREY_EXTENSION }

/**
 * One rule the app can test, from the corrected packs in `rulepacks/corrected`.
 *
 * It starts as what the AI model read ([ProposedRule]). A review against the guide then fixed the misreadings and
 * said when each rule applies in a form the code can act on.
 */
data class CouncilRule(
    val kind: RuleKind,
    val storeys: List<Int>,
    /** Degrees for a light line, metres for the rest. */
    val value: Double,
    /** Metres added for each storey above the lowest one the rule covers. */
    val extraPerStoreyMetres: Double?,
    val lineStart: LineStart,
    val allowedPastLineMetres: Double?,
    /** Null unless this is a minimum distance. */
    val distance: DistanceKind?,
    val outcome: Outcome,
    val paragraph: String,
    val appliesWhen: AppliesWhen,
    val condition: String,
    val quotes: List<Quote>,
) {
    /** The figure for this height of extension. */
    fun figureFor(storeyCount: Int): Double {
        require(storeyCount in storeys) { "This rule doesn't cover $storeyCount storeys" }
        return value + (extraPerStoreyMetres ?: 0.0) * (storeyCount - storeys.min())
    }

    /** The rule in the shape the quote checker takes, so a correction is held to the same test as the model's answer. */
    fun asProposed() = ProposedRule(
        kind = kind,
        storeys = storeys,
        value = value,
        lineStart = lineStart,
        allowedPastLineMetres = allowedPastLineMetres,
        distanceBetween = distance?.asRead ?: DistanceBetween.NOT_APPLICABLE,
        outcome = outcome,
        paragraph = paragraph,
        condition = condition,
        quotes = quotes,
    )
}

/** One council's rules, with where they came from. */
data class CouncilGuide(
    val id: String,
    /** Short enough for the dial, such as "Reading". */
    val name: String,
    val council: String,
    val guide: String,
    val date: String,
    val url: String,
    val pdfSha256: String,
    val rules: List<CouncilRule>,
)
