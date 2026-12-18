package com.marketpulse.engine

import android.content.Context
import com.marketpulse.data.AppDatabase
import com.marketpulse.data.ConfigStore
import com.marketpulse.data.KeywordMode
import com.marketpulse.data.ProcessedArticle
import com.marketpulse.net.IGNORE_TOKEN
import com.marketpulse.net.LlmClient
import com.marketpulse.net.LlmException
import com.marketpulse.net.RssItem
import com.marketpulse.net.RssParser
import com.marketpulse.net.TelegramClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.security.MessageDigest

/** One full polling cycle: fetch -> freshness -> dedup -> keyword rules -> LLM -> Telegram. */
class NewsPipeline(context: Context) {

    private val db = AppDatabase.get(context)
    private val configStore = ConfigStore.get(context)

    private companion object {
        const val FRESHNESS_MS = 2L * 60 * 60 * 1000
        const val DEDUP_WINDOW_MS = 24L * 60 * 60 * 1000
        const val HISTORY_KEEP_MS = 7L * 24 * 60 * 60 * 1000
        /** Caps LLM calls per cycle so a first-run burst cannot exhaust free-tier limits. */
        const val MAX_LLM_PER_CYCLE = 15
        /** Gentle spacing between LLM calls to respect free-tier requests-per-minute. */
        const val LLM_SPACING_MS = 2_000L
        /** Stop a cycle after this many articles in a row are rejected by the AI provider. */
        const val MAX_CONSECUTIVE_SKIPS = 3
    }

    /** Returns the number of alerts sent during this cycle. */
    suspend fun runCycle(): Int {
        val config = configStore.current
        val feeds = db.feedDao().getEnabled()
        if (feeds.isEmpty()) {
            MonitorState.log("SKIP", "No enabled feeds")
            return 0
        }

        val rules = db.keywordDao().getAll()
        val blockWords = rules.filter { it.mode == KeywordMode.BLOCK.name }.map { it.keyword.lowercase() }
        val boostWords = rules.filter { it.mode == KeywordMode.BOOST.name }.map { it.keyword.lowercase() }

        val now = System.currentTimeMillis()
        // Token sets of titles seen in the last 24h; extended as this cycle stores new ones.
        val recentTokens = db.articleDao().titlesSince(now - DEDUP_WINDOW_MS)
            .map { tokenize(it) }
            .toMutableList()

        var alerts = 0
        var llmCalls = 0
        var llmFailed = false
        var consecutiveSkips = 0

        for (feed in feeds) {
            if (llmFailed || llmCalls >= MAX_LLM_PER_CYCLE) break
            val items = try {
                RssParser.fetch(feed.url)
            } catch (e: Exception) {
                MonitorState.log("ERROR", "${feed.name}: ${e.message}")
                continue
            }

            for (item in items) {
                if (llmFailed || llmCalls >= MAX_LLM_PER_CYCLE) break
                if (now - item.publishedMillis > FRESHNESS_MS) continue

                val normalized = normalize(item.title)
                if (normalized.isBlank()) continue
                val hash = sha256(normalized)

                // 1. Exact duplicate
                if (db.articleDao().exists(hash)) continue

                // 2. Fuzzy duplicate (Jaccard over the last 24h)
                val tokens = tokenize(normalized)
                val isDuplicate = recentTokens.any { jaccard(tokens, it) >= config.similarityThreshold }
                if (isDuplicate) {
                    store(hash, normalized, feed.name, item, sent = false, summary = null)
                    recentTokens += tokens
                    MonitorState.log("DUP", item.title)
                    continue
                }

                // 3. Keyword rules
                val haystack = (item.title + " " + item.description).lowercase()
                val blocked = blockWords.firstOrNull { haystack.contains(it) }
                if (blocked != null) {
                    store(hash, normalized, feed.name, item, sent = false, summary = null)
                    recentTokens += tokens
                    MonitorState.log("BLOCK", "[$blocked] ${item.title}")
                    continue
                }
                val boosted = boostWords.filter { haystack.contains(it) }

                // 4. LLM analysis
                val response = try {
                    llmCalls++
                    val result = LlmClient.analyze(
                        config = config,
                        headline = item.title,
                        description = buildDescription(item, boosted)
                    )
                    delay(LLM_SPACING_MS)
                    result
                } catch (e: CancellationException) {
                    throw e // the service is stopping; do not treat it as an LLM failure
                } catch (e: Exception) {
                    MonitorState.log("ERROR", "LLM failed: ${e.message}")
                    if ((e as? LlmException)?.skipArticle == true) {
                        // The provider rejected this article itself (bad request, safety block).
                        // Mark it handled so it cannot block the articles behind it. Give up on the
                        // cycle only if this keeps happening, which points to a setup problem.
                        store(hash, normalized, feed.name, item, sent = false, summary = null)
                        recentTokens += tokens
                        if (++consecutiveSkips >= MAX_CONSECUTIVE_SKIPS) llmFailed = true
                        continue
                    }
                    // Network, rate limit or auth: not stored, so it is retried next cycle while fresh.
                    llmFailed = true
                    break
                }
                consecutiveSkips = 0

                recentTokens += tokens

                if (isIgnore(response)) {
                    store(hash, normalized, feed.name, item, sent = false, summary = null)
                    MonitorState.log("IGNORE", item.title)
                    continue
                }

                // 5. Telegram broadcast
                val message = formatAlert(response, feed.name, item.link)
                var error = TelegramClient.sendMessage(config.telegramBotToken, config.groupChatId, message)
                if (error != null && error.contains("can't parse entities", ignoreCase = true)) {
                    // Malformed markup from the model: resend as plain text rather than lose the alert.
                    error = TelegramClient.sendMessage(
                        config.telegramBotToken,
                        config.groupChatId,
                        formatPlain(response, feed.name, item.link),
                        parseHtml = false
                    )
                }
                if (error == null) {
                    store(hash, normalized, feed.name, item, sent = true, summary = response)
                    MonitorState.log("ALERT", item.title)
                    alerts++
                } else {
                    // Not stored, so it is retried next cycle.
                    MonitorState.log("ERROR", "Telegram: $error")
                    llmFailed = true // stop this cycle; the problem is not per-article
                    break
                }
            }
        }

        db.articleDao().deleteOlderThan(now - HISTORY_KEEP_MS)
        return alerts
    }

    private suspend fun store(
        hash: String,
        normalized: String,
        source: String,
        item: RssItem,
        sent: Boolean,
        summary: String?
    ) {
        db.articleDao().insert(
            ProcessedArticle(
                hashId = hash,
                normalizedTitle = normalized,
                sourceName = source,
                url = item.link,
                timestamp = System.currentTimeMillis(),
                wasAlertSent = sent,
                aiSummary = summary
            )
        )
    }

    private fun buildDescription(item: RssItem, boosted: List<String>): String =
        if (boosted.isEmpty()) item.description
        else item.description + "\n(Priority keywords matched: ${boosted.joinToString(", ")})"

    private fun isIgnore(response: String): Boolean {
        val cleaned = response.trim().trim('.', '*', '"', '\'').uppercase()
        return cleaned == IGNORE_TOKEN || (cleaned.startsWith(IGNORE_TOKEN) && cleaned.length < 20)
    }

    private fun formatAlert(llmText: String, source: String, url: String): String {
        val body = sanitizeLlmHtml(llmText)
        // An empty href is rejected by Telegram, so the link is left out when there is none.
        val link = if (url.isBlank()) "" else " | <a href=\"${escapeAttr(url)}\">Read Full</a>"
        return "🚨 <b>MARKET PULSE ALERT</b>\n$body\n\n" +
            "📰 <i>Source: ${escapeHtml(source)}</i>$link"
    }

    /** Fallback when Telegram cannot parse the HTML: same content with all markup removed. */
    private fun formatPlain(llmText: String, source: String, url: String): String {
        val body = llmText.replace(Regex("<[^>]*>"), "").trim()
        return "🚨 MARKET PULSE ALERT\n$body\n\n📰 Source: $source" + if (url.isBlank()) "" else "\n$url"
    }

    /** Telegram only accepts a small HTML subset: escape everything, then restore <b> tags. */
    private fun sanitizeLlmHtml(text: String): String =
        escapeHtml(text.trim())
            .replace("&lt;b&gt;", "<b>")
            .replace("&lt;/b&gt;", "</b>")

    private fun escapeHtml(s: String) =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun escapeAttr(s: String) = escapeHtml(s).replace("\"", "&quot;")
}

internal fun normalize(title: String): String =
    title.lowercase()
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

internal fun tokenize(text: String): Set<String> =
    normalize(text).split(" ").filter { it.length > 1 }.toSet()

internal fun jaccard(a: Set<String>, b: Set<String>): Double {
    if (a.isEmpty() || b.isEmpty()) return 0.0
    val intersection = a.count { it in b }
    val union = a.size + b.size - intersection
    return intersection.toDouble() / union
}

internal fun sha256(text: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
