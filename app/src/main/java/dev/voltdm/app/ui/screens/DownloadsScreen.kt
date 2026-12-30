package dev.voltdm.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.DownloadCategory
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.ui.components.DownloadTaskCard
import dev.voltdm.app.ui.theme.LocalVoltPalette
import dev.voltdm.app.util.Formatters

private enum class StatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    QUEUED("Queued"),
    DONE("Completed")
}

@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    settings: AppSettings,
    isWifi: Boolean,
    clipboardCandidateUrl: String?,
    onDismissClipboard: () -> Unit,
    onAddClipboardUrl: (String) -> Unit,
    onOpenAddUrl: () -> Unit,
    onOpenBrowser: () -> Unit,
    onTogglePauseAll: () -> Unit,
    onCycleGlobalLimit: () -> Unit,
    onToggleTask: (DownloadTask) -> Unit,
    onInspectTask: (DownloadTask) -> Unit,
    onOpenCompletedFile: (DownloadTask) -> Unit,
    onRefreshExpiredLink: (DownloadTask) -> Unit
) {
    val p = LocalVoltPalette.current
    var statusFilter by remember { mutableStateOf(StatusFilter.ALL) }
    var categoryFilter by remember { mutableStateOf(DownloadCategory.ALL) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val publicTasks = remember(tasks) { tasks.filterNot { it.isVault } }
    val activeTasks = remember(publicTasks) {
        publicTasks.filter { it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.PROBING }
    }
    val totalSpeed = activeTasks.sumOf { it.speedBps }

    val filtered = remember(publicTasks, statusFilter, categoryFilter, query) {
        publicTasks.filter { task ->
            val statusOk = when (statusFilter) {
                StatusFilter.ALL -> true
                StatusFilter.ACTIVE -> task.status == DownloadStatus.ACTIVE || task.status == DownloadStatus.PROBING || task.status == DownloadStatus.PAUSED || task.status == DownloadStatus.FAILED
                StatusFilter.QUEUED -> task.status == DownloadStatus.QUEUED || task.status == DownloadStatus.SCHEDULED
                StatusFilter.DONE -> task.status == DownloadStatus.COMPLETED
            }
            val catOk = categoryFilter == DownloadCategory.ALL || task.category == categoryFilter
            val qOk = query.isBlank() || task.fileName.contains(query, ignoreCase = true) || task.url.contains(query, ignoreCase = true)
            statusOk && catOk && qOk
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(p.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Telemetry Header (Space Read: STEP 4, outer 16dp, 48dp targets)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = p.accentText, modifier = Modifier.size(24.dp))
                        Column {
                            Text("VoltDM", style = MaterialTheme.typography.headlineSmall, color = p.text)
                            Text(
                                text = if (activeTasks.isNotEmpty()) {
                                    "${activeTasks.size} active • ${Formatters.speed(totalSpeed)}"
                                } else {
                                    "${publicTasks.size} transfers • ${settings.defaultThreads}x default"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeTasks.isNotEmpty()) p.accentText else p.textMuted
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            color = p.surfaceElevated,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onCycleGlobalLimit)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = "Speed limit", tint = if (settings.globalSpeedLimitKbps > 0) p.warning else p.accentText, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (settings.globalSpeedLimitKbps > 0) "${settings.globalSpeedLimitKbps / 1024}M" else "Max",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.text
                                )
                            }
                        }

                        IconButton(onClick = { searchOpen = !searchOpen }, modifier = Modifier.size(48.dp)) {
                            Icon(if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search, contentDescription = "Search downloads", tint = p.text)
                        }

                        if (publicTasks.isNotEmpty()) {
                            IconButton(onClick = onTogglePauseAll, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = if (activeTasks.isNotEmpty()) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (activeTasks.isNotEmpty()) "Pause All" else "Resume All",
                                    tint = if (activeTasks.isNotEmpty()) p.warning else p.accentText
                                )
                            }
                        }
                    }
                }

                if (searchOpen) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Filter by filename or host...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.accent,
                            unfocusedBorderColor = p.borderInput,
                            focusedTextColor = p.text,
                            unfocusedTextColor = p.text
                        )
                    )
                }

                // Network status + status filters
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = p.surfaceElevated, shape = RoundedCornerShape(999.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isWifi) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = if (isWifi) p.success else p.warning,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isWifi) "Wi-Fi" else "Cellular",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.textMuted
                            )
                        }
                    }

                    StatusFilter.entries.forEach { sf ->
                        FilterChip(
                            selected = statusFilter == sf,
                            onClick = { statusFilter = sf },
                            label = { Text(sf.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.accent,
                                selectedLabelColor = p.onAccent
                            )
                        )
                    }
                }

                // Category Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DownloadCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.surfaceElevated,
                                selectedLabelColor = p.accentText
                            )
                        )
                    }
                }
            }

            // Clipboard quick link banner
            if (!clipboardCandidateUrl.isNullOrBlank()) {
                Surface(
                    color = p.surfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, p.accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = p.accentText)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Link detected in clipboard", style = MaterialTheme.typography.labelMedium, color = p.text)
                            Text(
                                clipboardCandidateUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = p.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { onAddClipboardUrl(clipboardCandidateUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Grab", fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = onDismissClipboard, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = p.textMuted)
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = p.accentText, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (publicTasks.isEmpty()) "Ready for 32x Turbo Transfers" else "No matching downloads",
                        style = MaterialTheme.typography.titleMedium,
                        color = p.text
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Paste any direct link, HLS stream, or magnet URI — or browse ad-free to auto-capture videos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textMuted
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenAddUrl,
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add URL", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onOpenBrowser, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = p.accentText)
                            Spacer(Modifier.width(6.dp))
                            Text("Open Browser", color = p.accentText)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            onTogglePauseResume = { onToggleTask(task) },
                            onInspect = { onInspectTask(task) },
                            onOpenFile = { onOpenCompletedFile(task) },
                            onRefreshExpiredLink = { onRefreshExpiredLink(task) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenAddUrl,
            containerColor = p.accent,
            contentColor = p.onAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add download URL")
        }
    }
}
