package lightline.reader

import lightline.rulebook.LineStart
import lightline.rulebook.RuleChecker
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

// The guide here is made up, and the answers are written by hand. No test calls the API.
class ReaderTest {
    @TempDir
    lateinit var folder: File

    private val guide = Guide("test", "Test Council", "Test Guide", "2026", "https://example.com/guide.pdf")

    private fun samplePdf(): File = File(folder, "test.pdf").also { file ->
        PDDocument().use { document ->
            for (lines in listOf(
                List(40) { "Introductory words that are only here to fill the page." },
                listOf("4.1 A two storey rear extension must stay behind a line at 45 degrees", "from the middle of the window next door."),
            )) {
                val page = PDPage().also(document::addPage)
                PDPageContentStream(document, page).use { content ->
                    content.beginText()
                    content.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 11f)
                    content.setLeading(14f)
                    content.newLineAtOffset(50f, 700f)
                    lines.forEach { content.showText(it); content.newLine() }
                    content.endText()
                }
            }
            document.save(file)
        }
    }

    private fun answer(quote: String) = """
        {"rules":[{"quotes":[{"pdf_page":2,"text":"$quote"}],"kind":"light_line","storeys":[2],"value":45,
        "line_start":"window_middle","allowed_past_line_metres":null,"distance_between":"not_applicable",
        "outcome":"fail","paragraph":"4.1","condition":""}]}
    """.trimIndent()

    @Test
    fun `a true quote from a PDF is kept and a changed one is dropped`() {
        val text = GuideText.read(samplePdf())
        val checker = RuleChecker(text.pages)
        val good = checker.check(PackJson.parseAnswer(answer("must stay behind a line at 45 degrees from the middle of the window next door.")))
        assertEquals(LineStart.WINDOW_MIDDLE, good.accepted.single().lineStart)
        val bad = checker.check(PackJson.parseAnswer(answer("must stay behind a line at 45 degrees from the edge of the window next door.")))
        assertEquals(0, bad.accepted.size)
        assertEquals(1, bad.rejected.size)
        assertTrue("DROPPED" in report(bad))
    }

    @Test
    fun `a pack's rules can be read back`() {
        val text = GuideText.read(samplePdf())
        val checked = RuleChecker(text.pages).check(PackJson.parseAnswer(answer("must stay behind a line at 45 degrees")))
        val pack = PackJson.pack(guide, text, checked)
        assertEquals(checked.accepted, pack["rules"].map(PackJson::parseRule))
        assertEquals(64, pack["pdf_sha256"].asText().length)
    }

    @Test
    fun `a web page saved as a PDF is refused`() {
        val file = File(folder, "page.pdf").apply { writeText("<html>Not found</html>") }
        assertFailsWith<IllegalArgumentException> { GuideText.read(file) }
    }

    @Test
    fun `the prompt marks every page`() {
        val prompt = RulePrompt.user(guide, GuideText(listOf("first", "second"), ""))
        assertTrue("=== PDF page 1 ===\nfirst" in prompt && "=== PDF page 2 ===\nsecond" in prompt)
    }

    @Test
    fun `the budget stops a call that could go over the cap`() {
        val budget = Budget(0.02)
        budget.requireRoomFor(Price.dollars(20_000, 16_000))
        budget.add(0.015)
        assertFailsWith<IllegalStateException> { budget.requireRoomFor(Price.dollars(20_000, 16_000)) }
        assertEquals(0.01, Price.dollars(100_000, 0), 1e-9)
        assertEquals(0.05, Price.dollars(100_000, 0) * 5, 1e-9)
        assertTrue(Price.dollars(100_001, 0) > 0.05)
    }

    @Test
    fun `the guide list is complete`() {
        assertEquals(listOf("reading", "kirklees", "sefton"), Guide.all().map { it.id })
        assertTrue(Guide.all().all { it.url.startsWith("https://") })
    }
}
