package lightline.rulebook

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// The guide text in these tests is made up, not copied from a council.
class QuoteCheckerTest {
    private val checker = QuoteChecker(
        listOf(
            "Contents\n1 Introduction",
            "2.1 A two-\nstorey exten-\nsion must stay behind the \u201Clight line\u201D and\nbe no more than 4.5 metres deep \u2013 al\uFB01resco.",
            "2.2 Homes should be at least 12m apart, unless the",
            "council agrees otherwise.",
        ),
    )

    @Test
    fun `finds a quote whatever the line breaks, quote marks and dashes look like`() {
        assertEquals(2, checker.findPage("must stay behind the \"light line\" and be no more than 4.5 metres deep - alfiresco"))
    }

    @Test
    fun `a hyphen at the end of a line can belong to the word or to the line break`() {
        assertEquals(2, checker.findPage("A two-storey"))
        assertEquals(2, checker.findPage("extension must stay behind"))
    }

    @Test
    fun `one changed word, a missing word or a changed number is not a match`() {
        assertNull(checker.findPage("must stay behind the \"light line\" and be no more than 5.5 metres deep"))
        assertNull(checker.findPage("should stay behind the \"light line\""))
        assertNull(checker.findPage("Homes should be 12m apart"))
        assertNull(checker.findPage("homes should be at least 12m apart"))
        assertNull(checker.findPage("Homes should be ... 12m apart"))
    }

    @Test
    fun `a quote can't stop part way through a number or a word`() {
        assertNull(checker.findPage("Homes should be at least 1"))
        assertNull(checker.findPage("be no more than 4"))
        assertNull(checker.findPage("Homes should be at least 12"))
    }

    @Test
    fun `gives the real page when the expected one is wrong or doesn't exist`() {
        assertEquals(3, checker.findPage("Homes should be at least 12m apart", expectedPage = 1))
        assertEquals(3, checker.findPage("Homes should be at least 12m apart", expectedPage = 99))
    }

    @Test
    fun `a sentence can run over two pages`() {
        assertEquals(3, checker.findPage("unless the council agrees otherwise."))
    }

    @Test
    fun `an empty quote is never a match`() {
        assertNull(checker.findPage("  "))
        assertNull(checker.findPage("..."))
    }
}
