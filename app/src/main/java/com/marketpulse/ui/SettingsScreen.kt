package com.marketpulse.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.marketpulse.data.LlmProvider
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val saved by vm.config.collectAsStateWithLifecycle()

    // Local edit buffers, initialised from the saved config.
    var token by remember { mutableStateOf(saved.telegramBotToken) }
    var chatId by remember { mutableStateOf(saved.groupChatId) }
    var adminId by remember { mutableStateOf(saved.adminUserId) }
    var provider by remember { mutableStateOf(saved.activeProvider) }
    var geminiKey by remember { mutableStateOf(saved.geminiApiKey) }
    var groqKey by remember { mutableStateOf(saved.groqApiKey) }
    var interval by remember { mutableFloatStateOf(saved.pollingIntervalSec.toFloat()) }
    var threshold by remember { mutableFloatStateOf(saved.similarityThreshold.toFloat()) }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Telegram", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        SecretField("Bot token", token) { token = it }
        PlainField("Group chat ID (e.g. -100123...)", chatId) { chatId = it }
        PlainField("Admin Telegram user ID", adminId, KeyboardType.Number) { adminId = it }

        Text("AI provider", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LlmProvider.values().forEach { p ->
                FilterChip(selected = provider == p, onClick = { provider = p }, label = { Text(p.name) })
            }
        }
        SecretField("Gemini API key", geminiKey) { geminiKey = it }
        SecretField("Groq API key", groqKey) { groqKey = it }
        Text(
            "If the primary provider fails and the other has a key, the app falls back to it automatically.",
            style = MaterialTheme.typography.bodySmall
        )

        Text("Scanning", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Polling interval: ${interval.roundToInt()} s")
        Slider(value = interval, onValueChange = { interval = it }, valueRange = 30f..300f, steps = 26)
        Text("Duplicate similarity threshold: ${"%.2f".format(threshold)}")
        Slider(value = threshold, onValueChange = { threshold = it }, valueRange = 0.3f..0.95f)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = {
                vm.saveSettings(
                    saved.copy(
                        telegramBotToken = token,
                        groupChatId = chatId,
                        adminUserId = adminId,
                        activeProvider = provider,
                        geminiApiKey = geminiKey,
                        groqApiKey = groqKey,
                        pollingIntervalSec = interval.roundToInt(),
                        similarityThreshold = (threshold * 100).roundToInt() / 100.0
                    )
                )
            }) { Text("Save settings") }
            OutlinedButton(onClick = { vm.sendTestMessage(token, chatId) }) { Text("Send test Telegram message") }
        }
    }
}

@Composable
private fun PlainField(
    label: String,
    value: String,
    keyboard: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth()
    )
}

/** Text field with a show/hide toggle, for tokens and API keys. */
@Composable
private fun SecretField(label: String, value: String, onChange: (String) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) "Hide" else "Show"
                )
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}
