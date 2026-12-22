package lightline.rulebook

/**
 * Decides which of the model's rules can be kept. A rule is dropped unless all its quotes are in the guide word for
 * word, and every figure it uses is in those quotes.
 *
 * This proves the words and figures come from the guide. It can't prove the model understood them, for example
 * whether a rule is for one storey or two. That still needs a person to read the quote beside the rule.
 */
class RuleChecker(pages: List<String>) {
    private val quotes = QuoteChecker(pages)

    fun check(proposed: List<ProposedRule>): CheckedRules {
        val accepted = mutableListOf<ProposedRule>()
        val rejected = mutableListOf<RejectedRule>()
        for (rule in proposed) {
            val reasons = shapeProblems(rule).toMutableList()
            val placed = rule.quotes.map { quote ->
                val page = quotes.findPage(quote.text, quote.pdfPage)
                if (page == null) reasons += "Not in the guide word for word: \"${quote.text}\""
                // The words are what count. If the model gave the wrong page, the real one is used.
                quote.copy(pdfPage = page ?: quote.pdfPage)
            }
            val figures = rule.quotes.flatMap { figuresIn(it.text) }
            for (needed in listOfNotNull(rule.value, rule.allowedPastLineMetres)) {
                if (needed !in figures) reasons += "The figure ${plain(needed)} is not in the quotes"
            }
            if (reasons.isEmpty()) {
                val checked = rule.copy(quotes = placed)
                if (checked !in accepted) accepted += checked
            } else {
                rejected += RejectedRule(rule, reasons)
            }
        }
        return CheckedRules(accepted, rejected)
    }

    private fun shapeProblems(rule: ProposedRule): List<String> = buildList {
        if (rule.quotes.isEmpty()) add("No quote given")
        for (quote in rule.quotes) {
            val words = quote.text.trim().split(Regex("\\s+")).size
            if (words < MIN_QUOTE_WORDS) add("Quote too short to prove anything: \"${quote.text}\"")
            if (words > MAX_QUOTE_WORDS) add("Quote is $words words, over the limit of $MAX_QUOTE_WORDS")
        }
        if (rule.storeys.isEmpty() || rule.storeys.any { it !in 1..3 }) add("Storeys must be 1, 2 or 3")
        val sensible = when (rule.kind) {
            RuleKind.LIGHT_LINE -> rule.value > 0.0 && rule.value < 90.0
            RuleKind.MAX_DEPTH -> rule.value > 0.0 && rule.value <= 15.0
            RuleKind.MIN_DISTANCE -> rule.value > 0.0 && rule.value <= 60.0
        }
        if (!sensible) add("${plain(rule.value)} is not a sensible figure for this kind of rule")
        if ((rule.kind == RuleKind.LIGHT_LINE) == (rule.lineStart == LineStart.NOT_APPLICABLE)) {
            add("The line start doesn't fit this kind of rule")
        }
        if (rule.kind != RuleKind.LIGHT_LINE && rule.allowedPastLineMetres != null) {
            add("Only a light line can have an allowance past the line")
        }
        if ((rule.kind == RuleKind.MIN_DISTANCE) == (rule.distanceBetween == DistanceBetween.NOT_APPLICABLE)) {
            add("What the distance is between doesn't fit this kind of rule")
        }
    }

    companion object {
        const val MIN_QUOTE_WORDS = 5

        /** Keeps quotes short, because the guides are the councils' copyright. */
        const val MAX_QUOTE_WORDS = 70

        private val NUMBER = Regex("""(?<![\d.])\d+(?:\.\d+)?""")
        private val WORDS = listOf(
            "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
        )

        /** Every figure in the text. "Four metres" counts as 4, but "two storey" is a height, not a figure to match. */
        internal fun figuresIn(text: String): Set<Double> {
            val digits = NUMBER.findAll(text).map { it.value.toDouble() }
            val spelled = WORDS.withIndex().filter { (_, word) ->
                Regex("""\b$word\s+met(re|er)s?\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
            }.map { (index, _) -> index + 1.0 }
            return (digits + spelled).toSet()
        }

        private fun plain(value: Double): String = value.toString().removeSuffix(".0")
    }
}
