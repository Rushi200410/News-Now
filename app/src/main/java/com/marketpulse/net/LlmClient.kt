package com.marketpulse.net

import com.marketpulse.data.AppConfig
import com.marketpulse.data.LlmProvider
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

const val IGNORE_TOKEN = "IGNORE"

private const val SYSTEM_INSTRUCTION =
    "You are a senior Indian equity market analyst. Analyze the following breaking news. " +
        "If it is routine noise, gossip, or unlikely to impact Indian stock prices or indices, " +
        "reply strictly with the single word: IGNORE. Otherwise, reply in strictly 3 bullet points " +
        "using HTML bold tags (<b>): 1) <b>Event:</b> One crisp sentence on what happened. " +
        "2) <b>Stocks/Sector:</b> Specific NSE/BSE stocks or sectors affected. " +
        "3) <b>Impact:</b> Bullish, Bearish, or Volatile, and why in 10 words or less."

/**
 * An LLM failure. [skipArticle] is true when the provider rejected this particular article
 * (bad request, safety block), so retrying it later would fail again and it must not block the
 * articles behind it. Network errors, rate limits and auth errors are not skippable.
 */
class LlmException(message: String, val skipArticle: Boolean = false) : Exception(message)

/** Calls Gemini or Groq. Returns the raw model text, or throws on failure. */
object LlmClient {

    private val JSON = "application/json; charset=utf-8".toMediaType()

    /**
     * Tries the primary provider first; if it fails (rate limit/network) and the other
     * provider has a key configured, falls back to it automatically.
     */
    fun analyze(config: AppConfig, headline: String, description: String): String {
        val prompt = buildString {
            append("Headline: ").append(headline)
            if (description.isNotBlank()) append("\nDetails: ").append(description)
        }

        val primary = config.activeProvider
        val secondary = if (primary == LlmProvider.GEMINI) LlmProvider.GROQ else LlmProvider.GEMINI

        val order = buildList {
            if (keyFor(config, primary).isNotBlank()) add(primary)
            if (keyFor(config, secondary).isNotBlank()) add(secondary)
        }
        if (order.isEmpty()) throw LlmException("No LLM API key configured")

        var lastError: Exception? = null
        for (provider in order) {
            try {
                return when (provider) {
                    LlmProvider.GEMINI -> callGemini(config.geminiApiKey, prompt)
                    LlmProvider.GROQ -> callGroq(config.groqApiKey, prompt)
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: LlmException("LLM call failed")
    }

    private fun keyFor(config: AppConfig, provider: LlmProvider) =
        if (provider == LlmProvider.GEMINI) config.geminiApiKey else config.groqApiKey

    /** 400 and 422 mean this request was rejected as malformed; other codes may be transient. */
    private fun httpError(provider: String, code: Int) =
        LlmException("$provider HTTP $code", skipArticle = code == 400 || code == 422)

    private fun callGemini(apiKey: String, prompt: String): String {
        val body = JSONObject()
            .put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", SYSTEM_INSTRUCTION)))
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.2)
                    // Gemini 2.5 counts hidden "thinking" tokens against the output limit, which
                    // can leave a short answer empty. This task needs no thinking.
                    // .put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                    .put("maxOutputTokens", 1024)
            )

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody(JSON))
            .build()

        Http.client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw httpError("Gemini", response.code)

            val root = JSONObject(text)
            val candidate = root.optJSONArray("candidates")?.optJSONObject(0)
            val parts = candidate?.optJSONObject("content")?.optJSONArray("parts")
            if (parts == null || parts.length() == 0) {
                val reason = root.optJSONObject("promptFeedback")?.optString("blockReason")
                    ?: candidate?.optString("finishReason")
                    ?: "no candidates"
                throw LlmException("Gemini returned no text ($reason)", skipArticle = true)
            }
            val sb = StringBuilder()
            for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
            val answer = sb.toString().trim()
            if (answer.isEmpty()) throw LlmException("Gemini returned empty text", skipArticle = true)
            return answer
        }
    }

    private fun callGroq(apiKey: String, prompt: String): String {
        val body = JSONObject()
            .put("model", "openai/gpt-oss-120b")
            .put("temperature", 0.2)
            .put("max_tokens", 800)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", SYSTEM_INSTRUCTION))
                    .put(JSONObject().put("role", "user").put("content", prompt))
            )

        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody(JSON))
            .build()

        Http.client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw httpError("Groq", response.code)

            val message = JSONObject(text)
                .optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            val answer = message?.optString("content").orEmpty().trim()
            if (answer.isEmpty()) throw LlmException("Groq returned empty text", skipArticle = true)
            return answer
        }
    }
}
