package lightline.reader

import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.MessageCountTokensParams
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason

/** The model's raw answer and what it cost. */
data class ModelAnswer(val text: String, val inputTokens: Long, val outputTokens: Long) {
    val dollars: Double get() = Price.dollars(inputTokens, outputTokens)
}

/** Claude Haiku 5.5 list prices, checked on 22 December 2026. Prompts over 100,000 tokens cost five times more. */
object Price {
    const val CHEAP_PROMPT_TOKENS = 100_000L

    fun dollars(inputTokens: Long, outputTokens: Long): Double {
        val rate = if (inputTokens <= CHEAP_PROMPT_TOKENS) 1.0 else 5.0
        return rate * (inputTokens * 0.10 + outputTokens * 0.50) / 1_000_000
    }
}

/** Keeps a running total and refuses a call that could take it over the cap. */
class Budget(val capDollars: Double) {
    var spent = 0.0
        private set

    fun requireRoomFor(worstCaseDollars: Double) = check(spent + worstCaseDollars <= capDollars) {
        "Stopped before spending: this guide could cost up to $${"%.3f".format(worstCaseDollars)}, " +
            "and only $${"%.3f".format(capDollars - spent)} of the $${"%.2f".format(capDollars)} cap is left"
    }

    fun add(dollars: Double) {
        spent += dollars
    }
}

/** Sends a guide to Claude Haiku. The key comes from ANTHROPIC_API_KEY and is never written anywhere. */
class HaikuReader(private val budget: Budget) {
    // No automatic retries, so one guide is never more than one paid call
    private val client by lazy { AnthropicOkHttpClient.builder().fromEnv().maxRetries(0).build() }

    fun read(guide: Guide, text: GuideText): ModelAnswer {
        val prompt = RulePrompt.user(guide, text)
        val format = JsonOutputFormat.builder()
            .schema(
                JsonOutputFormat.Schema.builder()
                    .putAllAdditionalProperties(RulePrompt.SCHEMA.mapValues { JsonValue.from(it.value) })
                    .build(),
            )
            .build()

        // Counting tokens is free, so the worst cost is known before anything is spent
        val counted = client.messages().countTokens(
            MessageCountTokensParams.builder().model(MODEL).system(RulePrompt.SYSTEM).addUserMessage(prompt).build(),
        ).inputTokens()
        // The answer's schema adds some tokens of its own, so leave room for them
        budget.requireRoomFor(Price.dollars(counted + SCHEMA_ALLOWANCE_TOKENS, MAX_ANSWER_TOKENS))

        val response = client.messages().create(
            MessageCreateParams.builder()
                .model(MODEL)
                .maxTokens(MAX_ANSWER_TOKENS)
                .system(RulePrompt.SYSTEM)
                .addUserMessage(prompt)
                .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.MEDIUM).format(format).build())
                .build(),
        )
        val usage = response.usage()
        val answer = ModelAnswer(
            text = response.content().mapNotNull { it.text().orElse(null)?.text() }.lastOrNull().orEmpty(),
            inputTokens = usage.inputTokens(),
            outputTokens = usage.outputTokens(),
        )
        budget.add(answer.dollars)
        val stop = response.stopReason().orElse(null)
        check(stop == StopReason.END_TURN) { "The model stopped early ($stop), so its answer can't be used" }
        return answer
    }

    companion object {
        const val MODEL = "claude-haiku-5-5"
        const val MAX_ANSWER_TOKENS = 16_000L
        private const val SCHEMA_ALLOWANCE_TOKENS = 2_000L
    }
}
