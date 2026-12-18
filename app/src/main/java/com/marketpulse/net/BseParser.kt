package com.marketpulse.net

import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * BSE India corporate announcements (JSON, not RSS).
 *
 * Expected shape: { "Table": [ { "NEWSSUB", "HEADLINE", "NEWS_DT", "ATTACHMENTNAME", ... } ] }
 * BSE rejects requests without a Referer, so [applyHeaders] must be used for these URLs.
 */
object BseParser {

    private const val HOST = "api.bseindia.com"
    private const val ATTACHMENT_BASE = "https://www.bseindia.com/xml-data/corpfiling/AttachLive/"
    private const val FALLBACK_LINK = "https://www.bseindia.com/corporates/ann.html"

    /** BSE timestamps carry no zone and are in Indian Standard Time. */
    private val IST: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private val datePatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss",
        "dd MMM yyyy HH:mm:ss"
    )

    fun isBseUrl(url: String): Boolean =
        runCatching { URI(url).host }.getOrNull()?.equals(HOST, ignoreCase = true) == true

    fun applyHeaders(builder: Request.Builder): Request.Builder =
        builder
            .header("Referer", "https://www.bseindia.com/")
            .header("Origin", "https://www.bseindia.com")
            .header("Accept", "application/json, text/plain, */*")

    fun parse(json: String): List<RssItem> {
        val table = JSONObject(json).optJSONArray("Table") ?: return emptyList()
        val items = ArrayList<RssItem>(table.length())

        for (i in 0 until table.length()) {
            val row = table.optJSONObject(i) ?: continue
            val subject = text(row, "NEWSSUB")
            val headline = text(row, "HEADLINE")
            val title = subject.ifBlank { headline }
            if (title.isBlank()) continue

            val attachment = text(row, "ATTACHMENTNAME")
            items += RssItem(
                title = clean(title),
                link = if (attachment.isNotEmpty()) ATTACHMENT_BASE + attachment else FALLBACK_LINK,
                description = if (headline.isNotBlank() && headline != title) clean(headline).take(600) else "",
                publishedMillis = parseDate(text(row, "NEWS_DT"))
            )
        }
        return items
    }

    /** org.json turns JSON null into the string "null", so missing and null are handled explicitly. */
    private fun text(row: JSONObject, key: String): String =
        if (row.isNull(key)) "" else row.optString(key).trim()

    private fun clean(s: String): String =
        s.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()

    /** Falls back to "now" when the date cannot be parsed, like the RSS path. */
    internal fun parseDate(raw: String): Long {
        val value = raw.trim()
        if (value.isEmpty()) return System.currentTimeMillis()
        for (pattern in datePatterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.ENGLISH)
                format.timeZone = IST
                format.isLenient = true
                val parsed = format.parse(value)
                if (parsed != null) return parsed.time
            } catch (e: Exception) {
                // try the next pattern
            }
        }
        return System.currentTimeMillis()
    }
}
