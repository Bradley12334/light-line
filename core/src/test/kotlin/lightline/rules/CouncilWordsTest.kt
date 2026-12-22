package lightline.rules

import lightline.demo.DemoStreet
import lightline.rulebook.Quote
import lightline.rulebook.RuleKind
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CouncilWordsTest {
    private fun rule(guide: CouncilGuide, kind: RuleKind, storeys: Int, distance: DistanceKind? = null) =
        guide.rules.first { it.kind == kind && storeys in it.storeys && it.distance == distance }

    private fun highlighted(rule: CouncilRule) = rule.passages().flatMap { page -> page.figures.map { page.text.substring(it) } }

    @Test
    fun `every quote is shown whole, and every rule has its figure highlighted`() {
        for (guide in CouncilGuides.all) for (rule in guide.rules) {
            val passages = rule.passages()
            for (quote in rule.quotes) {
                assertTrue(quote.text.replace("45o", "45°") in passages.single { it.pdfPage == quote.pdfPage }.text, quote.text)
            }
            val figure = rule.value.toString().removeSuffix(".0")
            assertTrue(highlighted(rule).any { it.startsWith(figure) }, "${guide.name} ${rule.paragraph} $figure")
        }
    }

    @Test
    fun `only the rule's own figure is highlighted`() {
        // One sentence gives both angles, and another both distances.
        assertEquals(listOf("45°"), highlighted(rule(CouncilGuides.reading, RuleKind.LIGHT_LINE, 2)))
        assertEquals(listOf("60°"), highlighted(rule(CouncilGuides.reading, RuleKind.LIGHT_LINE, 1)))
        assertEquals(listOf("20m"), highlighted(rule(CouncilGuides.reading, RuleKind.MIN_DISTANCE, 2, DistanceKind.BACK_TO_BACK)))
        assertEquals(listOf("3 metres"), highlighted(rule(CouncilGuides.kirklees, RuleKind.MAX_DEPTH, 1)))
        assertEquals(listOf("1.5 metre"), highlighted(rule(CouncilGuides.kirklees, RuleKind.MIN_DISTANCE, 2, DistanceKind.SIDE_TO_BOUNDARY)))
        // The 3 m past the line is part of this rule
        assertEquals(listOf("45°", "45-Degree", "3m"), highlighted(rule(CouncilGuides.sefton, RuleKind.LIGHT_LINE, 1)))
    }

    @Test
    fun `cut sentences are marked and pages stay in order`() {
        val rule = rule(CouncilGuides.kirklees, RuleKind.MAX_DEPTH, 1).copy(
            quotes = listOf(Quote(9, "from the wall, such as"), Quote(2, "5.6 Extensions should:"), Quote(2, "be 3 metres deep.")),
        )
        assertEquals(
            listOf("“5.6 Extensions should:” “… be 3 metres deep.”", "“… from the wall, such as …”"),
            rule.passages().map { it.text },
        )
    }

    @Test
    fun `the place reads plainly`() {
        assertEquals("paragraph 7.1.1", CouncilGuides.reading.rules.first().place)
        assertEquals("paragraphs 5.8 and 5.9", rule(CouncilGuides.kirklees, RuleKind.MAX_DEPTH, 2).place)
        assertEquals("Annex 1", CouncilGuides.sefton.rules.first().place)
    }

    @Test
    fun `every check on the demo street has words that fit the panel`() {
        for (guide in CouncilGuides.all) for (storeys in 1..2) {
            for (line in DemoStreet.assess(guide, DemoStreet.START_DEPTH_METRES, storeys).summaryLines()) {
                // About 80 letters fit across the panel, and six lines down it. The page number goes on the end.
                val lines = line.rule.passages().sumOf { ceil((it.text.length + " PDF page 10".length) / 80.0).toInt() }
                assertTrue(lines <= 6, "${guide.name}, $storeys storeys, ${line.text}: $lines lines")
            }
        }
    }
}
