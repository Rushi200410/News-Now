package com.marketpulse

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.marketpulse.ui.BackupScreen
import com.marketpulse.ui.DashboardScreen
import com.marketpulse.ui.FeedsScreen
import com.marketpulse.ui.MainViewModel
import com.marketpulse.ui.MarketPulseTheme
import com.marketpulse.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Android 15 (target SDK 35) enforces edge-to-edge; this makes older versions match.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MarketPulseTheme {
                MainScaffold(viewModel)
            }
        }
    }
}

private data class Tab(val title: String, val icon: ImageVector)

@Composable
private fun MainScaffold(vm: MainViewModel) {
    val context = LocalContext.current
    val tabs = remember {
        listOf(
            Tab("Dashboard", Icons.Default.Dashboard),
            Tab("Feeds", Icons.Default.RssFeed),
            Tab("Settings", Icons.Default.Settings),
            Tab("Backup", Icons.Default.Backup)
        )
    }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val message by vm.message.collectAsStateWithLifecycle()
    var startAfterPermission by remember { mutableStateOf(false) }

    // Android 13+ (API 33): POST_NOTIFICATIONS is a runtime permission. It is requested right
    // before the monitor starts. The service still runs if the user declines, but its status
    // notification is then hidden, so a snackbar explains how to restore it.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (startAfterPermission) {
            startAfterPermission = false
            vm.setMonitoring(true)
        }
        if (!granted) {
            vm.showMessage("Notifications are off, so the status notification is hidden. The monitor still runs.")
        }
    }

    val startMonitor: () -> Unit = {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            startAfterPermission = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.setMonitoring(true)
        }
    }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (selected) {
                0 -> DashboardScreen(vm, onStartMonitor = startMonitor)
                1 -> FeedsScreen(vm)
                2 -> SettingsScreen(vm)
                else -> BackupScreen(vm)
            }
        }
    }
}
