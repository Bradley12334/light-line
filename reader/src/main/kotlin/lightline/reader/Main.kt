package lightline.reader

import com.anthropic.errors.AnthropicException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import lightline.rulebook.CheckedRules
import lightline.rulebook.ProposedRule
import lightline.rulebook.RuleChecker
import lightline.rulebook.RuleKind
import lightline.rules.CouncilGuide
import lightline.rules.CouncilGuides
import java.io.File
import java.time.Instant
import kotlin.system.exitProcess

private const val CAP_DOLLARS = 0.10

/**
 * Usage: reader <folder with the PDFs, named by guide id> <folder for the packs> [--text-only]
 *
 * With --text-only it saves the words it gets out of each PDF and stops, so it costs nothing and needs no key.
 *
 * reader <folder with the PDFs> --check-corrected holds the corrected packs built into the app to the same quote test
 * as the model's answers. That is free as well.
 */
fun main(args: Array<String>) {
    val folders = args.filterNot { it.startsWith("--") }
    if ("--check-corrected" in args && folders.size == 1) exitProcess(if (checkCorrected(File(folders.single()))) 0 else 1)
    if (folders.size != 2) {
        System.err.println("Usage: reader <PDF folder> <pack folder> [--text-only]")
        exitProcess(2)
    }
    val (pdfFolder, packFolder) = folders.map(::File)
    val textOnly = "--text-only" in args
    val budget = Budget(CAP_DOLLARS)
    val reader = HaikuReader(budget)
    var failures = 0

    for (guide in Guide.all()) {
        println("\n${guide.council}, ${guide.title}")
        try {
            val file = File(pdfFolder, "${guide.id}.pdf")
            if (!file.exists()) error("${file.path} is missing. Download it from ${guide.url}")
            val text = GuideText.read(file)
            println("  ${text.pages.size} pages, SHA-256 ${text.sha256}")
            if (textOnly) saveText(guide, text, packFolder) else readGuide(guide, text, packFolder, reader)
        } catch (e: UnauthorizedException) {
            System.err.println("STOPPED: Anthropic didn't accept the API key. Nothing was spent on this guide.")
            exitProcess(1)
        } catch (e: RateLimitException) {
            failures++
            println("  FAILED: too many requests or no credit left. ${e.message}")
        } catch (e: AnthropicServiceException) {
            failures++
            println("  FAILED: the Claude API answered ${e.statusCode()}. ${e.message}")
        } catch (e: AnthropicException) {
            failures++
            println("  FAILED: could not reach the Claude API. ${e.message}")
        } catch (e: Exception) {
            failures++
            println("  FAILED: ${e.message}")
        }
    }
    if (!textOnly) println("\nSpent this run: $${"%.4f".format(budget.spent)} at list prices (cap $${"%.2f".format(CAP_DOLLARS)})")
    if (failures > 0) exitProcess(1)
}

private fun readGuide(guide: Guide, text: GuideText, packFolder: File, reader: HaikuReader) {
    val answerFile = File(packFolder, "logs/${guide.id}.json")
    val saved = answerFile.takeIf { it.exists() }?.let { json.readTree(it) }?.takeIf {
        it.path("pdf_sha256").asText() == text.sha256 && it.path("prompt_version").asText() == RulePrompt.VERSION
    }
    val answer = if (saved != null) {
        println("  Using the saved answer, so this costs nothing")
        saved.required("answer").asText()
    } else {
        val fresh = reader.read(guide, text)
        println("  ${fresh.inputTokens} tokens in, ${fresh.outputTokens} out, $${"%.4f".format(fresh.dollars)}")
        // The prompt log. The guide's own text is left out because it is the council's copyright.
        val log = json.createObjectNode().apply {
            put("asked_at", Instant.now().toString())
            put("model", HaikuReader.MODEL)
            put("prompt_version", RulePrompt.VERSION)
            put("pdf_sha256", text.sha256)
            put("input_tokens", fresh.inputTokens)
            put("output_tokens", fresh.outputTokens)
            put("system_prompt", RulePrompt.SYSTEM)
            put("answer", fresh.text)
        }
        save(answerFile, log)
        fresh.text
    }

    val checked = RuleChecker(text.pages).check(PackJson.parseAnswer(answer))
    save(File(packFolder, "${guide.id}.json"), PackJson.pack(guide, text, checked))
    print(report(checked))
}

/** True when every corrected rule's quotes and figures are in its guide word for word. */
private fun checkCorrected(pdfFolder: File): Boolean = CouncilGuides.all.map { guide ->
    println("\n${guide.council}, ${guide.guide}, corrected")
    val file = File(pdfFolder, "${guide.id}.pdf")
    if (!file.exists()) {
        println("  FAILED: ${file.path} is missing. Download it from ${guide.url}")
        return@map false
    }
    val text = GuideText.read(file)
    if (text.sha256 != guide.pdfSha256) {
        println("  FAILED: this isn't the PDF the rules came from")
        return@map false
    }
    val problems = correctedProblems(guide, text.pages)
    problems.forEach { println("  FAILED: $it") }
    println("  ${guide.rules.size} rules checked, ${problems.size} problems")
    problems.isEmpty()
}.all { it }

internal fun correctedProblems(guide: CouncilGuide, pages: List<String>): List<String> {
    val checker = RuleChecker(pages)
    return guide.rules.flatMap { rule ->
        // The checker looks for a rule's value in its quotes, so the extra for each storey is put through as one too.
        val extra = rule.extraPerStoreyMetres?.let { rule.asProposed().copy(value = it) }
        listOfNotNull(rule.asProposed(), extra).flatMap { proposed ->
            val checked = checker.check(listOf(proposed))
            checked.rejected.flatMap { it.reasons } + checked.accepted.flatMap { kept ->
                kept.quotes.zip(proposed.quotes).filter { (found, given) -> found != given }
                    .map { (found, given) -> "On page ${found.pdfPage}, not ${given.pdfPage}: \"${given.text}\"" }
            }
        }
    }
}

private fun saveText(guide: Guide, text: GuideText, packFolder: File) {
    val file = File(packFolder, "text/${guide.id}.txt")
    file.parentFile.mkdirs()
    file.writeText(RulePrompt.user(guide, text))
    println("  Words saved to ${file.path}")
}

private fun save(file: File, node: Any) {
    file.parentFile.mkdirs()
    file.writeText(json.writerWithDefaultPrettyPrinter().writeValueAsString(node) + "\n")
}

internal fun report(checked: CheckedRules): String = buildString {
    appendLine("  ${checked.accepted.size} rules kept, ${checked.rejected.size} dropped")
    for (rule in checked.accepted) {
        appendLine("  KEPT     ${describe(rule)}")
        rule.quotes.forEach { appendLine("           p${it.pdfPage}: \"${it.text}\"") }
    }
    for (rejected in checked.rejected) {
        appendLine("  DROPPED  ${describe(rejected.rule)}")
        rejected.reasons.forEach { appendLine("           $it") }
    }
}

private fun describe(rule: ProposedRule): String = buildString {
    val figure = rule.value.toString().removeSuffix(".0")
    append(rule.storeys.joinToString("/")).append(" storey: ")
    append(
        when (rule.kind) {
            RuleKind.LIGHT_LINE -> "$figure° light line, ${rule.lineStart.plain()}"
            RuleKind.MAX_DEPTH -> "at most $figure m deep"
            RuleKind.MIN_DISTANCE -> "at least $figure m, ${rule.distanceBetween.plain()}"
        },
    )
    rule.allowedPastLineMetres?.let { append(", up to ${it.toString().removeSuffix(".0")} m past it allowed") }
    append(" (${rule.outcome.name.lowercase()})")
    if (rule.condition.isNotEmpty()) append(", ${rule.condition}")
}

private fun Enum<*>.plain() = name.lowercase().replace('_', ' ')
