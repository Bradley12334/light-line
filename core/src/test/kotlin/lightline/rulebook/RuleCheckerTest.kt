package lightline.rulebook

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The guide text in these tests is made up, not copied from a council.
class RuleCheckerTest {
    private val checker = RuleChecker(
        listOf(
            "Cover",
            "3.1 Two storey extensions must not cross a 45\u00B0 line from the middle of a window. " +
                "3.2 Rear extensions should be no deeper than four metres on a shared boundary.",
        ),
    )
    private val line = ProposedRule(
        kind = RuleKind.LIGHT_LINE,
        storeys = listOf(2),
        value = 45.0,
        lineStart = LineStart.WINDOW_MIDDLE,
        outcome = Outcome.FAIL,
        paragraph = "3.1",
        condition = "",
        quotes = listOf(Quote(2, "Two storey extensions must not cross a 45\u00B0 line from the middle of a window.")),
    )
    private val depth = ProposedRule(
        kind = RuleKind.MAX_DEPTH,
        storeys = listOf(1, 2),
        value = 4.0,
        outcome = Outcome.FLAG,
        paragraph = "3.2",
        condition = "on a shared boundary",
        quotes = listOf(Quote(2, "Rear extensions should be no deeper than four metres")),
    )

    private fun reasonsFor(rule: ProposedRule) = checker.check(listOf(rule)).rejected.single().reasons

    @Test
    fun `keeps rules whose words and figures are in the guide`() {
        assertEquals(listOf(line, depth), checker.check(listOf(line, depth)).accepted)
    }

    @Test
    fun `puts the page right when the model gets it wrong`() {
        val wrongPage = line.copy(quotes = line.quotes.map { it.copy(pdfPage = 1) })
        assertEquals(listOf(line), checker.check(listOf(wrongPage)).accepted)
    }

    @Test
    fun `drops a rule with a made up quote`() {
        val madeUp = line.copy(quotes = listOf(Quote(2, "Two storey extensions must never cross a 45\u00B0 line")))
        assertTrue(reasonsFor(madeUp).single().startsWith("Not in the guide word for word"))
    }

    @Test
    fun `drops a rule when any one of its quotes is made up`() {
        val oneBad = line.copy(quotes = line.quotes + Quote(2, "The line starts at the window sill"))
        assertEquals(1, reasonsFor(oneBad).size)
    }

    @Test
    fun `drops a rule whose figure is not in a real quote`() {
        assertEquals(listOf("The figure 60 is not in the quotes"), reasonsFor(line.copy(value = 60.0)))
        assertEquals(listOf("The figure 3 is not in the quotes"), reasonsFor(line.copy(allowedPastLineMetres = 3.0)))
    }

    @Test
    fun `the storeys in a quote don't count as a figure`() {
        assertEquals(setOf(45.0), RuleChecker.figuresIn("two storey extensions and a 45o line"))
        assertEquals(setOf(4.0), RuleChecker.figuresIn("no more than Four metres"))
        assertEquals(setOf(4.5, 21.0), RuleChecker.figuresIn("4.5m deep and 21 metres apart."))
    }

    @Test
    fun `drops rules that don't make sense`() {
        assertEquals(1, reasonsFor(line.copy(storeys = emptyList())).size)
        assertEquals(1, reasonsFor(line.copy(lineStart = LineStart.NOT_APPLICABLE)).size)
        assertEquals(1, reasonsFor(depth.copy(distanceBetween = DistanceBetween.OTHER)).size)
        assertTrue("No quote given" in reasonsFor(line.copy(quotes = emptyList())))
        assertTrue(reasonsFor(depth.copy(quotes = listOf(Quote(2, "four metres")))).single().startsWith("Quote too short"))
    }

    @Test
    fun `the same rule twice is kept once`() {
        assertEquals(1, checker.check(listOf(line, line)).accepted.size)
    }
}
