package lightline.rulebook

import java.text.Normalizer

/**
 * Checks that a quote is in a guide word for word.
 *
 * Only the way the text is laid out is ignored: line breaks, spacing, curly or straight quote marks, dash styles,
 * joined letters such as the single character "ﬁ", and words split by a hyphen at the end of a line. Every word,
 * number, capital letter and punctuation mark inside the quote has to match, in order, with nothing left out.
 *
 * @param pages the text of each PDF page, first page first.
 */
class QuoteChecker(pages: List<String>) {
    // A hyphen at the end of a line can belong to the word ("two-storey") or only to the line break ("exten-sion"),
    // and the PDF doesn't say which. So each page is kept both ways, and a quote has to match one of them.
    private val readings: List<List<String>> = listOf(
        pages.map { tidy(it.replace(LINE_END_HYPHEN, "$1-")) },
        pages.map { tidy(it.replace(LINE_END_HYPHEN, "$1")) },
    )

    /** The PDF page the quote is on, counting from 1, or null when it isn't in the guide. Looks at [expectedPage] first. */
    fun findPage(quote: String, expectedPage: Int = 1): Int? {
        val wanted = tidy(quote)
        if (wanted.none { it.isLetterOrDigit() }) return null
        val pageCount = readings.first().size
        val order = (listOf(expectedPage) + (1..pageCount)).filter { it in 1..pageCount }.distinct()
        order.firstOrNull { page -> readings.any { containsWords(it[page - 1], wanted) } }?.let { return it }
        // A sentence can run over the foot of a page
        return (1 until pageCount).firstOrNull { page ->
            readings.any { containsWords("${it[page - 1]} ${it[page]}", wanted) }
        }
    }

    companion object {
        private val LINE_END_HYPHEN = Regex("""(\p{L})[-\u2010\u2011\u00AD][ \t]*\r?\n\s*(?=\p{L})""")
        private val SINGLE_QUOTES = Regex("[\u2018\u2019\u201A\u2032]")
        private val DOUBLE_QUOTES = Regex("[\u201C\u201D\u201E\u2033]")
        private val DASHES = Regex("[\u2010-\u2015\u2212]")
        private val SPACES = Regex("""[\s\u00A0\u2000-\u200B\u202F\uFEFF]+""")
        private val LIGATURES = Regex("[\uFB00-\uFB06]")

        internal fun tidy(text: String): String = text
            .replace(LIGATURES) { Normalizer.normalize(it.value, Normalizer.Form.NFKC) }
            .replace("\u00AD", "")
            .replace(SINGLE_QUOTES, "'")
            .replace(DOUBLE_QUOTES, "\"")
            .replace(DASHES, "-")
            .replace(SPACES, " ")
            .trim()

        /** True when [words] is in [text] without starting or ending part way through a word or number. */
        private fun containsWords(text: String, words: String): Boolean {
            var at = text.indexOf(words)
            while (at >= 0) {
                val end = at + words.length
                val startsClean = at == 0 || !joins(text, at)
                val endsClean = end == text.length || !joins(text, end)
                if (startsClean && endsClean) return true
                at = text.indexOf(words, at + 1)
            }
            return false
        }

        /** True when cutting [text] at [index] would split a word, or a number such as 4.5. */
        private fun joins(text: String, index: Int): Boolean {
            val before = text[index - 1]
            val after = text[index]
            if (before.isLetterOrDigit() && after.isLetterOrDigit()) return true
            val decimalAfter = before.isDigit() && after == '.' && text.getOrNull(index + 1)?.isDigit() == true
            val decimalBefore = before == '.' && after.isDigit() && text.getOrNull(index - 2)?.isDigit() == true
            return decimalAfter || decimalBefore
        }
    }
}
