package com.marketpulse.engine

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.marketpulse.data.AppDatabase
import com.marketpulse.data.ConfigStore
import com.marketpulse.data.FeedCategory
import com.marketpulse.data.FeedSource
import com.marketpulse.data.KeywordMode
import com.marketpulse.data.KeywordRule
import com.marketpulse.net.TelegramClient
import com.marketpulse.net.TelegramCommand

/** Admin-only remote control. Anyone other than the configured admin is silently ignored. */
class CommandHandler(private val context: Context) {

    private val db = AppDatabase.get(context)
    private val configStore = ConfigStore.get(context)

    suspend fun handle(command: TelegramCommand) {
        val config = configStore.current
        // Strict security check: silently ignore everyone except the admin.
        if (config.adminUserId.isBlank() || command.fromUserId.toString() != config.adminUserId) return
        if (!command.text.startsWith("/")) return

        val parts = command.text.split(" ", limit = 2)
        val name = parts[0].substringBefore("@").lowercase()
        val args = parts.getOrNull(1)?.trim().orEmpty()

        val reply: String = when (name) {
            "/status" -> status()
            "/pause" -> {
                configStore.update { it.copy(paused = true) }
                MonitorState.log("CMD", "Paused by admin")
                "⏸ Scanning paused. Send /resume to continue."
            }
            "/resume" -> {
                configStore.update { it.copy(paused = false) }
                MonitorState.requestScan()
                MonitorState.log("CMD", "Resumed by admin")
                "▶️ Scanning resumed."
            }
            "/scan" -> {
                if (configStore.current.paused) "Scanning is paused. Send /resume first."
                else {
                    MonitorState.requestScan()
                    "🔄 Scan started."
                }
            }
            "/addfeed" -> addFeed(args)
            "/keywords" -> keywords()
            "/addkeyword" -> addKeyword(args, KeywordMode.BOOST)
            "/blockkeyword" -> addKeyword(args, KeywordMode.BLOCK)
            "/help", "/start" -> help()
            else -> return
        }

        TelegramClient.sendMessage(config.telegramBotToken, command.chatId.toString(), escape(reply))
    }

    private suspend fun status(): String {
        val config = configStore.current
        val state = if (config.paused) "PAUSED" else "RUNNING"
        val feeds = db.feedDao().enabledCount()
        val alerts = db.articleDao().alertsSince(MonitorState.startOfTodayMillis())
        return "Status: $state\nActive feeds: $feeds\nBattery: ${batteryPercent()}%\nAlerts today: $alerts"
    }

    private suspend fun addFeed(args: String): String {
        val pieces = args.split("|", limit = 2).map { it.trim() }
        if (pieces.size != 2 || pieces[0].isBlank() || pieces[1].isBlank()) {
            return "Usage: /addfeed <name> | <rss_url>"
        }
        val url = pieces[1]
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return "The feed URL must start with http:// or https://"
        }
        val id = db.feedDao().insert(
            FeedSource(name = pieces[0], url = url, category = FeedCategory.CUSTOM.name)
        )
        return if (id == -1L) "That feed URL is already added." else "✅ Added feed: ${pieces[0]}"
    }

    private suspend fun keywords(): String {
        val rules = db.keywordDao().getAll()
        if (rules.isEmpty()) return "No keyword rules yet. Use /addkeyword <word> or /blockkeyword <word>."
        val boost = rules.filter { it.mode == KeywordMode.BOOST.name }.joinToString(", ") { it.keyword }
        val block = rules.filter { it.mode == KeywordMode.BLOCK.name }.joinToString(", ") { it.keyword }
        return "Boost: ${boost.ifBlank { "-" }}\nBlock: ${block.ifBlank { "-" }}"
    }

    private suspend fun addKeyword(args: String, mode: KeywordMode): String {
        if (args.isBlank()) return "Usage: /${if (mode == KeywordMode.BOOST) "addkeyword" else "blockkeyword"} <word>"
        val id = db.keywordDao().insert(KeywordRule(keyword = args, mode = mode.name))
        return if (id == -1L) "Already in the list." else "✅ Added ${mode.name.lowercase()} keyword: $args"
    }

    private fun help() =
        "Commands:\n/status\n/pause\n/resume\n/scan\n/addfeed <name> | <rss_url>\n" +
            "/keywords\n/addkeyword <word>\n/blockkeyword <word>"

    private fun batteryPercent(): Int {
        val intent: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100 / scale) else -1
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
