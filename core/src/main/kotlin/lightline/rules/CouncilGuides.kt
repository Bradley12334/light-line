package lightline.rules

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lightline.rulebook.LineStart
import lightline.rulebook.Outcome
import lightline.rulebook.Quote
import lightline.rulebook.RuleKind

/** The councils on the dial, read from the corrected rule packs that are built into the app. */
object CouncilGuides {
    val reading: CouncilGuide by lazy { load("reading") }
    val kirklees: CouncilGuide by lazy { load("kirklees") }
    val sefton: CouncilGuide by lazy { load("sefton") }

    /** In the order they sit round the dial. */
    val all: List<CouncilGuide> by lazy { listOf(reading, kirklees, sefton) }

    private fun load(id: String): CouncilGuide {
        val stream = checkNotNull(CouncilGuides::class.java.getResourceAsStream("/lightline/rulepacks/$id.json")) {
            "The $id rule pack isn't in the build"
        }
        return parse(stream.use { it.readBytes().decodeToString() })
    }

    internal fun parse(text: String): CouncilGuide = Json.parseToJsonElement(text).jsonObject.let { pack ->
        CouncilGuide(
            id = pack.text("id"),
            name = pack.text("name"),
            council = pack.text("council"),
            guide = pack.text("guide"),
            date = pack.text("date"),
            url = pack.text("url"),
            pdfSha256 = pack.text("pdf_sha256"),
            rules = pack.field("rules").jsonArray.map { rule(it.jsonObject) },
        )
    }

    private fun rule(node: JsonObject) = CouncilRule(
        kind = pick<RuleKind>(node.text("kind")),
        storeys = node.field("storeys").jsonArray.map { it.jsonPrimitive.int },
        value = node.field("value").jsonPrimitive.double,
        extraPerStoreyMetres = node.numberOrNull("extra_per_storey_metres"),
        lineStart = pick<LineStart>(node.text("line_start")),
        allowedPastLineMetres = node.numberOrNull("allowed_past_line_metres"),
        distance = node.text("distance_between").takeIf { it != "not_applicable" }?.let { pick<DistanceKind>(it) },
        outcome = pick<Outcome>(node.text("outcome")),
        paragraph = node.text("paragraph"),
        appliesWhen = pick<AppliesWhen>(node.text("applies_when")),
        condition = node.text("condition"),
        quotes = node.field("quotes").jsonArray.map {
            Quote(it.jsonObject.field("pdf_page").jsonPrimitive.int, it.jsonObject.text("text"))
        },
    )

    private fun JsonObject.field(name: String): JsonElement = requireNotNull(this[name]) { "The rule pack has no $name" }

    private fun JsonObject.text(name: String): String = field(name).jsonPrimitive.content

    private fun JsonObject.numberOrNull(name: String): Double? =
        field(name).takeIf { it != JsonNull }?.jsonPrimitive?.double

    private inline fun <reified T : Enum<T>> pick(name: String): T = enumValueOf(name.uppercase())
}
