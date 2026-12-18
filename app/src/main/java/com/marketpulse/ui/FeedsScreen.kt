package com.marketpulse.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.marketpulse.data.FeedSource
import com.marketpulse.data.KeywordMode

@Composable
fun FeedsScreen(vm: MainViewModel) {
    val feeds by vm.feeds.collectAsStateWithLifecycle()
    val keywords by vm.keywords.collectAsStateWithLifecycle()

    // null = dialog closed; Pair(feedOrNull, _) = open for add (null) or edit
    var dialogOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FeedSource?>(null) }
    var keywordText by remember { mutableStateOf("") }
    var keywordMode by remember { mutableStateOf(KeywordMode.BOOST) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("RSS feeds", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Button(onClick = { editing = null; dialogOpen = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(" Add feed")
                }
            }
        }

        items(feeds, key = { it.id }) { feed ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(feed.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            feed.url,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(feed.category, style = MaterialTheme.typography.labelSmall)
                        TextButton(onClick = { vm.testFeed(feed.url) }) { Text("Test feed") }
                    }
                    IconButton(onClick = { editing = feed; dialogOpen = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = { vm.deleteFeed(feed) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                    }
                    Switch(checked = feed.isEnabled, onCheckedChange = { vm.setFeedEnabled(feed, it) })
                }
            }
        }

        item {
            Text(
                "Keyword rules",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                "BOOST words flag articles as priority for the AI. BLOCK words skip an article entirely.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = keywordText,
                    onValueChange = { keywordText = it },
                    label = { Text("Keyword or ticker") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    KeywordMode.values().forEach { mode ->
                        FilterChip(
                            selected = keywordMode == mode,
                            onClick = { keywordMode = mode },
                            label = { Text(mode.name) }
                        )
                    }
                    Button(onClick = {
                        vm.addKeyword(keywordText, keywordMode)
                        keywordText = ""
                    }) { Text("Add") }
                }
            }
        }

        items(keywords, key = { "k${it.id}" }) { rule ->
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${rule.mode}  •  ${rule.keyword}")
                IconButton(onClick = { vm.deleteKeyword(rule) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete keyword")
                }
            }
        }
        item { Text("", modifier = Modifier.padding(bottom = 16.dp)) }
    }

    if (dialogOpen) {
        FeedDialog(
            existing = editing,
            onDismiss = { dialogOpen = false },
            onSave = { name, url ->
                vm.saveFeed(editing, name, url)
                dialogOpen = false
            },
            onTest = { url -> vm.testFeed(url) }
        )
    }
}

@Composable
private fun FeedDialog(
    existing: FeedSource?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onTest: (String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var url by remember { mutableStateOf(existing?.url.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add feed" else "Edit feed") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(url, { url = it }, label = { Text("RSS URL") })
                TextButton(onClick = { onTest(url) }) { Text("Test feed") }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, url) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
