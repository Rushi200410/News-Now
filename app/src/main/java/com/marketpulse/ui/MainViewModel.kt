package com.marketpulse.ui

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.marketpulse.backup.BackupManager
import com.marketpulse.data.AppConfig
import com.marketpulse.data.AppDatabase
import com.marketpulse.data.ConfigStore
import com.marketpulse.data.FeedCategory
import com.marketpulse.data.FeedSource
import com.marketpulse.data.KeywordMode
import com.marketpulse.data.KeywordRule
import com.marketpulse.engine.LogEntry
import com.marketpulse.engine.MonitorState
import com.marketpulse.net.RssParser
import com.marketpulse.net.TelegramClient
import com.marketpulse.service.MarketMonitorForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val configStore = ConfigStore.get(app)
    private val backup = BackupManager(app)

    val config: StateFlow<AppConfig> = configStore.config
    val feeds: StateFlow<List<FeedSource>> = db.feedDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val keywords: StateFlow<List<KeywordRule>> = db.keywordDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val logs: StateFlow<List<LogEntry>> = MonitorState.logs
    val lastScan: StateFlow<Long> = MonitorState.lastScan

    /** Re-evaluates "start of today" after every scan, so the count rolls over at midnight. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val alertsToday: StateFlow<Int> = MonitorState.lastScan
        .flatMapLatest { db.articleDao().observeAlertsSince(MonitorState.startOfTodayMillis()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val nextScan: StateFlow<Long> = MonitorState.nextScan
    val running: StateFlow<Boolean> = MonitorState.running

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun consumeMessage() { _message.value = null }
    fun showMessage(text: String) { _message.value = text }
    private fun say(text: String) { _message.value = text }

    // ---- Service control ------------------------------------------------------------

    fun setMonitoring(enabled: Boolean) {
        val app = getApplication<Application>()
        if (enabled) {
            val c = configStore.current
            if (c.telegramBotToken.isBlank() || c.groupChatId.isBlank()) {
                say("Set the Telegram bot token and group chat ID in Settings first")
                return
            }
            if (c.geminiApiKey.isBlank() && c.groqApiKey.isBlank()) {
                say("Add a Gemini or Groq API key in Settings first")
                return
            }
            val power = app.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!power.isIgnoringBatteryOptimizations(app.packageName)) {
                // Still starts, but Doze delays scans and blocks the network while the screen is off.
                say("Battery optimisation is still on, so alerts may be delayed when the screen is off. Use the Dashboard banner to turn it off.")
            }
            MarketMonitorForegroundService.start(app)
        } else {
            MarketMonitorForegroundService.stop(app)
        }
    }

    fun scanNow() = MonitorState.requestScan()

    fun togglePause() {
        configStore.update { it.copy(paused = !it.paused) }
        if (!configStore.current.paused) MonitorState.requestScan()
    }

    // ---- Settings -------------------------------------------------------------------

    fun saveSettings(updated: AppConfig) {
        configStore.update {
            it.copy(
                telegramBotToken = updated.telegramBotToken,
                groupChatId = updated.groupChatId,
                adminUserId = updated.adminUserId,
                activeProvider = updated.activeProvider,
                geminiApiKey = updated.geminiApiKey,
                groqApiKey = updated.groqApiKey,
                pollingIntervalSec = updated.pollingIntervalSec,
                similarityThreshold = updated.similarityThreshold
            )
        }
        say("Settings saved")
    }

    fun sendTestMessage(token: String, chatId: String) {
        viewModelScope.launch {
            _busy.value = true
            val error = withContext(Dispatchers.IO) {
                TelegramClient.sendMessage(
                    token.trim(), chatId.trim(),
                    "✅ <b>MarketPulse 24/7</b> test message. Alerts will arrive here."
                )
            }
            _busy.value = false
            say(error ?: "Test message sent")
        }
    }

    // ---- Feeds & rules --------------------------------------------------------------

    fun saveFeed(existing: FeedSource?, name: String, url: String) {
        val cleanName = name.trim()
        val cleanUrl = url.trim()
        if (cleanName.isEmpty() || !(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://"))) {
            say("Enter a name and a valid http(s) URL")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (existing == null) {
                val id = db.feedDao().insert(
                    FeedSource(name = cleanName, url = cleanUrl, category = FeedCategory.CUSTOM.name)
                )
                if (id == -1L) say("That feed URL already exists")
            } else {
                try {
                    db.feedDao().update(existing.copy(name = cleanName, url = cleanUrl))
                } catch (e: SQLiteConstraintException) {
                    // The unique index on url rejected a URL that another feed already uses.
                    say("That feed URL already exists")
                }
            }
        }
    }

    fun setFeedEnabled(feed: FeedSource, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { db.feedDao().update(feed.copy(isEnabled = enabled)) }
    }

    fun deleteFeed(feed: FeedSource) {
        viewModelScope.launch(Dispatchers.IO) { db.feedDao().delete(feed) }
    }

    /** Fetches one live headline so the user can verify that a feed URL works. */
    fun testFeed(url: String) {
        viewModelScope.launch {
            _busy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching { RssParser.fetch(url.trim()) }
            }
            _busy.value = false
            result.onSuccess { items ->
                say(items.firstOrNull()?.let { "OK: ${it.title}" } ?: "Feed loaded but contains no items")
            }.onFailure { say("Feed failed: ${it.message}") }
        }
    }

    fun addKeyword(word: String, mode: KeywordMode) {
        val clean = word.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.keywordDao().insert(KeywordRule(keyword = clean, mode = mode.name))
        }
    }

    fun deleteKeyword(rule: KeywordRule) {
        viewModelScope.launch(Dispatchers.IO) { db.keywordDao().delete(rule) }
    }

    // ---- Backup ---------------------------------------------------------------------

    fun suggestedBackupName(): String = backup.suggestedFileName()

    fun exportBackup(target: Uri) {
        viewModelScope.launch {
            _busy.value = true
            val result = withContext(Dispatchers.IO) { runCatching { backup.export(target) } }
            _busy.value = false
            say(result.exceptionOrNull()?.let { "Export failed: ${it.message}" } ?: "Backup saved")
        }
    }

    fun importBackup(source: Uri) {
        viewModelScope.launch {
            _busy.value = true
            val wasActive = configStore.current.serviceActive
            val result = withContext(Dispatchers.IO) { runCatching { backup.import(source) } }
            _busy.value = false
            if (result.isSuccess) {
                // Restart the service so it picks up the restored credentials and feeds.
                val app = getApplication<Application>()
                if (wasActive) {
                    MarketMonitorForegroundService.stop(app)
                    MarketMonitorForegroundService.start(app)
                }
                say("Restore complete")
            } else {
                say("Restore failed: ${result.exceptionOrNull()?.message}")
            }
        }
    }
}
