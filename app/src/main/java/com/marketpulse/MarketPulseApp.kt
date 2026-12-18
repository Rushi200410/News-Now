package com.marketpulse

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.marketpulse.data.AppDatabase
import com.marketpulse.data.ConfigStore
import com.marketpulse.data.DefaultFeeds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MarketPulseApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        seedDefaultFeedsIfEmpty()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun seedDefaultFeedsIfEmpty() {
        appScope.launch {
            val dao = AppDatabase.get(this@MarketPulseApp).feedDao()
            if (dao.count() == 0) dao.insertAll(DefaultFeeds.all)
            ConfigStore.get(this@MarketPulseApp) // warm up encrypted prefs off the main thread
        }
    }

    companion object {
        const val CHANNEL_ID = "market_monitor_status"
    }
}
