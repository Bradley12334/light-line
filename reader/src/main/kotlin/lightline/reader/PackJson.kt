package lightline.reader

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import lightline.rulebook.CheckedRules
import lightline.rulebook.DistanceBetween
import lightline.rulebook.LineStart
import lightline.rulebook.Outcome
import lightline.rulebook.ProposedRule
import lightline.rulebook.Quote
import lightline.rulebook.RuleKind

/** Turns the model's answer into rules, and checked rules into the pack file. */
object PackJson {
    fun parseAnswer(answer: String): List<ProposedRule> = json.readTree(answer).required("rules").map(::parseRule)

    fun parseRule(node: JsonNode) = ProposedRule(
        kind = pick<RuleKind>(node, "kind"),
        storeys = node.required("storeys").map { it.asInt() }.distinct().sorted(),
        value = node.required("value").asDouble(),
        lineStart = pick<LineStart>(node, "line_start"),
        allowedPastLineMetres = node.required("allowed_past_line_metres").takeIf { it.isNumber }?.asDouble(),
        distanceBetween = pick<DistanceBetween>(node, "distance_between"),
        outcome = pick<Outcome>(node, "outcome"),
        paragraph = node.required("paragraph").asText().trim(),
        condition = node.required("condition").asText().trim(),
        quotes = node.required("quotes").map { Quote(it.required("pdf_page").asInt(), it.required("text").asText()) },
    )

    fun pack(guide: Guide, text: GuideText, checked: CheckedRules): ObjectNode = json.createObjectNode().apply {
        put("council", guide.council)
        put("guide", guide.title)
        put("date", guide.date)
        put("url", guide.url)
        put("pdf_sha256", text.sha256)
        put("read_by", HaikuReader.MODEL)
        put("prompt_version", RulePrompt.VERSION)
        putArray("rules").apply { checked.accepted.forEach { add(ruleNode(it)) } }
        putArray("rejected").apply {
            checked.rejected.forEach { rejected ->
                addObject().apply {
                    putArray("reasons").apply { rejected.reasons.forEach { add(it) } }
                    set<JsonNode>("rule", ruleNode(rejected.rule))
                }
            }
        }
    }

    private fun ruleNode(rule: ProposedRule): ObjectNode = json.createObjectNode().apply {
        put("kind", rule.kind.name.lowercase())
        putArray("storeys").apply { rule.storeys.forEach { add(it) } }
        put("value", rule.value)
        put("line_start", rule.lineStart.name.lowercase())
        put("allowed_past_line_metres", rule.allowedPastLineMetres)
        put("distance_between", rule.distanceBetween.name.lowercase())
        put("outcome", rule.outcome.name.lowercase())
        put("paragraph", rule.paragraph)
        put("condition", rule.condition)
        putArray("quotes").apply {
            rule.quotes.forEach { quote -> addObject().put("pdf_page", quote.pdfPage).put("text", quote.text) }
        }
    }

    private inline fun <reified T : Enum<T>> pick(node: JsonNode, field: String): T =
        enumValueOf(node.required(field).asText().uppercase())
}
