package dev.voltdm.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.model.StorageStats
import dev.voltdm.app.ui.components.DownloadTaskCard
import dev.voltdm.app.ui.components.PowerToolKind
import dev.voltdm.app.ui.components.SpeedSparklineChart
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSemantics
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.util.Formatters

private data class QuickActionSpec(
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val onClick: () -> Unit
)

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
    onToggleTask: (DownloadTask) -> Unit,
    onCancelTask: (DownloadTask) -> Unit,
    onInspectTask: (DownloadTask) -> Unit,
    onOpenCompletedFile: (DownloadTask) -> Unit,
    onRefreshExpiredLink: (DownloadTask) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing
    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.screenGutterCompact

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
    val recentTasks = remember(publicTasks) {
        publicTasks.filterNot { it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.PROBING }.take(6)
    }
    val totalSpeed = activeTasks.sumOf { it.speedBps }

    val quickActions = listOf(
        QuickActionSpec("Add URL", Icons.Rounded.AddLink, onClick = onOpenAddUrl),
        QuickActionSpec("Browser", Icons.Rounded.Public, onClick = { onOpenBrowser(false) }),
        QuickActionSpec("Sniffer", Icons.Rounded.Radar, badgeCount = sniffedCount, onClick = { onOpenBrowser(true) }),
        QuickActionSpec("HLS Stream", Icons.Rounded.PlayCircleOutline, onClick = onOpenHlsAdd),
        QuickActionSpec("Batch", Icons.Rounded.AutoAwesomeMotion, onClick = { onOpenTool(PowerToolKind.BATCH) }),
        QuickActionSpec("Grabber", Icons.Rounded.TravelExplore, onClick = { onOpenTool(PowerToolKind.GRABBER) }),
        QuickActionSpec("Torrent", Icons.Rounded.Bolt, onClick = { onOpenTool(PowerToolKind.TORRENT) }),
        QuickActionSpec("Schedule", Icons.Rounded.Schedule, onClick = { onOpenTool(PowerToolKind.SCHEDULER) })
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        DashboardTopBar(
            horizontalGutter = horizontalGutter,
            isWifi = isWifi,
            wifiOnlyDefault = settings.wifiOnlyDefault,
            onSearchClick = onOpenSearchDownloads,
            onVaultShortcut = onOpenVault,
            onAddClick = onOpenAddUrl
        )

        if (isExpandedWidth) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalGutter, vertical = sp.md),
                horizontalArrangement = Arrangement.spacedBy(sp.xl)
            ) {
                LazyColumn(
                    modifier = Modifier.weight(0.95f),
                    contentPadding = PaddingValues(bottom = sp.xl),
                    verticalArrangement = Arrangement.spacedBy(sp.md)
                ) {
                    if (!clipboardCandidateUrl.isNullOrBlank()) {
                        item(key = "clipboard") {
                            ClipboardBannerCard(clipboardCandidateUrl, onAddClipboardUrl, onDismissClipboard)
                        }
                    }
                    item(key = "hero") {
                        TransferHeroCard(
                            totalSpeedBps = totalSpeed,
                            activeCount = activeTasks.size,
                            queuedCount = queuedCount,
                            doneCount = doneCount,
                            defaultThreads = settings.defaultThreads,
                            speedHistory = speedHistory,
                            storageStats = storageStats
                        )
                    }
                    item(key = "quick_actions") {
                        QuickActionsSection(actions = quickActions, columns = 4)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1.05f),
                    contentPadding = PaddingValues(bottom = sp.xl),
                    verticalArrangement = Arrangement.spacedBy(sp.sm)
                ) {
                    item(key = "active_hdr") {
                        SectionHeaderRow(
                            title = "Active Downloads (${activeTasks.size})",
                            actionLabel = if (activeTasks.isNotEmpty()) "See all" else null,
                            onAction = { onOpenDownloadsFiltered(true) }
                        )
                    }
                    if (activeTasks.isEmpty() && recentTasks.isEmpty()) {
                        item(key = "empty_dash") {
                            EmptyTransfersCard(onOpenAddUrl = onOpenAddUrl, onOpenBrowser = { onOpenBrowser(false) })
                        }
                    } else {
                        items(activeTasks, key = { it.id }) { task ->
                            DownloadTaskCard(
                                task = task,
                                onTogglePauseResume = { onToggleTask(task) },
                                onCancel = { onCancelTask(task) },
                                onInspect = { onInspectTask(task) },
                                onOpenFile = { onOpenCompletedFile(task) },
                                onRefreshExpiredLink = { onRefreshExpiredLink(task) }
                            )
                        }
                        if (recentTasks.isNotEmpty()) {
                            item(key = "recent_hdr") {
                                SectionHeaderRow(
                                    title = "Recent Transfers",
                                    actionLabel = "All transfers",
                                    onAction = { onOpenDownloadsFiltered(false) }
                                )
                            }
                            items(recentTasks, key = { it.id }) { task ->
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
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = horizontalGutter,
                    end = horizontalGutter,
                    top = sp.md,
                    bottom = sp.xl
                ),
                verticalArrangement = Arrangement.spacedBy(sp.md)
            ) {
                if (!clipboardCandidateUrl.isNullOrBlank()) {
                    item(key = "clipboard") {
                        ClipboardBannerCard(clipboardCandidateUrl, onAddClipboardUrl, onDismissClipboard)
                    }
                }

                item(key = "hero") {
                    TransferHeroCard(
                        totalSpeedBps = totalSpeed,
                        activeCount = activeTasks.size,
                        queuedCount = queuedCount,
                        doneCount = doneCount,
                        defaultThreads = settings.defaultThreads,
                        speedHistory = speedHistory,
                        storageStats = storageStats
                    )
                }

                item(key = "quick_actions") {
                    QuickActionsSection(actions = quickActions, columns = 4)
                }

                item(key = "active_hdr") {
                    SectionHeaderRow(
                        title = "Active Downloads (${activeTasks.size})",
                        actionLabel = if (activeTasks.isNotEmpty()) "See all" else null,
                        onAction = { onOpenDownloadsFiltered(true) }
                    )
                }

                if (activeTasks.isEmpty() && recentTasks.isEmpty()) {
                    item(key = "empty_dash") {
                        EmptyTransfersCard(onOpenAddUrl = onOpenAddUrl, onOpenBrowser = { onOpenBrowser(false) })
                    }
                } else {
                    items(activeTasks, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            onTogglePauseResume = { onToggleTask(task) },
                            onCancel = { onCancelTask(task) },
                            onInspect = { onInspectTask(task) },
                            onOpenFile = { onOpenCompletedFile(task) },
                            onRefreshExpiredLink = { onRefreshExpiredLink(task) }
                        )
                    }

                    if (recentTasks.isNotEmpty()) {
                        item(key = "recent_hdr") {
                            SectionHeaderRow(
                                title = "Recent Transfers",
                                actionLabel = "All transfers",
                                onAction = { onOpenDownloadsFiltered(false) }
                            )
                        }
                        items(recentTasks, key = { it.id }) { task ->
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
    }
}

@Composable
private fun DashboardTopBar(
    horizontalGutter: androidx.compose.ui.unit.Dp,
    isWifi: Boolean,
    wifiOnlyDefault: Boolean,
    onSearchClick: () -> Unit,
    onVaultShortcut: () -> Unit,
    onAddClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
    val sp = MaterialTheme.voltSpacing

    Surface(color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalGutter, vertical = sp.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(sp.xs),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(sp.badgeBox)
                            .clip(MaterialTheme.shapes.small)
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = cs.primary, modifier = Modifier.size(sp.iconLg))
                    }
                    Column {
                        Text("VoltDM", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface, maxLines = 1)
                        Text(
                            "Multi-Connection Manager",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onSearchClick, modifier = Modifier.size(sp.touchTarget)) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search transfers", tint = cs.onSurface)
                    }
                    IconButton(onClick = onVaultShortcut, modifier = Modifier.size(sp.touchTarget)) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Open Private Vault", tint = cs.onSurfaceVariant)
                    }
                    IconButton(onClick = onAddClick, modifier = Modifier.size(sp.touchTarget)) {
                        Icon(Icons.Rounded.AddLink, contentDescription = "Add download URL", tint = cs.primary)
                    }
                }
            }

            if (wifiOnlyDefault && !isWifi) {
                Surface(color = sem.warningContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = horizontalGutter, vertical = sp.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = sem.warning, modifier = Modifier.size(sp.iconSm))
                        Text(
                            "Wi-Fi-only guard paused transfers until Wi-Fi reconnects",
                            style = MaterialTheme.typography.labelMedium,
                            color = sem.warning
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferHeroCard(
    totalSpeedBps: Long,
    activeCount: Int,
    queuedCount: Int,
    doneCount: Int,
    defaultThreads: Int,
    speedHistory: List<Long>,
    storageStats: StorageStats
) {
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing

    Surface(
        color = cs.surfaceContainer,
        shape = MaterialTheme.shapes.large,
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
                        text = if (activeCount > 0) "Live Throughput" else "Transfer Engine Ready",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.speed(totalSpeedBps),
                        style = VoltNumericStyles.heroMetric,
                        color = if (activeCount > 0) cs.primary else cs.onSurface
                    )
                }

                Surface(
                    color = cs.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "${defaultThreads}x max threads",
                        style = VoltNumericStyles.codeLabel,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = sp.sm, vertical = sp.xs)
                    )
                }
            }

            SpeedSparklineChart(samplesBps = speedHistory)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(sp.xs)
            ) {
                HeroCounterTile("Active", activeCount.toString(), cs.primary, Modifier.weight(1f))
                HeroCounterTile("Queued", queuedCount.toString(), cs.secondary, Modifier.weight(1f))
                HeroCounterTile("Done", doneCount.toString(), cs.onSurface, Modifier.weight(1f))
            }

            if (storageStats.totalBytes > 0L) {
                val usedFraction = ((storageStats.totalBytes - storageStats.freeBytes).toFloat() /
                    storageStats.totalBytes.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Device Storage • ${Formatters.bytes(storageStats.voltUsedBytes)} in VoltDM",
                            style = VoltNumericStyles.inlineMetric,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${Formatters.bytes(storageStats.freeBytes)} free",
                            style = VoltNumericStyles.inlineMetric,
                            color = cs.onSurface
                        )
                    }
                    LinearProgressIndicator(
                        progress = { usedFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sp.progressMedium)
                            .clip(MaterialTheme.shapes.extraSmall),
                        color = cs.secondary,
                        trackColor = cs.surfaceContainerHighest
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroCounterTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = cs.surfaceContainerLow,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = sp.sm, vertical = sp.xs),
            verticalArrangement = Arrangement.spacedBy(sp.xxs)
        ) {
            Text(value, style = VoltNumericStyles.statCounter, color = valueColor, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickActionsSection(
    actions: List<QuickActionSpec>,
    columns: Int
) {
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing

    Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
        Text("Quick Actions", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
        actions.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(sp.xs)
            ) {
                rowItems.forEach { action ->
                    Surface(
                        color = cs.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = sp.huge)
                            .clip(MaterialTheme.shapes.medium)
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = action.label
                            }
                            .clickable(onClick = action.onClick)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = sp.xs, vertical = sp.sm),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(sp.xxs)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(sp.xxl)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(cs.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = null,
                                    tint = cs.primary,
                                    modifier = Modifier.size(sp.iconMd)
                                )
                            }
                            Text(
                                text = if (action.badgeCount > 0) "${action.label} (${action.badgeCount})" else action.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipboardBannerCard(
    url: String,
    onAddClipboardUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = cs.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(sp.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sp.xs)
        ) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = cs.onPrimaryContainer)
            Column(modifier = Modifier.weight(1f)) {
                Text("Clipboard URL detected", style = MaterialTheme.typography.labelLarge, color = cs.onPrimaryContainer)
                Text(url, style = MaterialTheme.typography.bodyMedium, color = cs.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
                onClick = { onAddClipboardUrl(url) },
                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Text("Add")
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(sp.touchTarget)) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss clipboard link", tint = cs.onPrimaryContainer)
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
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
        if (actionLabel != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyTransfersCard(
    onOpenAddUrl: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = cs.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(sp.xl),
            verticalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            Text("No transfers queued", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
            Text(
                "Add a direct HTTP/HTTPS or HLS link, inspect a .torrent or magnet URI, or browse media with the built-in sniffer.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(sp.sm),
                verticalArrangement = Arrangement.spacedBy(sp.xs)
            ) {
                Button(onClick = onOpenAddUrl, modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)) {
                    Text("Add URL")
                }
                OutlinedButton(onClick = onOpenBrowser, modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)) {
                    Text("Open Browser")
                }
            }
        }
    }
}
