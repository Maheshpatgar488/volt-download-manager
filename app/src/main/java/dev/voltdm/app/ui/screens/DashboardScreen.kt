package dev.voltdm.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.DownloadCategory
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.model.StorageStats
import dev.voltdm.app.ui.components.DownloadTaskCard
import dev.voltdm.app.ui.components.FlatProgressPillBar
import dev.voltdm.app.ui.components.GlobalTelemetryHeaderBar
import dev.voltdm.app.ui.components.MonochromeFilterPill
import dev.voltdm.app.ui.components.PowerToolKind
import dev.voltdm.app.ui.components.SpeedSparklineChart
import dev.voltdm.app.ui.theme.VoltExtraShapes
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.ui.theme.voltTokens
import dev.voltdm.app.util.Formatters

private enum class HomeQueueChip(val label: String) {
    ALL("All"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    VIDEO("Video"),
    ARCHIVES("Archives"),
    TORRENTS("Torrents")
}

private data class QuickToolSpec(
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val onClick: () -> Unit
)

/**
 * Step 4.1: Main Queue Screen (Home)
 * Sticky GlobalTelemetryHeaderBar + Horizontal Monochrome Filter Chip Strip + Uniform DownloadTaskCards
 * + Bottom-right accent-primary "+ Add URL" pill FAB + Clipboard auto-detect banner.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    tasks: List<DownloadTask>,
    settings: AppSettings,
    storageStats: StorageStats,
    speedHistory: List<Long>,
    sniffedCount: Int,
    isWifi: Boolean,
    isExpandedWidth: Boolean,
    clipboardCandidateUrl: String?,
    onDismissClipboard: () -> Unit,
    onAddClipboardUrl: (String) -> Unit,
    onOpenAddUrl: () -> Unit,
    onOpenHlsAdd: () -> Unit,
    onOpenBrowser: (openSniffer: Boolean) -> Unit,
    onOpenVault: () -> Unit,
    onOpenTool: (PowerToolKind) -> Unit,
    onOpenDownloadsFiltered: (onlyActive: Boolean) -> Unit,
    onOpenSearchDownloads: () -> Unit,
    onTogglePauseAll: () -> Unit = {},
    onToggleTask: (DownloadTask) -> Unit,
    onCancelTask: (DownloadTask) -> Unit,
    onInspectTask: (DownloadTask) -> Unit,
    onOpenCompletedFile: (DownloadTask) -> Unit,
    onRefreshExpiredLink: (DownloadTask) -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.screenGutterCompact

    var selectedChip by remember { mutableStateOf(HomeQueueChip.ALL) }

    val publicTasks = remember(tasks) { tasks.filterNot { it.isVault } }
    val activeTasks = remember(publicTasks) {
        publicTasks.filter { it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.PROBING }
    }
    val queuedCount = remember(publicTasks) {
        publicTasks.count { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.SCHEDULED }
    }
    val doneCount = remember(publicTasks) {
        publicTasks.count { it.status == DownloadStatus.COMPLETED }
    }
    val totalSpeed = activeTasks.sumOf { it.speedBps }

    val visibleTasks = remember(publicTasks, selectedChip) {
        when (selectedChip) {
            HomeQueueChip.ALL -> publicTasks
            HomeQueueChip.DOWNLOADING -> publicTasks.filter {
                it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.PROBING || it.status == DownloadStatus.QUEUED
            }
            HomeQueueChip.PAUSED -> publicTasks.filter {
                it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.SCHEDULED || it.status == DownloadStatus.FAILED
            }
            HomeQueueChip.COMPLETED -> publicTasks.filter { it.status == DownloadStatus.COMPLETED }
            HomeQueueChip.VIDEO -> publicTasks.filter { it.category == DownloadCategory.VIDEO || it.isHls }
            HomeQueueChip.ARCHIVES -> publicTasks.filter { it.category == DownloadCategory.ARCHIVE || it.category == DownloadCategory.APK }
            HomeQueueChip.TORRENTS -> publicTasks.filter { it.isTorrent || it.category == DownloadCategory.TORRENT }
        }
    }

    val quickTools = listOf(
        QuickToolSpec("Browser", Icons.Rounded.Public, onClick = { onOpenBrowser(false) }),
        QuickToolSpec("Sniffer", Icons.Rounded.Radar, badgeCount = sniffedCount, onClick = { onOpenBrowser(true) }),
        QuickToolSpec("Batch", Icons.Rounded.AutoAwesomeMotion, onClick = { onOpenTool(PowerToolKind.BATCH) }),
        QuickToolSpec("Grabber", Icons.Rounded.TravelExplore, onClick = { onOpenTool(PowerToolKind.GRABBER) }),
        QuickToolSpec("Torrent", Icons.Rounded.Bolt, onClick = { onOpenTool(PowerToolKind.TORRENT) }),
        QuickToolSpec("Schedule", Icons.Rounded.Schedule, onClick = { onOpenTool(PowerToolKind.SCHEDULER) })
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(t.bgCanvas)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlobalTelemetryHeaderBar(
                title = "VoltDM",
                aggregateSpeedBps = totalSpeed,
                activeCount = activeTasks.size,
                queuedCount = queuedCount,
                horizontalGutter = horizontalGutter,
                hasActiveTransfers = activeTasks.isNotEmpty(),
                hasAnyTransfers = publicTasks.isNotEmpty(),
                onTogglePauseAll = onTogglePauseAll,
                trailingActions = {
                    IconButton(onClick = onOpenSearchDownloads, modifier = Modifier.size(sp.touchTarget)) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search transfers", tint = t.textPrimary)
                    }
                    IconButton(onClick = onOpenVault, modifier = Modifier.size(sp.touchTarget)) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Open Private Vault", tint = t.textSecondary)
                    }
                }
            )

            if (settings.wifiOnlyDefault && !isWifi) {
                Surface(color = t.warningContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = horizontalGutter, vertical = sp.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = t.statusWarning, modifier = Modifier.size(sp.iconSm))
                        Text(
                            "Wi-Fi-only guard paused transfers until Wi-Fi reconnects",
                            style = MaterialTheme.typography.labelMedium,
                            color = t.statusWarning
                        )
                    }
                }
            }

            if (isExpandedWidth) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalGutter, vertical = sp.md),
                    horizontalArrangement = Arrangement.spacedBy(sp.lg)
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(0.9f),
                        contentPadding = PaddingValues(bottom = sp.huge + sp.lg),
                        verticalArrangement = Arrangement.spacedBy(sp.md)
                    ) {
                        if (!clipboardCandidateUrl.isNullOrBlank()) {
                            item(key = "clipboard") {
                                ClipboardBannerCard(clipboardCandidateUrl, onAddClipboardUrl, onDismissClipboard)
                            }
                        }
                        item(key = "telemetry_summary") {
                            TelemetrySummaryCard(
                                totalSpeedBps = totalSpeed,
                                activeCount = activeTasks.size,
                                queuedCount = queuedCount,
                                doneCount = doneCount,
                                defaultThreads = settings.defaultThreads,
                                speedHistory = speedHistory,
                                storageStats = storageStats
                            )
                        }
                        item(key = "quick_tools") {
                            UtilityStripCard(tools = quickTools, onOpenHlsAdd = onOpenHlsAdd)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1.1f),
                        contentPadding = PaddingValues(bottom = sp.huge + sp.lg),
                        verticalArrangement = Arrangement.spacedBy(sp.sm)
                    ) {
                        item(key = "chip_strip") {
                            HomeFilterChipRow(selectedChip = selectedChip, onSelect = { selectedChip = it })
                        }
                        item(key = "queue_hdr") {
                            SectionHeaderRow(
                                title = "Active Downloads (${activeTasks.size})",
                                actionLabel = "All transfers",
                                onAction = { onOpenDownloadsFiltered(false) }
                            )
                        }
                        if (visibleTasks.isEmpty()) {
                            item(key = "empty_dash") {
                                EmptyTransfersCard(onOpenAddUrl = onOpenAddUrl, onOpenBrowser = { onOpenBrowser(false) })
                            }
                        } else {
                            items(visibleTasks, key = { it.id }) { task ->
                                DownloadTaskCard(
                                    task = task,
                                    onTogglePauseResume = { onToggleTask(task) },
                                    onCancel = { onCancelTask(task) },
                                    onInspect = { onInspectTask(task) },
                                    onOpenFile = { onOpenCompletedFile(task) },
                                    onRefreshExpiredLink = { onRefreshExpiredLink(task) }
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = horizontalGutter,
                        end = horizontalGutter,
                        top = sp.md,
                        bottom = sp.huge + sp.xl
                    ),
                    verticalArrangement = Arrangement.spacedBy(sp.sm)
                ) {
                    if (!clipboardCandidateUrl.isNullOrBlank()) {
                        item(key = "clipboard") {
                            ClipboardBannerCard(clipboardCandidateUrl, onAddClipboardUrl, onDismissClipboard)
                        }
                    }

                    item(key = "chip_strip") {
                        HomeFilterChipRow(selectedChip = selectedChip, onSelect = { selectedChip = it })
                    }

                    item(key = "telemetry_summary") {
                        TelemetrySummaryCard(
                            totalSpeedBps = totalSpeed,
                            activeCount = activeTasks.size,
                            queuedCount = queuedCount,
                            doneCount = doneCount,
                            defaultThreads = settings.defaultThreads,
                            speedHistory = speedHistory,
                            storageStats = storageStats
                        )
                    }

                    item(key = "quick_tools") {
                        UtilityStripCard(tools = quickTools, onOpenHlsAdd = onOpenHlsAdd)
                    }

                    item(key = "queue_hdr") {
                        SectionHeaderRow(
                            title = "Active Downloads (${activeTasks.size})",
                            actionLabel = if (publicTasks.isNotEmpty()) "All transfers" else null,
                            onAction = { onOpenDownloadsFiltered(false) }
                        )
                    }

                    if (visibleTasks.isEmpty()) {
                        item(key = "empty_dash") {
                            EmptyTransfersCard(onOpenAddUrl = onOpenAddUrl, onOpenBrowser = { onOpenBrowser(false) })
                        }
                    } else {
                        items(visibleTasks, key = { it.id }) { task ->
                            DownloadTaskCard(
                                task = task,
                                onTogglePauseResume = { onToggleTask(task) },
                                onCancel = { onCancelTask(task) },
                                onInspect = { onInspectTask(task) },
                                onOpenFile = { onOpenCompletedFile(task) },
                                onRefreshExpiredLink = { onRefreshExpiredLink(task) }
                            )
                        }
                    }
                }
            }
        }

        // Bottom-right solid accent-primary pill FAB ("+ Add URL")
        ExtendedFloatingActionButton(
            onClick = onOpenAddUrl,
            containerColor = t.accentPrimary,
            contentColor = t.accentOnPrimary,
            shape = VoltExtraShapes.pill,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Add URL", maxLines = 1, softWrap = false) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(sp.lg)
        )
    }
}

@Composable
private fun HomeFilterChipRow(
    selectedChip: HomeQueueChip,
    onSelect: (HomeQueueChip) -> Unit
) {
    val sp = MaterialTheme.voltSpacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(sp.xs)
    ) {
        HomeQueueChip.entries.forEach { chip ->
            MonochromeFilterPill(
                label = chip.label,
                selected = selectedChip == chip,
                onClick = { onSelect(chip) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TelemetrySummaryCard(
    totalSpeedBps: Long,
    activeCount: Int,
    queuedCount: Int,
    doneCount: Int,
    defaultThreads: Int,
    speedHistory: List<Long>,
    storageStats: StorageStats
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing

    Surface(
        color = t.bgSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(sp.hairline, t.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(sp.md),
            verticalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(sp.xs)
            ) {
                Column {
                    Text(
                        text = if (activeCount > 0) "Live Throughput" else "Engine Ready",
                        style = MaterialTheme.typography.labelMedium,
                        color = t.textSecondary
                    )
                    Text(
                        text = Formatters.speed(totalSpeedBps),
                        style = VoltNumericStyles.heroMetric,
                        color = if (activeCount > 0) t.statusDownloading else t.textPrimary
                    )
                }

                Surface(
                    color = t.bgElevated,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(sp.hairline, t.borderSubtle)
                ) {
                    Text(
                        text = "${defaultThreads}x sockets • $activeCount active • $queuedCount queued • $doneCount done",
                        style = VoltNumericStyles.inlineMetric,
                        color = t.textSecondary,
                        modifier = Modifier.padding(horizontal = sp.xs, vertical = sp.xxs)
                    )
                }
            }

            if (speedHistory.any { it > 0L }) {
                SpeedSparklineChart(samplesBps = speedHistory)
            }

            if (storageStats.totalBytes > 0L) {
                val usedFraction = ((storageStats.totalBytes - storageStats.freeBytes).toFloat() /
                    storageStats.totalBytes.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(sp.xxs)
                    ) {
                        Text(
                            text = "VoltDM: ${Formatters.bytes(storageStats.voltUsedBytes)}",
                            style = VoltNumericStyles.inlineMetric,
                            color = t.textSecondary
                        )
                        Text(
                            text = "${Formatters.bytes(storageStats.freeBytes)} free",
                            style = VoltNumericStyles.inlineMetric,
                            color = t.textPrimary
                        )
                    }
                    FlatProgressPillBar(progress = usedFraction, status = DownloadStatus.ACTIVE)
                }
            }
        }
    }
}

@Composable
private fun UtilityStripCard(
    tools: List<QuickToolSpec>,
    onOpenHlsAdd: () -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = t.bgSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(sp.hairline, t.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = sp.sm, vertical = sp.xs),
            horizontalArrangement = Arrangement.spacedBy(sp.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tools.forEach { spec ->
                Surface(
                    color = t.bgElevated,
                    shape = VoltExtraShapes.pill,
                    border = BorderStroke(sp.hairline, t.borderSubtle),
                    modifier = Modifier
                        .defaultMinSize(minHeight = sp.touchTarget)
                        .clip(VoltExtraShapes.pill)
                        .semantics { role = Role.Button }
                        .clickable(onClick = spec.onClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = sp.sm, vertical = sp.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(sp.xxs)
                    ) {
                        Icon(spec.icon, contentDescription = null, tint = t.textPrimary, modifier = Modifier.size(sp.iconSm))
                        Text(
                            text = if (spec.badgeCount > 0) "${spec.label} (${spec.badgeCount})" else spec.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = t.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            TextButton(
                onClick = onOpenHlsAdd,
                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Text("HLS", color = t.accentPrimary, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun ClipboardBannerCard(
    url: String,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = t.bgSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(sp.hairline, t.accentPrimary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(sp.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = t.accentPrimary)
            Column(modifier = Modifier.weight(1f)) {
                Text("Copied link ready", style = MaterialTheme.typography.labelLarge, color = t.textPrimary)
                Text(
                    text = url,
                    style = VoltNumericStyles.inlineMetric,
                    color = t.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = { onAdd(url) },
                colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Text("Add")
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(sp.touchTarget)) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss clipboard link", tint = t.textSecondary)
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = t.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Text(actionLabel, color = t.accentPrimary)
            }
        }
    }
}

@Composable
private fun EmptyTransfersCard(
    onOpenAddUrl: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = t.bgSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(sp.hairline, t.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(sp.lg),
            verticalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            Text("Queue is clear", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
            Text(
                "Add a direct HTTP/HTTPS link, magnet URI, or HLS stream, or capture video streams in the built-in Browser.",
                style = MaterialTheme.typography.bodyMedium,
                color = t.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(sp.sm)) {
                Button(
                    onClick = onOpenAddUrl,
                    colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Add URL")
                }
                OutlinedButton(
                    onClick = onOpenBrowser,
                    border = BorderStroke(sp.hairline, t.borderSubtle),
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Browser", color = t.textPrimary)
                }
            }
        }
    }
}
