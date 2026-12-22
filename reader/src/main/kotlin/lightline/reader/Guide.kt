package lightline.reader

import com.fasterxml.jackson.databind.ObjectMapper
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.io.File
import java.security.MessageDigest

val json = ObjectMapper()

/** A council guide the reader knows about. The list is in guides.json. */
data class Guide(val id: String, val council: String, val title: String, val date: String, val url: String) {
    companion object {
        fun all(): List<Guide> {
            val stream = checkNotNull(Guide::class.java.getResourceAsStream("/guides.json")) { "guides.json is missing" }
            return stream.use { json.readTree(it) }.map {
                Guide(it["id"].asText(), it["council"].asText(), it["title"].asText(), it["date"].asText(), it["url"].asText())
            }
        }
    }
}

/** The words of a PDF, page by page, and the file's SHA-256 so a pack says exactly which file it came from. */
class GuideText(val pages: List<String>, val sha256: String) {
    companion object {
        fun read(file: File): GuideText {
            val bytes = file.readBytes()
            require(bytes.size > 4 && String(bytes, 0, 5, Charsets.ISO_8859_1) == "%PDF-") { "${file.name} is not a PDF" }
            val pages = Loader.loadPDF(bytes).use { document ->
                (1..document.numberOfPages).map { page ->
                    PDFTextStripper().apply {
                        startPage = page
                        endPage = page
                    }.getText(document)
                }
            }
            require(pages.sumOf { it.length } > 1000) { "${file.name} has almost no text, so it may be a scan" }
            return GuideText(pages, sha256(bytes))
        }
    }
}

fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
