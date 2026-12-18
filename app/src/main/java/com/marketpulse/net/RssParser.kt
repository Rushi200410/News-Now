package com.marketpulse.net

import android.util.Xml
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class RssItem(
    val title: String,
    val link: String,
    val description: String,
    val publishedMillis: Long
)

object RssParser {

    private val dateFormats = listOf(
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, d MMM yyyy HH:mm:ss zzz",
        "EEE, d MMM yyyy HH:mm:ss Z",
        "dd MMM yyyy HH:mm:ss zzz",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"
    )

    /** Downloads and parses a feed. Throws on network or HTTP errors. */
    fun fetch(url: String): List<RssItem> {
        val isBse = BseParser.isBseUrl(url)
        val builder = Request.Builder().url(url)
        if (isBse) BseParser.applyHeaders(builder)

        Http.client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            return if (isBse) BseParser.parse(body) else parse(body)
        }
    }

    fun parse(xml: String): List<RssItem> {
        val items = mutableListOf<RssItem>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && (parser.name == "item" || parser.name == "entry")) {
                items += readItem(parser, parser.name)
            }
            event = parser.next()
        }
        return items.filter { it.title.isNotBlank() }
    }

    private fun readItem(parser: XmlPullParser, endTag: String): RssItem {
        var title = ""
        var link = ""
        var description = ""
        var date = ""

        while (true) {
            val event = parser.next()
            if (event == XmlPullParser.END_DOCUMENT) break
            if (event == XmlPullParser.END_TAG && parser.name == endTag) break
            if (event != XmlPullParser.START_TAG) continue

            when (parser.name) {
                "title" -> title = readText(parser)
                "link" -> {
                    // Atom uses <link href="..."/>, RSS uses <link>text</link>
                    // Attributes must be read before readText() moves past the start tag.
                    val href = parser.getAttributeValue(null, "href")
                    val rel = parser.getAttributeValue(null, "rel")
                    val text = readText(parser)
                    if (!href.isNullOrBlank()) {
                        if (link.isBlank() || rel == "alternate") link = href
                    } else if (text.isNotBlank()) link = text
                }
                "description", "summary", "content" ->
                    if (description.isBlank()) description = readText(parser) else skip(parser)
                "pubDate", "published", "updated", "dc:date" ->
                    if (date.isBlank()) date = readText(parser) else skip(parser)
                else -> skip(parser)
            }
        }

        return RssItem(
            title = stripHtml(title),
            link = link.trim(),
            description = stripHtml(description).take(600),
            publishedMillis = parseDate(date)
        )
    }

    private fun readText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> sb.append(parser.text)
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return sb.toString().trim()
            }
        }
        return sb.toString().trim()
    }

    private fun skip(parser: XmlPullParser) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return
            }
        }
    }

    fun stripHtml(input: String): String =
        input.replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Falls back to "now" when the date cannot be parsed, as the spec requires. */
    fun parseDate(raw: String): Long {
        val text = raw.trim()
        if (text.isEmpty()) return System.currentTimeMillis()
        for (pattern in dateFormats) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.ENGLISH)
                fmt.timeZone = TimeZone.getTimeZone("UTC")
                fmt.isLenient = true
                val parsed = fmt.parse(text)
                if (parsed != null) return parsed.time
            } catch (e: Exception) {
                // try next pattern
            }
        }
        return System.currentTimeMillis()
    }
}
