package lightline.rules

import lightline.rulebook.RuleKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CouncilGuidesTest {
    @Test
    fun `all three councils are built in`() {
        assertEquals(listOf("Reading", "Kirklees", "Sefton"), CouncilGuides.all.map { it.name })
        assertEquals(listOf(5, 9, 5), CouncilGuides.all.map { it.rules.size })
    }

    @Test
    fun `every rule has a quote and the right kind of figure`() {
        for (guide in CouncilGuides.all) for (rule in guide.rules) {
            assertTrue(rule.quotes.isNotEmpty() && rule.storeys.isNotEmpty(), "${guide.name} ${rule.paragraph}")
            assertEquals(rule.kind == RuleKind.MIN_DISTANCE, rule.distance != null, "${guide.name} ${rule.paragraph}")
        }
    }

    @Test
    fun `every council has exactly one light line for each height of an ordinary terrace extension`() {
        for (guide in CouncilGuides.all) for (storeys in 1..2) {
            val lines = guide.rules.filter {
                it.kind == RuleKind.LIGHT_LINE && storeys in it.storeys && it.appliesWhen == AppliesWhen.ALWAYS
            }
            assertEquals(1, lines.size, "${guide.name}, $storeys storeys")
        }
    }
}
