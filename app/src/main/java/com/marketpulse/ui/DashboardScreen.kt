package com.marketpulse.ui

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.marketpulse.engine.LogEntry
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(vm: MainViewModel, onStartMonitor: () -> Unit) {
    val context = LocalContext.current
    val config by vm.config.collectAsStateWithLifecycle()
    val running by vm.running.collectAsStateWithLifecycle()
    val alertsToday by vm.alertsToday.collectAsStateWithLifecycle()
    val nextScan by vm.nextScan.collectAsStateWithLifecycle()
    val lastScan by vm.lastScan.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()

    var batteryPercent by remember { mutableStateOf(readBattery(context)) }
    var ignoringBattery by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Refresh the battery level and optimisation status whenever the screen is shown again.
    LifecycleResumeEffect(Unit) {
        batteryPercent = readBattery(context)
        ignoringBattery = isIgnoringBatteryOptimizations(context)
        onPauseOrDispose { }
    }
    // 1-second tick for the countdown.
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Monitor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                !running -> "STOPPED"
                                config.paused -> "PAUSED"
                                else -> "RUNNING"
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Switch(
                        checked = running,
                        onCheckedChange = { on -> if (on) onStartMonitor() else vm.setMonitoring(false) }
                    )
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatRow("Battery", if (batteryPercent >= 0) "$batteryPercent%" else "n/a")
                    StatRow("Alerts sent today", alertsToday.toString())
                    StatRow("Last scan", if (lastScan == 0L) "-" else timeFormat.format(Date(lastScan)))
                    StatRow(
                        "Next scan in",
                        if (!running || config.paused || nextScan <= now) "-"
                        else "${(nextScan - now) / 1000}s"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        Button(onClick = { vm.scanNow() }, enabled = running && !config.paused) { Text("Scan now") }
                        OutlinedButton(onClick = { vm.togglePause() }, enabled = running) {
                            Text(if (config.paused) "Resume" else "Pause")
                        }
                    }
                }
            }
        }

        item {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (ignoringBattery) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (ignoringBattery) "Battery optimisation: unrestricted ✔"
                        else "Battery optimisation is ON",
                        fontWeight = FontWeight.Bold
                    )
                    if (!ignoringBattery) {
                        Text("Android may stop the monitor in Doze mode. Allow unrestricted background use so it runs 24/7.")
                        Button(onClick = { requestIgnoreBatteryOptimizations(context) }) {
                            Text("Disable battery optimisation")
                        }
                    }
                }
            }
        }

        item {
            Text("Recent activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (logs.isEmpty()) {
            item { Text("Nothing yet. Start the monitor to see alerts and skipped items here.") }
        } else {
            items(logs) { entry -> LogRow(entry) }
        }
        item { Text("", modifier = Modifier.padding(bottom = 16.dp)) }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(timeFormat.format(Date(entry.time)), style = MaterialTheme.typography.labelSmall)
        Text(entry.kind, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(entry.message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

private fun readBattery(context: Context): Int {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    return if (level >= 0 && scale > 0) level * 100 / scale else -1
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean =
    (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
        .isIgnoringBatteryOptimizations(context.packageName)

private fun requestIgnoreBatteryOptimizations(context: Context) {
    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        .setData(Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
