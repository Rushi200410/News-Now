package com.marketpulse.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.marketpulse.engine.MonitorState

/**
 * Coroutine timers do not run while the CPU is in deep sleep (screen off, unplugged or idle).
 * An AlarmManager RTC_WAKEUP alarm does wake it, so it is the primary trigger for each scan.
 * setAndAllowWhileIdle needs no special permission. Without a battery-optimisation exemption,
 * Doze limits such alarms to roughly one per 9 minutes and blocks the network, so the polling
 * interval is only honoured once the user exempts the app (see the Dashboard banner).
 */
object ScanAlarm {
    private const val REQUEST_CODE = 77
    private const val ACTION = "com.marketpulse.action.SCAN_ALARM"

    fun schedule(context: Context, triggerAtMillis: Long) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent(context))
    }

    fun cancel(context: Context) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, ScanAlarmReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}

class ScanAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // The system only holds the CPU awake until onReceive returns. This short, self-expiring
        // lock covers the gap until the scan coroutine runs and takes its own lock.
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MarketPulse::AlarmHandoff")
            .acquire(HANDOFF_MS)
        MonitorState.requestScan()
    }

    private companion object {
        const val HANDOFF_MS = 30_000L
    }
}
