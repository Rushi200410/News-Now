package com.marketpulse.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.marketpulse.MainActivity
import com.marketpulse.MarketPulseApp
import com.marketpulse.R
import com.marketpulse.data.AppDatabase
import com.marketpulse.data.ConfigStore
import com.marketpulse.engine.CommandHandler
import com.marketpulse.engine.MonitorState
import com.marketpulse.engine.NewsPipeline
import com.marketpulse.net.TelegramClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MarketMonitorForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var scanJob: Job? = null
    private var commandJob: Job? = null
    private var notificationJob: Job? = null

    private lateinit var configStore: ConfigStore
    private lateinit var pipeline: NewsPipeline
    private lateinit var commandHandler: CommandHandler
    private lateinit var powerManager: PowerManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        configStore = ConfigStore.get(this)
        pipeline = NewsPipeline(this)
        commandHandler = CommandHandler(this)
        powerManager = getSystemService(POWER_SERVICE) as PowerManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Must call startForeground promptly after startForegroundService().
        val startingNotification = buildNotification(getString(R.string.notification_starting))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+: the type passed here must match the manifest and a declared permission.
            startForeground(NOTIFICATION_ID, startingNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            // Before Android 14 the manifest type is used; specialUse does not exist there.
            startForeground(NOTIFICATION_ID, startingNotification)
        }

        when (intent?.action) {
            ACTION_STOP -> {
                configStore.update { it.copy(serviceActive = false) }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                configStore.update { it.copy(paused = !it.paused) }
                if (!configStore.current.paused) MonitorState.requestScan()
            }
            ACTION_SCAN_NOW -> MonitorState.requestScan()
        }

        // System restart after being killed (null intent): only continue if the user left it ON.
        if (intent == null && !configStore.current.serviceActive) {
            stopSelf()
            return START_NOT_STICKY
        }

        startLoops()
        return START_STICKY
    }

    private fun startLoops() {
        if (scanJob?.isActive == true) return
        MonitorState.setRunning(true)
        MonitorState.log("SERVICE", "Monitor started")

        scanJob = scope.launch { scanLoop() }
        commandJob = scope.launch { commandLoop() }
        notificationJob = scope.launch {
            configStore.config.collect { refreshNotification() }
        }
    }

    // ---- Scan loop -------------------------------------------------------------------

    private suspend fun scanLoop() {
        while (scope.isActive) {
            if (!configStore.current.paused) scanOnce()
            refreshNotification()

            val paused = configStore.current.paused
            val intervalMs = configStore.current.pollingIntervalSec.coerceIn(30, 300) * 1000L
            val nextAt = System.currentTimeMillis() + intervalMs
            MonitorState.setNextScan(nextAt)

            val waitMs: Long
            if (paused) {
                // No scans while paused, so no alarm. /resume and the notification action wake this loop.
                ScanAlarm.cancel(this)
                waitMs = PAUSED_RECHECK_MS
            } else {
                // The alarm is the primary trigger because it wakes a sleeping CPU. The coroutine
                // timeout is only a fallback if the alarm is lost, so it is set slightly later.
                ScanAlarm.schedule(this, nextAt)
                waitMs = intervalMs + ALARM_FALLBACK_MS
            }
            // Wakes early on the alarm, /scan, /resume or the "Scan Now" action.
            withTimeoutOrNull(waitMs) { MonitorState.scanRequests.receive() }
        }
    }

    private suspend fun scanOnce() {
        val wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MarketPulse::Scan")
        try {
            // Timeout is a safety net only; the lock is released in finally.
            wakeLock.acquire(10 * 60 * 1000L)
            val alerts = pipeline.runCycle()
            MonitorState.setLastScan(System.currentTimeMillis())
            if (alerts > 0) MonitorState.log("SCAN", "$alerts alert(s) sent")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MonitorState.log("ERROR", "Scan failed: ${e.message}")
        } finally {
            if (wakeLock.isHeld) wakeLock.release()
        }
    }

    // ---- Telegram admin command loop ----------------------------------------------------

    private suspend fun commandLoop() {
        var lastError: String? = null
        while (scope.isActive) {
            val config = configStore.current
            if (config.telegramBotToken.isBlank() || config.adminUserId.isBlank()) {
                delay(COMMAND_RETRY_MS)
                continue
            }

            val startedAt = System.currentTimeMillis()
            try {
                // Long poll: the request waits on the server for up to LONG_POLL_SECONDS and returns
                // at once when a message arrives, so commands are answered in about a second and no
                // timer or wake lock is held while waiting. This relies on the app being exempt from
                // battery optimisation: otherwise Doze blocks the network while the screen is off.
                val (commands, maxId) = TelegramClient.getUpdates(
                    config.telegramBotToken, config.lastUpdateId, LONG_POLL_SECONDS
                )
                lastError = null
                if (maxId != config.lastUpdateId) {
                    configStore.update { it.copy(lastUpdateId = maxId) }
                }

                // Ignore commands older than 5 minutes so a backlog (e.g. after the phone was off)
                // is never replayed, while a fresh first command still works.
                val nowSeconds = System.currentTimeMillis() / 1000
                val fresh = commands.filter { nowSeconds - it.dateSeconds <= STALE_COMMAND_SECONDS }
                if (fresh.isNotEmpty()) {
                    val wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MarketPulse::Commands")
                    try {
                        wakeLock.acquire(60 * 1000L)
                        fresh.forEach { commandHandler.handle(it) }
                    } finally {
                        if (wakeLock.isHeld) wakeLock.release()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.message ?: e.javaClass.simpleName
                if (message != lastError) MonitorState.log("ERROR", "Telegram commands: $message")
                lastError = message
                delay(COMMAND_RETRY_MS)
                continue
            }

            // Guard against a hot loop if the server ever answers immediately.
            if (System.currentTimeMillis() - startedAt < 1_000) delay(1_000)
        }
    }

    // ---- Notification --------------------------------------------------------------------

    private suspend fun refreshNotification() {
        val config = configStore.current
        val alertsToday = AppDatabase.get(this).articleDao().alertsSince(MonitorState.startOfTodayMillis())
        val last = MonitorState.lastScan.value
        val lastText = if (last == 0L) "--:--"
        else SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(last))
        val state = if (config.paused) "Paused" else "Active"
        val text = "$state • Last scan: $lastText • $alertsToday alerts sent today"

        // Do not re-post the notification once the service is stopping, or it would outlive it.
        if (!scope.isActive) return
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(text, config.paused))
    }

    private fun buildNotification(text: String, paused: Boolean = false): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, MarketPulseApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(
                0,
                getString(if (paused) R.string.notification_action_resume else R.string.notification_action_pause),
                servicePendingIntent(ACTION_TOGGLE_PAUSE, 1)
            )
            .addAction(0, getString(R.string.notification_action_scan_now), servicePendingIntent(ACTION_SCAN_NOW, 2))
            .build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this, requestCode,
            Intent(this, MarketMonitorForegroundService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    override fun onDestroy() {
        MonitorState.setRunning(false)
        MonitorState.log("SERVICE", "Monitor stopped")
        ScanAlarm.cancel(this)
        scope.cancel()
        (getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager).cancel(NOTIFICATION_ID)
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val COMMAND_RETRY_MS = 15_000L
        private const val LONG_POLL_SECONDS = 25
        private const val ALARM_FALLBACK_MS = 30_000L
        private const val PAUSED_RECHECK_MS = 5 * 60 * 1000L
        private const val STALE_COMMAND_SECONDS = 300L

        const val ACTION_STOP = "com.marketpulse.action.STOP"
        const val ACTION_TOGGLE_PAUSE = "com.marketpulse.action.TOGGLE_PAUSE"
        const val ACTION_SCAN_NOW = "com.marketpulse.action.SCAN_NOW"

        /** Marks the monitor as ACTIVE (so it survives reboots) and starts the service. */
        fun start(context: Context) {
            ConfigStore.get(context).update { it.copy(serviceActive = true) }
            ContextCompat.startForegroundService(
                context, Intent(context, MarketMonitorForegroundService::class.java)
            )
        }

        fun stop(context: Context) {
            ConfigStore.get(context).update { it.copy(serviceActive = false) }
            context.stopService(Intent(context, MarketMonitorForegroundService::class.java))
        }
    }
}
