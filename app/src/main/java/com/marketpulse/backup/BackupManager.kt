package com.marketpulse.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.marketpulse.data.AppConfig
import com.marketpulse.data.AppDatabase
import com.marketpulse.data.ConfigStore
import com.marketpulse.data.FeedSource
import com.marketpulse.data.KeywordRule
import com.marketpulse.data.LlmProvider
import com.marketpulse.data.ProcessedArticle
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Portable backup: one ZIP holding config.json (settings, feeds, rules) and history.json (dedup table). */
class BackupManager(private val context: Context) {

    private val db = AppDatabase.get(context)
    private val configStore = ConfigStore.get(context)

    fun suggestedFileName(): String =
        "MarketPulse_Backup_" + SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date()) + ".zip"

    suspend fun export(target: Uri) {
        val config = configStore.current
        val configJson = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "marketpulse-config")
            put("exportedAt", System.currentTimeMillis())
            put("settings", JSONObject().apply {
                put("telegramBotToken", config.telegramBotToken)
                put("groupChatId", config.groupChatId)
                put("adminUserId", config.adminUserId)
                put("activeProvider", config.activeProvider.name)
                put("geminiApiKey", config.geminiApiKey)
                put("groqApiKey", config.groqApiKey)
                put("pollingIntervalSec", config.pollingIntervalSec)
                put("similarityThreshold", config.similarityThreshold)
            })
            put("feeds", JSONArray().apply {
                db.feedDao().getAll().forEach {
                    put(JSONObject()
                        .put("name", it.name)
                        .put("url", it.url)
                        .put("category", it.category)
                        .put("isEnabled", it.isEnabled))
                }
            })
            put("keywords", JSONArray().apply {
                db.keywordDao().getAll().forEach {
                    put(JSONObject().put("keyword", it.keyword).put("mode", it.mode))
                }
            })
        }

        val historyJson = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "marketpulse-history")
            put("articles", JSONArray().apply {
                db.articleDao().getAll().forEach {
                    put(JSONObject()
                        .put("hashId", it.hashId)
                        .put("normalizedTitle", it.normalizedTitle)
                        .put("sourceName", it.sourceName)
                        .put("url", it.url)
                        .put("timestamp", it.timestamp)
                        .put("wasAlertSent", it.wasAlertSent)
                        .put("aiSummary", it.aiSummary ?: JSONObject.NULL))
                }
            })
        }

        val out = context.contentResolver.openOutputStream(target, "wt")
            ?: error("Cannot open the selected file for writing")
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("config.json"))
            zip.write(configJson.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("history.json"))
            zip.write(historyJson.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        configStore.update { it.copy(lastBackupMillis = System.currentTimeMillis()) }
    }

    /** Validates the archive fully before touching any existing data. */
    suspend fun import(source: Uri) {
        val entries = readZip(source)
        val configRoot = parse(entries["config.json"], "config.json")
        val historyRoot = parse(entries["history.json"], "history.json")

        require(configRoot.optString("type") == "marketpulse-config") { "config.json is not a MarketPulse config" }
        require(historyRoot.optString("type") == "marketpulse-history") { "history.json is not a MarketPulse history" }
        require(configRoot.optInt("schemaVersion", -1) in 1..SCHEMA_VERSION) { "Unsupported backup version" }

        val settings = configRoot.getJSONObject("settings")
        val feeds = configRoot.getJSONArray("feeds").let { arr ->
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                FeedSource(
                    name = o.getString("name"),
                    url = o.getString("url"),
                    category = o.optString("category", "CUSTOM"),
                    isEnabled = o.optBoolean("isEnabled", true)
                )
            }
        }
        val keywords = configRoot.getJSONArray("keywords").let { arr ->
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                KeywordRule(keyword = o.getString("keyword"), mode = o.getString("mode"))
            }
        }
        val articles = historyRoot.getJSONArray("articles").let { arr ->
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                ProcessedArticle(
                    hashId = o.getString("hashId"),
                    normalizedTitle = o.getString("normalizedTitle"),
                    sourceName = o.optString("sourceName"),
                    url = o.optString("url"),
                    timestamp = o.getLong("timestamp"),
                    wasAlertSent = o.optBoolean("wasAlertSent", false),
                    aiSummary = if (o.isNull("aiSummary")) null else o.getString("aiSummary")
                )
            }
        }
        val provider = runCatching { LlmProvider.valueOf(settings.getString("activeProvider")) }
            .getOrDefault(LlmProvider.GEMINI)

        // Everything parsed and validated: now replace the stored data.
        // One transaction: a failure part-way leaves the existing data untouched.
        db.withTransaction {
            db.feedDao().clear()
            db.feedDao().insertAll(feeds)
            db.keywordDao().clear()
            db.keywordDao().insertAll(keywords)
            db.articleDao().clear()
            db.articleDao().insertAll(articles)
        }

        configStore.update {
            it.copy(
                telegramBotToken = settings.optString("telegramBotToken"),
                groupChatId = settings.optString("groupChatId"),
                adminUserId = settings.optString("adminUserId"),
                activeProvider = provider,
                geminiApiKey = settings.optString("geminiApiKey"),
                groqApiKey = settings.optString("groqApiKey"),
                pollingIntervalSec = settings.optInt("pollingIntervalSec", 60),
                similarityThreshold = settings.optDouble("similarityThreshold", 0.65),
                lastUpdateId = 0L
            )
        }
    }

    private fun readZip(source: Uri): Map<String, ByteArray> {
        val input = context.contentResolver.openInputStream(source) ?: error("Cannot open the selected file")
        val result = mutableMapOf<String, ByteArray>()
        ZipInputStream(input.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val n = zip.read(chunk)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_ENTRY_BYTES) { "Backup entry is too large" }
                        buffer.write(chunk, 0, n)
                    }
                    result[entry.name.substringAfterLast('/')] = buffer.toByteArray()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return result
    }

    private fun parse(bytes: ByteArray?, name: String): JSONObject {
        requireNotNull(bytes) { "Backup is missing $name" }
        return try {
            JSONObject(String(bytes, Charsets.UTF_8))
        } catch (e: Exception) {
            throw IllegalArgumentException("$name is not valid JSON")
        }
    }

    private companion object {
        const val SCHEMA_VERSION = 1
        const val MAX_ENTRY_BYTES = 50L * 1024 * 1024
    }
}
