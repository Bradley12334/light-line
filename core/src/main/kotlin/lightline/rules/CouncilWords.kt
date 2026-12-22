package lightline.rules

import lightline.rulebook.RuleKind

/**
 * What the guide says on one page about a rule, ready to show in the app.
 *
 * Each quote keeps its own quotation marks, because the guide may have more words between them. An ellipsis marks a
 * quote that starts or stops part way through a sentence. A raised "o" used as a degree sign, which a PDF stores as
 * "45o", is shown as "45°". Nothing else in the council's words is changed.
 */
data class CouncilPassage(
    val pdfPage: Int,
    val text: String,
    /** Where the rule's own figures are in [text], so they can be highlighted. */
    val figures: List<IntRange>,
)

/** The council's own words behind this rule, in the order of its guide, one passage for each page. */
fun CouncilRule.passages(): List<CouncilPassage> {
    val figure = figurePattern()
    return quotes.groupBy { it.pdfPage }.toSortedMap().map { (page, onPage) ->
        val text = onPage.joinToString(" ") { quoted(it.text) }
        CouncilPassage(page, text, figure.findAll(text).map { it.range }.toList())
    }
}

/** Where to find the rule in its guide, such as "paragraph 5.6" or "Annex 1". */
val CouncilRule.place: String
    get() = when {
        !paragraph.first().isDigit() -> paragraph
        " and " in paragraph -> "paragraphs $paragraph"
        else -> "paragraph $paragraph"
    }

private val RAISED_O = Regex("""(?<=\d)o\b""")

private fun quoted(asStored: String): String {
    val words = asStored.replace(RAISED_O, "°")
    val before = if (words.first().isLowerCase()) "… " else ""
    val after = if (words.last() in ".:;") "" else " …"
    return "“$before$words$after”"
}

/** Finds the rule's angle as "45°" or "45-degree", and its lengths as "4m" or "4 metres". */
private fun CouncilRule.figurePattern(): Regex {
    val angle = value.takeIf { kind == RuleKind.LIGHT_LINE }
    val metres = if (angle == null) value else allowedPastLineMetres
    return listOfNotNull(
        angle?.let { """${plain(it)}(?:\s?°|[- ]degree)""" },
        metres?.let { """${plain(it)}\s?m(?:etres?)?\b""" },
    ).joinToString("|", prefix = """(?<![\d.])(?:""", postfix = ")").toRegex(RegexOption.IGNORE_CASE)
}

private fun plain(value: Double): String = Regex.escape(value.toString().removeSuffix(".0"))
