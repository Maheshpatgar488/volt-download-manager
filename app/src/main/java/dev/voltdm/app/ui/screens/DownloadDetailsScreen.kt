package dev.voltdm.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import dev.voltdm.app.model.ChunkState
import dev.voltdm.app.model.ChunkStatus
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.ui.components.SegmentedThreadBar
import dev.voltdm.app.ui.components.SpeedSparklineChart
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSemantics
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.util.Formatters
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadDetailsScreen(
    task: DownloadTask,
    isExpandedWidth: Boolean = false,
    onBack: () -> Unit,
    onTogglePauseResume: () -> Unit,
    onCycleTaskSpeedLimit: (Int) -> Unit,
    onUpdateThreads: (Int) -> Unit,
    onDeleteTask: (deleteFile: Boolean) -> Unit,
    onOpenFile: () -> Unit,
    onShareFile: () -> Unit,
    onRefreshExpiredLink: () -> Unit
) {
    BackHandler(onBack = onBack)

    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
    val sp = MaterialTheme.voltSpacing
    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.screenGutterCompact

    var overflowOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val isActive = task.status == DownloadStatus.ACTIVE || task.status == DownloadStatus.PROBING
    val pct = (task.progressFraction * 100f).toInt().coerceIn(0, 100)
    val remainingBytes = if (task.totalBytes > 0L) (task.totalBytes - task.downloadedBytes).coerceAtLeast(0L) else -1L
    val hostName = remember(task.url) { runCatching { URI(task.url).host }.getOrNull() ?: "Direct link" }
    val protocolLabel = remember(task.url, task.isHls, task.isTorrent) {
        when {
            task.isHls -> "HLS (.m3u8)"
            task.isTorrent -> "Torrent / Magnet"
            task.url.startsWith("https://", true) -> "HTTPS"
            else -> "HTTP"
        }
    }
    val addedDateText = remember(task.createdAt) {
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(task.createdAt))
    }

    val peakSpeedBps = remember(task.speedHistoryBps, task.speedBps) {
        (task.speedHistoryBps + task.speedBps).maxOrNull() ?: 0L
    }
    val avgSpeedBps = remember(task.speedHistoryBps) {
        val nonZero = task.speedHistoryBps.filter { it > 0L }
        if (nonZero.isEmpty()) 0L else nonZero.sum() / nonZero.size
    }

    Box(modifier = Modifier.fillMaxSize().background(cs.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top App Bar
            Surface(color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sp.xs, vertical = sp.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.size(sp.touchTarget)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = cs.onSurface)
                        }
                        Text("Download Details", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (task.status == DownloadStatus.COMPLETED) {
                            IconButton(onClick = onShareFile, modifier = Modifier.size(sp.touchTarget)) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share file", tint = cs.onSurface)
                            }
                        }
                        Box {
                            IconButton(onClick = { overflowOpen = true }, modifier = Modifier.size(sp.touchTarget)) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", tint = cs.onSurface)
                            }
                            DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                                if (task.isExpiredAuthError) {
                                    DropdownMenuItem(
                                        text = { Text("Refresh expired link in browser") },
                                        onClick = {
                                            overflowOpen = false
                                            onRefreshExpiredLink()
                                        }
                                    )
                                }
                                if (!task.isHls && task.status != DownloadStatus.COMPLETED) {
                                    listOf(8, 16, 32).forEach { count ->
                                        DropdownMenuItem(
                                            text = { Text("Set ${count}x threads${if (task.threads == count) " ✓" else ""}") },
                                            onClick = {
                                                overflowOpen = false
                                                onUpdateThreads(count)
                                            }
                                        )
                                    }
                                }
                                DropdownMenuItem(
                                    text = { Text("Delete transfer", color = sem.danger) },
                                    onClick = {
                                        overflowOpen = false
                                        confirmDelete = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = horizontalGutter,
                    end = horizontalGutter,
                    top = sp.md,
                    bottom = sp.xl
                ),
                verticalArrangement = Arrangement.spacedBy(sp.md)
            ) {
                // Hero File & Progress Card
                item(key = "hero") {
                    Surface(
                        color = cs.surfaceContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(sp.md),
                            verticalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(sp.sm)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = sp.badgeBox, minHeight = sp.badgeBox)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(cs.primaryContainer)
                                        .padding(horizontal = sp.xs, vertical = sp.xxs),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val badge = if (task.isHls) "HLS" else task.category.label.take(3).uppercase()
                                    Text(badge, style = VoltNumericStyles.codeLabel, color = cs.onPrimaryContainer, maxLines = 1, softWrap = false)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        task.fileName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = cs.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "$hostName • ${task.status.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(sp.xxs)
                            ) {
                                Text("$pct%", style = VoltNumericStyles.heroMetric, color = cs.primary)
                                Text(
                                    if (isActive) Formatters.speed(task.speedBps) else task.status.name,
                                    style = VoltNumericStyles.statCounter,
                                    color = cs.onSurface
                                )
                            }

                            SegmentedThreadBar(chunks = task.chunks, fallbackProgress = task.progressFraction)

                            val denseFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.4f
                            if (denseFont) {
                                Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                                    DetailMetricTile("Downloaded", Formatters.bytes(task.downloadedBytes), Modifier.fillMaxWidth())
                                    DetailMetricTile(
                                        "Remaining",
                                        if (remainingBytes >= 0L) Formatters.bytes(remainingBytes) else "--",
                                        Modifier.fillMaxWidth()
                                    )
                                    DetailMetricTile(
                                        "ETA",
                                        if (isActive && task.etaSeconds > 0L) Formatters.eta(task.etaSeconds) else "--",
                                        Modifier.fillMaxWidth()
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(sp.xs)
                                ) {
                                    DetailMetricTile("Downloaded", Formatters.bytes(task.downloadedBytes), Modifier.weight(1f))
                                    DetailMetricTile(
                                        "Remaining",
                                        if (remainingBytes >= 0L) Formatters.bytes(remainingBytes) else "--",
                                        Modifier.weight(1f)
                                    )
                                    DetailMetricTile(
                                        "ETA",
                                        if (isActive && task.etaSeconds > 0L) Formatters.eta(task.etaSeconds) else "--",
                                        Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Transfer Speed Sparkline Card
                item(key = "speed_chart") {
                    Surface(
                        color = cs.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(sp.md),
                            verticalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Transfer Speed", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                Text(
                                    text = if (peakSpeedBps > 0L) "Peak ${Formatters.speed(peakSpeedBps)}" else "Awaiting samples",
                                    style = VoltNumericStyles.inlineMetric,
                                    color = cs.primary
                                )
                            }
                            SpeedSparklineChart(samplesBps = task.speedHistoryBps)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Average: ${Formatters.speed(avgSpeedBps)}",
                                    style = VoltNumericStyles.inlineMetric,
                                    color = cs.onSurfaceVariant
                                )
                                Text(
                                    if (task.speedLimitKbps > 0) "Cap: ${task.speedLimitKbps} KB/s" else "Uncapped",
                                    style = VoltNumericStyles.inlineMetric,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Multi-Connection Segments Section
                item(key = "segments_hdr") {
                    Surface(
                        color = cs.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(sp.md),
                            verticalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            val title = when {
                                task.isHls -> "HLS Segment Pipeline (${task.hlsDoneSegments}/${task.hlsTotalSegments})"
                                task.chunks.isNotEmpty() -> "Multi-Connection Segments (${task.chunks.size})"
                                else -> "Single-Stream Transfer"
                            }
                            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Text(
                                when {
                                    task.isHls -> "Segments download across up to ${task.threads}x concurrent sockets."
                                    task.chunks.isNotEmpty() -> "Lock-free FileChannel range writes with trailing work-stealing."
                                    else -> "Server did not advertise HTTP byte-range support."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }

                if (task.chunks.isNotEmpty()) {
                    items(task.chunks, key = { "chunk_${it.index}" }) { chunk ->
                        ChunkRowCard(chunk = chunk)
                    }
                }

                // File Information Spec Card
                item(key = "file_info") {
                    Surface(
                        color = cs.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(sp.md),
                            verticalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            Text("File Information", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Spacer(Modifier.height(sp.xxs))
                            SpecRow("Total Size", if (task.totalBytes > 0L) Formatters.bytes(task.totalBytes) else "Unknown")
                            HorizontalDivider(color = cs.outlineVariant)
                            SpecRow("Storage Path", task.localPath)
                            HorizontalDivider(color = cs.outlineVariant)
                            SpecRow("Range Support", if (task.supportsRange) "HTTP 206 Partial Content" else "Single Stream")
                            HorizontalDivider(color = cs.outlineVariant)
                            SpecRow("Protocol", protocolLabel)
                            HorizontalDivider(color = cs.outlineVariant)
                            SpecRow("Vault Status", if (task.isEncryptedAtRest) "AES-256-GCM Encrypted" else if (task.isVault) "Private Vault" else "Standard Downloads")
                            HorizontalDivider(color = cs.outlineVariant)
                            SpecRow("Added", addedDateText)
                        }
                    }
                }
            }

            // Pinned Bottom Action Bar (adapts cleanly at >=1.4x fontScale without horizontal button crush)
            Surface(color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                val nextCap = when (task.speedLimitKbps) {
                    0 -> 512
                    512 -> 2048
                    2048 -> 5120
                    else -> 0
                }
                val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.4f

                @Composable
                fun PrimaryDetailAction(mod: Modifier) {
                    when (task.status) {
                        DownloadStatus.COMPLETED -> {
                            Button(onClick = onOpenFile, modifier = mod.defaultMinSize(minHeight = sp.touchTarget)) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(sp.iconMd))
                                Spacer(Modifier.width(sp.xs))
                                Text("Open File", maxLines = 1, softWrap = false)
                            }
                        }
                        DownloadStatus.FAILED -> {
                            if (task.isExpiredAuthError) {
                                Button(onClick = onRefreshExpiredLink, modifier = mod.defaultMinSize(minHeight = sp.touchTarget)) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(sp.iconMd))
                                    Spacer(Modifier.width(sp.xs))
                                    Text("Refresh Link", maxLines = 1, softWrap = false)
                                }
                            } else {
                                Button(onClick = onTogglePauseResume, modifier = mod.defaultMinSize(minHeight = sp.touchTarget)) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(sp.iconMd))
                                    Spacer(Modifier.width(sp.xs))
                                    Text("Retry", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                        else -> {
                            Button(onClick = onTogglePauseResume, modifier = mod.defaultMinSize(minHeight = sp.touchTarget)) {
                                Icon(
                                    imageVector = if (isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(sp.iconMd)
                                )
                                Spacer(Modifier.width(sp.xs))
                                Text(if (isActive) "Pause" else "Resume", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                if (isLargeFont) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = horizontalGutter, vertical = sp.sm),
                        verticalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        PrimaryDetailAction(Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.touchTarget)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(sp.iconMd))
                                Spacer(Modifier.width(sp.xxs))
                                Text("Cancel", maxLines = 1, softWrap = false)
                            }
                            FilledTonalButton(
                                onClick = { onCycleTaskSpeedLimit(nextCap) },
                                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = "Cycle speed cap", modifier = Modifier.size(sp.iconMd))
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = horizontalGutter, vertical = sp.sm),
                        horizontalArrangement = Arrangement.spacedBy(sp.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(sp.iconMd))
                            Spacer(Modifier.width(sp.xxs))
                            Text("Cancel", maxLines = 1, softWrap = false)
                        }
                        PrimaryDetailAction(Modifier.weight(1f))
                        FilledTonalButton(
                            onClick = { onCycleTaskSpeedLimit(nextCap) },
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        ) {
                            Icon(Icons.Rounded.Speed, contentDescription = "Cycle speed cap", modifier = Modifier.size(sp.iconMd))
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete transfer?") },
            text = { Text("Remove ${task.fileName} and delete downloaded file data from disk.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteTask(true)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Delete", color = sem.danger)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDelete = false },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Keep")
                }
            }
        )
    }
}

@Composable
private fun DetailMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = cs.surfaceContainerLow,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(sp.sm), verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1)
            Text(value, style = VoltNumericStyles.inlineMetric, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ChunkRowCard(chunk: ChunkState) {
    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
    val sp = MaterialTheme.voltSpacing
    val pct = if (chunk.status == ChunkStatus.DONE) 100 else (chunk.progressFraction * 100f).toInt().coerceIn(0, 100)
    val barColor = when (chunk.status) {
        ChunkStatus.DONE -> sem.success
        ChunkStatus.ACTIVE -> cs.primary
        ChunkStatus.ERROR -> sem.danger
        ChunkStatus.IDLE -> cs.outline
    }

    Surface(
        color = cs.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(sp.sm), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Thread #${chunk.index + 1}", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                val right = if (chunk.status == ChunkStatus.ACTIVE && chunk.speedBps > 0L) {
                    "${Formatters.speed(chunk.speedBps)} • $pct%"
                } else {
                    "${chunk.status.name.lowercase().replaceFirstChar { it.uppercase() }} • $pct%"
                }
                Text(right, style = VoltNumericStyles.inlineMetric, color = barColor)
            }
            LinearProgressIndicator(
                progress = { if (chunk.status == ChunkStatus.DONE) 1f else chunk.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sp.progressThin)
                    .clip(MaterialTheme.shapes.extraSmall),
                color = barColor,
                trackColor = cs.surfaceContainerHighest
            )
            Text(
                text = if (chunk.endByte >= chunk.startByte) {
                    "${Formatters.bytes(chunk.startByte)} – ${Formatters.bytes(chunk.endByte)}"
                } else {
                    "Streamed ${Formatters.bytes(chunk.downloadedByte)}"
                },
                style = VoltNumericStyles.inlineMetric,
                color = cs.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = sp.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(end = sp.md)
        )
        Text(
            value,
            style = VoltNumericStyles.inlineMetric,
            color = cs.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
