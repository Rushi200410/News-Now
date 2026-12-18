package com.marketpulse.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.marketpulse.data.ConfigStore

/** Restarts the monitor after a reboot if it was ACTIVE when the phone shut down. */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (ConfigStore.get(context).current.serviceActive) {
            MarketMonitorForegroundService.start(context)
        }
    }
}
