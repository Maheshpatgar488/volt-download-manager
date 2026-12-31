package dev.voltdm.app.ui.components

import android.content.ClipboardManager
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.voltdm.app.engine.ProbeResult
import dev.voltdm.app.engine.SegmentedDownloadEngine
import dev.voltdm.app.engine.TorrentParser
import dev.voltdm.app.model.ChunkState
import dev.voltdm.app.model.ChunkStatus
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.model.HlsVariant
import dev.voltdm.app.model.TorrentPreview
import dev.voltdm.app.ui.theme.VoltExtraShapes
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.ui.theme.voltTokens
import dev.voltdm.app.util.Formatters
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Step 3.1: Global Telemetry Header Bar
 * Sticky top bar on bg-canvas with 1px bottom border-subtle, live aggregate speed (tabular-nums),
 * active/queued pill, and quick Pause All / Resume All icon buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalTelemetryHeaderBar(
    title: String,
    aggregateSpeedBps: Long,
    activeCount: Int,
    queuedCount: Int,
    horizontalGutter: Dp,
    hasActiveTransfers: Boolean,
    hasAnyTransfers: Boolean,
    onTogglePauseAll: () -> Unit,
    trailingActions: @Composable () -> Unit = {}
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing

    Surface(color = t.bgCanvas, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalGutter, vertical = sp.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(sp.xs),
                    verticalArrangement = Arrangement.spacedBy(sp.xxs)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = t.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    Surface(
                        color = t.bgElevated,
                        shape = VoltExtraShapes.pill,
                        border = BorderStroke(sp.hairline, t.borderSubtle),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Text(
                            text = "↓ ${Formatters.speed(aggregateSpeedBps)} • $activeCount/$queuedCount",
                            style = VoltNumericStyles.inlineMetric,
                            color = t.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = sp.xs, vertical = sp.xxs)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasAnyTransfers) {
                        IconButton(
                            onClick = onTogglePauseAll,
                            modifier = Modifier.size(sp.touchTarget)
                        ) {
                            Icon(
                                imageVector = if (hasActiveTransfers) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (hasActiveTransfers) "Pause all downloads" else "Resume all downloads",
                                tint = t.textPrimary
                            )
                        }
                    }
                    trailingActions()
                }
            }
            HorizontalDivider(thickness = sp.hairline, color = t.borderSubtle)
        }
    }
}

/**
 * Step 3.4: Filter Chip Strip
 * High-contrast monochrome active pill (text-primary fill + bg-canvas inverted text),
 * leaving accent-primary strictly for primary CTAs.
 */
@Composable
fun MonochromeFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = if (selected) t.textPrimary else t.bgSurface,
        contentColor = if (selected) t.bgCanvas else t.textSecondary,
        shape = VoltExtraShapes.pill,
        border = if (selected) null else BorderStroke(sp.hairline, t.borderSubtle),
        modifier = modifier
            .defaultMinSize(minHeight = sp.touchTarget)
            .clip(VoltExtraShapes.pill)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = sp.md, vertical = sp.xs)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) t.bgCanvas else t.textSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Step 3.2: Solid 5dp flat pill progress bar (zero gradient, zero glow).
 */
@Composable
fun FlatProgressPillBar(
    progress: Float,
    status: DownloadStatus,
    modifier: Modifier = Modifier
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val clamped = progress.coerceIn(0f, 1f)
    val fillColor = when (status) {
        DownloadStatus.ACTIVE, DownloadStatus.PROBING -> t.statusDownloading
        DownloadStatus.COMPLETED -> t.statusComplete
        DownloadStatus.FAILED -> t.statusError
        DownloadStatus.PAUSED, DownloadStatus.QUEUED, DownloadStatus.SCHEDULED -> t.statusPaused
    }
    val trackColor = when (status) {
        DownloadStatus.ACTIVE, DownloadStatus.PROBING -> t.statusDownloadingTrack
        else -> t.bgElevated
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(sp.progressThin)
            .clip(VoltExtraShapes.bar)
            .background(trackColor)
    ) {
        val fillWidth = (size.width * clamped).coerceAtLeast(0f)
        if (fillWidth > 0f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset.Zero,
                size = Size(fillWidth, size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
        }
    }
}

/**
 * Step 3.3: Multi-Thread Segment Visualizer (For Details View)
 * Horizontal row of 8 to 16 discrete rectangular blocks (6px height, 2px gap).
 * Completed/active blocks use status-downloading; pending segments use bg-elevated.
 */
@Composable
fun SegmentedThreadBar(
    chunks: List<ChunkState>,
    fallbackProgress: Float,
    modifier: Modifier = Modifier
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(sp.progressSegment)
    ) {
        val targetSegments = when {
            chunks.isEmpty() -> 12
            chunks.size < 8 -> 8
            chunks.size > 16 -> 16
            else -> chunks.size
        }
        val gapPx = sp.segmentGap.toPx()
        val totalGap = gapPx * (targetSegments - 1)
        val cellW = ((size.width - totalGap) / targetSegments).coerceAtLeast(2f)

        if (chunks.isEmpty()) {
            val litCount = (fallbackProgress.coerceIn(0f, 1f) * targetSegments).roundToInt()
            for (idx in 0 until targetSegments) {
                val x = idx * (cellW + gapPx)
                drawRoundRect(
                    color = if (idx < litCount) t.statusDownloading else t.bgElevated,
                    topLeft = Offset(x, 0f),
                    size = Size(cellW, size.height),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
            return@Canvas
        }

        val groupSize = (chunks.size.toFloat() / targetSegments).coerceAtLeast(1f)
        for (slot in 0 until targetSegments) {
            val startIdx = (slot * groupSize).toInt().coerceIn(0, chunks.lastIndex)
            val endIdx = (((slot + 1) * groupSize).toInt() - 1).coerceIn(startIdx, chunks.lastIndex)
            val slice = chunks.subList(startIdx, endIdx + 1)
            val avgFrac = slice.map { if (it.status == ChunkStatus.DONE) 1f else it.progressFraction }.average().toFloat()
            val hasError = slice.any { it.status == ChunkStatus.ERROR }
            val isLit = slice.any { it.status == ChunkStatus.DONE || it.status == ChunkStatus.ACTIVE } || avgFrac > 0.05f
            val x = slot * (cellW + gapPx)

            drawRoundRect(
                color = t.bgElevated,
                topLeft = Offset(x, 0f),
                size = Size(cellW, size.height),
                cornerRadius = CornerRadius(2f, 2f)
            )
            if (isLit) {
                val color = if (hasError) t.statusError else t.statusDownloading
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, 0f),
                    size = Size((cellW * avgFrac.coerceAtLeast(0.25f)).coerceAtMost(cellW), size.height),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
    }
}

@Composable
fun SpeedSparklineChart(
    samplesBps: List<Long>,
    modifier: Modifier = Modifier
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val primaryColor = t.statusDownloading
    val gridColor = t.borderSubtle

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(sp.chartHeight)
            .clip(MaterialTheme.shapes.small)
            .background(t.bgCanvas)
    ) {
        val w = size.width
        val h = size.height
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        drawLine(
            color = gridColor,
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.5f),
            strokeWidth = 1.5f,
            pathEffect = dash
        )

        if (samplesBps.isEmpty() || samplesBps.all { it <= 0L }) {
            drawLine(
                color = t.statusPaused.copy(alpha = 0.45f),
                start = Offset(0f, h - 6f),
                end = Offset(w, h - 6f),
                strokeWidth = 3f
            )
            return@Canvas
        }

        val padded = if (samplesBps.size == 1) listOf(samplesBps.first(), samplesBps.first()) else samplesBps
        val maxVal = (padded.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        val padY = h * 0.14f
        val usableH = (h - padY * 2f).coerceAtLeast(4f)
        val stepX = w / (padded.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        padded.forEachIndexed { idx, v ->
            val x = idx * stepX
            val ratio = (v.toFloat() / maxVal).coerceIn(0f, 1f)
            val y = (h - padY) - (ratio * usableH)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(path = fillPath, color = primaryColor.copy(alpha = 0.12f))
        drawPath(
            path = linePath,
            color = primaryColor,
            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Derive monochrome uppercase extension badge (MP4, ZIP, APK, ISO, TORRENT, HLS, etc.).
 */
private fun resolveExtensionBadge(task: DownloadTask): String {
    if (task.isTorrent) return "TOR"
    if (task.isHls) return "HLS"
    val ext = task.fileName.substringAfterLast('.', "").uppercase()
    if (ext.isNotBlank() && ext.length <= 4) return ext
    return when {
        task.category.label.equals("Archive", true) -> "ZIP"
        else -> task.category.label.take(3).uppercase()
    }
}

/**
 * Step 3.2: Download Item Card (bg-surface + 1dp border-subtle, 12dp radius)
 * - Row 1: Monochrome extension badge (36x36dp bg-elevated, 11sp bold uppercase) + 1-line truncated filename + action button
 * - Row 2: Solid 5dp pill bar (status-downloading / complete / paused / error)
 * - Row 3: Telemetry footer (tabular-nums): left bytes•% & right speed•ETA
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadTaskCard(
    task: DownloadTask,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onTogglePauseResume: () -> Unit,
    onCancel: () -> Unit,
    onInspect: () -> Unit,
    onOpenFile: () -> Unit,
    onRefreshExpiredLink: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val isActive = task.status == DownloadStatus.ACTIVE || task.status == DownloadStatus.PROBING
    val pct = (task.progressFraction * 100f).toInt().coerceIn(0, 100)
    val badgeText = resolveExtensionBadge(task)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "${task.fileName}, ${task.status.name}, $pct percent"
            }
            .clip(MaterialTheme.shapes.medium)
            .clickable { if (selectionMode) onToggleSelect() else onInspect() },
        color = t.bgSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(sp.hairline, if (selected) t.accentPrimary else t.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(sp.md),
            verticalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            // Row 1: Monochrome badge + 1-line filename + Primary action target
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(sp.sm)
            ) {
                if (selectionMode) {
                    Icon(
                        imageVector = if (selected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (selected) "Selected" else "Not selected",
                        tint = if (selected) t.accentPrimary else t.textSecondary,
                        modifier = Modifier.size(sp.iconLg)
                    )
                }

                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = sp.badgeBox, minHeight = sp.badgeBox)
                        .clip(MaterialTheme.shapes.small)
                        .background(t.bgElevated)
                        .padding(horizontal = sp.xs, vertical = sp.xxs),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        style = VoltNumericStyles.codeLabel,
                        color = t.textPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(sp.xxs)
                ) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        color = t.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (task.isVault) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = if (task.isEncryptedAtRest) "Encrypted in Vault" else "Private Vault item",
                            tint = t.textSecondary,
                            modifier = Modifier.size(sp.iconSm)
                        )
                    }
                }

                if (!selectionMode) {
                    when (task.status) {
                        DownloadStatus.COMPLETED -> {
                            IconButton(
                                onClick = onOpenFile,
                                modifier = Modifier.size(sp.iconActionTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = "Open ${task.fileName}",
                                    tint = t.statusComplete
                                )
                            }
                        }
                        DownloadStatus.FAILED -> {
                            IconButton(
                                onClick = onTogglePauseResume,
                                modifier = Modifier.size(sp.iconActionTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry ${task.fileName}",
                                    tint = t.statusError
                                )
                            }
                        }
                        else -> {
                            IconButton(
                                onClick = onTogglePauseResume,
                                modifier = Modifier.size(sp.iconActionTarget)
                            ) {
                                Icon(
                                    imageVector = if (isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isActive) "Pause ${task.fileName}" else "Resume ${task.fileName}",
                                    tint = if (isActive) t.statusDownloading else t.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Row 2: Solid 5dp pill progress visual
            FlatProgressPillBar(
                progress = task.progressFraction,
                status = task.status
            )

            // Row 3: Telemetry footer (tabular-nums)
            val leftTelemetry = when {
                task.totalBytes > 0L -> "${Formatters.bytes(task.downloadedBytes)} / ${Formatters.bytes(task.totalBytes)} • $pct%"
                task.isHls && task.hlsTotalSegments > 0 -> "Seg ${task.hlsDoneSegments}/${task.hlsTotalSegments} • ${Formatters.bytes(task.downloadedBytes)} • $pct%"
                else -> "${Formatters.bytes(task.downloadedBytes)} • $pct%"
            }

            val rightTelemetry = when (task.status) {
                DownloadStatus.ACTIVE -> {
                    val etaTxt = if (task.etaSeconds > 0L) Formatters.eta(task.etaSeconds) else "--"
                    "${Formatters.speed(task.speedBps)} • $etaTxt"
                }
                DownloadStatus.PROBING -> "Probing..."
                DownloadStatus.QUEUED -> "Queued • ${task.threads}x"
                DownloadStatus.SCHEDULED -> "Scheduled"
                DownloadStatus.PAUSED -> "Paused"
                DownloadStatus.COMPLETED -> if (task.isEncryptedAtRest) "Vault AES-256" else "Complete"
                DownloadStatus.FAILED -> if (task.errorCode > 0) "HTTP ${task.errorCode}" else "Failed"
            }

            val rightColor = when (task.status) {
                DownloadStatus.ACTIVE, DownloadStatus.PROBING -> t.statusDownloading
                DownloadStatus.COMPLETED -> t.statusComplete
                DownloadStatus.FAILED -> t.statusError
                else -> t.textSecondary
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(sp.xxs)
                ) {
                    Text(
                        text = leftTelemetry,
                        style = VoltNumericStyles.inlineMetric,
                        color = t.textSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = rightTelemetry,
                        style = VoltNumericStyles.inlineMetric,
                        color = rightColor,
                        maxLines = 1
                    )
                }

                if (!selectionMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (task.isExpiredAuthError) {
                            TextButton(
                                onClick = onRefreshExpiredLink,
                                modifier = Modifier.defaultMinSize(minHeight = sp.iconActionTarget)
                            ) {
                                Text("Refresh link", color = t.accentPrimary)
                            }
                        }
                        if (task.status != DownloadStatus.COMPLETED) {
                            IconButton(
                                onClick = onCancel,
                                modifier = Modifier.size(sp.iconActionTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel ${task.fileName}",
                                    tint = t.textTertiary,
                                    modifier = Modifier.size(sp.iconSm)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewDownloadSheet(
    initialUrl: String = "",
    initialFileName: String = "",
    initialHeaders: Map<String, String> = emptyMap(),
    defaultThreads: Int = 16,
    defaultWifiOnly: Boolean = false,
    defaultIsVault: Boolean = false,
    freeSpaceBytes: Long = 0L,
    onDismiss: () -> Unit,
    onProbe: suspend (String, Map<String, String>) -> ProbeResult,
    onInspectHls: suspend (String, Map<String, String>) -> List<HlsVariant>,
    onEnqueueTorrent: ((TorrentPreview, Int, Boolean) -> Unit)? = null,
    onStart: (
        url: String,
        fileName: String,
        threads: Int,
        probe: ProbeResult?,
        selectedHlsVariant: String?,
        isVault: Boolean,
        wifiOnly: Boolean,
        scheduled: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onStartConfigured: ((
        url: String,
        fileName: String,
        threads: Int,
        probe: ProbeResult?,
        selectedHlsVariant: String?,
        isVault: Boolean,
        wifiOnly: Boolean,
        scheduled: Boolean,
        startImmediately: Boolean,
        extraHeaders: Map<String, String>,
        speedLimitKbps: Int,
        saveSubfolder: String
    ) -> Unit)? = null
) {
    val t = MaterialTheme.voltTokens
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = t.bgElevated,
        contentColor = t.textPrimary
    ) {
        NewDownloadSheetContent(
            initialUrl = initialUrl,
            initialFileName = initialFileName,
            initialHeaders = initialHeaders,
            defaultThreads = defaultThreads,
            defaultWifiOnly = defaultWifiOnly,
            defaultIsVault = defaultIsVault,
            freeSpaceBytes = freeSpaceBytes,
            onDismiss = onDismiss,
            onProbe = onProbe,
            onInspectHls = onInspectHls,
            onEnqueueTorrent = onEnqueueTorrent,
            onStart = onStart,
            onStartConfigured = onStartConfigured
        )
    }
}

/**
 * Step 4.2: Add Download Bottom Sheet (bg-elevated)
 * - URL / Magnet / .torrent input with Paste & Clear + .torrent file loader
 * - Editable filename, destination folder + live free-space readout, Thread/Connection Slider (1..16 / 32)
 * - Expandable Advanced Options (User-Agent, Referer, Cookie, Basic Auth, Speed Limit, Wi-Fi-Only schedule)
 * - Sticky bottom full-width accent-primary "Start Download" + secondary "Add to Queue" outline CTA.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewDownloadSheetContent(
    initialUrl: String = "",
    initialFileName: String = "",
    initialHeaders: Map<String, String> = emptyMap(),
    defaultThreads: Int = 16,
    defaultWifiOnly: Boolean = false,
    defaultIsVault: Boolean = false,
    freeSpaceBytes: Long = 0L,
    onDismiss: () -> Unit,
    onProbe: suspend (String, Map<String, String>) -> ProbeResult,
    onInspectHls: suspend (String, Map<String, String>) -> List<HlsVariant>,
    onEnqueueTorrent: ((TorrentPreview, Int, Boolean) -> Unit)? = null,
    onStart: (
        url: String,
        fileName: String,
        threads: Int,
        probe: ProbeResult?,
        selectedHlsVariant: String?,
        isVault: Boolean,
        wifiOnly: Boolean,
        scheduled: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onStartConfigured: ((
        url: String,
        fileName: String,
        threads: Int,
        probe: ProbeResult?,
        selectedHlsVariant: String?,
        isVault: Boolean,
        wifiOnly: Boolean,
        scheduled: Boolean,
        startImmediately: Boolean,
        extraHeaders: Map<String, String>,
        speedLimitKbps: Int,
        saveSubfolder: String
    ) -> Unit)? = null
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var fileName by remember(initialUrl, initialFileName) { mutableStateOf(initialFileName) }
    var saveSubfolder by remember { mutableStateOf(if (defaultIsVault) "Private Vault" else "Downloads/VoltDM") }
    var threads by remember { mutableStateOf(defaultThreads.coerceIn(1, 16)) }
    var isVault by remember { mutableStateOf(defaultIsVault) }
    var wifiOnly by remember { mutableStateOf(defaultWifiOnly) }
    var scheduled by remember { mutableStateOf(false) }
    var advancedExpanded by remember { mutableStateOf(false) }

    var headerUa by remember(initialUrl, initialHeaders) { mutableStateOf(initialHeaders["User-Agent"] ?: "") }
    var headerReferer by remember(initialUrl, initialHeaders) { mutableStateOf(initialHeaders["Referer"] ?: "") }
    var headerCookie by remember(initialUrl, initialHeaders) { mutableStateOf(initialHeaders["Cookie"] ?: "") }
    var authUser by remember { mutableStateOf("") }
    var authPass by remember { mutableStateOf("") }
    var speedCapEnabled by remember { mutableStateOf(false) }
    var speedCapKbps by remember { mutableStateOf(2048) }

    var probing by remember { mutableStateOf(false) }
    var probeResult by remember { mutableStateOf<ProbeResult?>(null) }
    var hlsVariants by remember { mutableStateOf<List<HlsVariant>>(emptyList()) }
    var selectedVariant by remember { mutableStateOf<String?>(null) }
    var torrentPreview by remember { mutableStateOf<TorrentPreview?>(null) }
    var probeError by remember { mutableStateOf<String?>(null) }

    val torrentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Empty .torrent file")
                TorrentParser.parseTorrentBytes(bytes)
            }.onSuccess { tp ->
                torrentPreview = tp
                url = tp.magnetUri
                if (fileName.isBlank()) fileName = tp.name
                probeError = null
            }.onFailure {
                probeError = it.message ?: "Failed to read .torrent file"
            }
        }
    }

    LaunchedEffect(initialUrl) {
        if (initialUrl.startsWith("http", ignoreCase = true) && fileName.isBlank()) {
            fileName = SegmentedDownloadEngine.inferFileName(initialUrl, null, null)
        } else if (initialUrl.startsWith("magnet:", true)) {
            TorrentParser.parseMagnet(initialUrl)?.let { tp ->
                torrentPreview = tp
                if (fileName.isBlank()) fileName = tp.name
            }
        }
    }

    val trimmedUrl = url.trim()
    val isMagnet = trimmedUrl.startsWith("magnet:?", true)
    val isHttp = trimmedUrl.startsWith("http://", true) || trimmedUrl.startsWith("https://", true)
    val urlValid = isHttp || (isMagnet && TorrentParser.parseMagnet(trimmedUrl) != null)

    fun buildHeadersMap(): Map<String, String> = LinkedHashMap<String, String>(initialHeaders).apply {
        if (headerUa.isNotBlank()) put("User-Agent", headerUa.trim())
        if (headerReferer.isNotBlank()) put("Referer", headerReferer.trim())
        if (headerCookie.isNotBlank()) put("Cookie", headerCookie.trim())
        if (authUser.isNotBlank() || authPass.isNotBlank()) {
            val raw = "${authUser.trim()}:$authPass".toByteArray(Charsets.UTF_8)
            val encoded = Base64.encodeToString(raw, Base64.NO_WRAP)
            put("Authorization", "Basic $encoded")
        }
    }

    fun dispatchDownload(startImmediately: Boolean) {
        if (isMagnet || torrentPreview != null) {
            val tp = torrentPreview ?: TorrentParser.parseMagnet(trimmedUrl)
            if (tp != null && onEnqueueTorrent != null) {
                onEnqueueTorrent(tp, threads, isVault)
                return
            }
        }
        val targetUrl = selectedVariant ?: probeResult?.finalUrl ?: trimmedUrl
        val resolvedName = fileName.ifBlank {
            probeResult?.fileName ?: SegmentedDownloadEngine.inferFileName(targetUrl, null, null)
        }
        val headersMap = buildHeadersMap()
        val cap = if (speedCapEnabled) speedCapKbps else 0
        if (onStartConfigured != null) {
            onStartConfigured(
                targetUrl,
                resolvedName,
                threads,
                probeResult,
                selectedVariant,
                isVault,
                wifiOnly,
                scheduled,
                startImmediately,
                headersMap,
                cap,
                saveSubfolder
            )
        } else {
            onStart(
                targetUrl,
                resolvedName,
                threads,
                probeResult,
                selectedVariant,
                isVault,
                wifiOnly,
                scheduled || !startImmediately
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = sp.lg)
            .padding(bottom = sp.lg),
        verticalArrangement = Arrangement.spacedBy(sp.md)
    ) {
        // Sheet Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Add Download", style = MaterialTheme.typography.titleLarge, color = t.textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { torrentPicker.launch(arrayOf("application/x-bittorrent", "*/*")) },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text(".torrent", color = t.textSecondary)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(sp.touchTarget)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close add download dialog", tint = t.textSecondary)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            OutlinedTextField(
                value = url,
                onValueChange = {
                    url = it
                    probeResult = null
                    probeError = null
                    torrentPreview = if (it.trim().startsWith("magnet:?", true)) TorrentParser.parseMagnet(it.trim()) else null
                },
                label = { Text("URL, Magnet, or .torrent") },
                placeholder = { Text("https://example.com/file.zip or magnet:?xt=...") },
                singleLine = true,
                isError = url.isNotBlank() && !urlValid,
                supportingText = if (url.isNotBlank() && !urlValid) {
                    { Text("Enter a valid http://, https://, or magnet:? URI") }
                } else null,
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(ClipboardManager::class.java)
                                val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                                if (clip.isNotBlank()) {
                                    url = clip
                                    probeError = null
                                }
                            },
                            modifier = Modifier.size(sp.iconActionTarget)
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste URL", tint = t.textSecondary)
                        }
                        if (url.isNotEmpty()) {
                            IconButton(
                                onClick = { url = ""; probeResult = null; torrentPreview = null; probeError = null },
                                modifier = Modifier.size(sp.iconActionTarget)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear URL", tint = t.textSecondary)
                            }
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("File name") },
                placeholder = { Text("Auto-detected after probe") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Destination Folder & Live Free Space Readout
            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Save folder", style = MaterialTheme.typography.labelLarge, color = t.textPrimary)
                        if (freeSpaceBytes > 0L) {
                            Text(
                                "${Formatters.bytes(freeSpaceBytes)} free",
                                style = VoltNumericStyles.inlineMetric,
                                color = t.statusComplete
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        listOf("Downloads/VoltDM", "Movies/VoltDM", "Archives", "Private Vault").forEach { folder ->
                            val selectedFolder = saveSubfolder == folder
                            MonochromeFilterPill(
                                label = folder,
                                selected = selectedFolder,
                                onClick = {
                                    saveSubfolder = folder
                                    isVault = (folder == "Private Vault")
                                }
                            )
                        }
                    }
                }
            }

            // Probe HTTP link row
            if (isHttp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(sp.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = {
                            probing = true
                            probeError = null
                            val hdr = buildHeadersMap()
                            scope.launch {
                                runCatching { onProbe(trimmedUrl, hdr) }
                                    .onSuccess { pr ->
                                        probeResult = pr
                                        if (fileName.isBlank() || fileName.startsWith("download_")) {
                                            fileName = pr.fileName
                                        }
                                        if (pr.isHls) {
                                            val variants = onInspectHls(pr.finalUrl, hdr)
                                            hlsVariants = variants
                                            selectedVariant = variants.firstOrNull()?.url
                                        } else {
                                            hlsVariants = emptyList()
                                            selectedVariant = null
                                        }
                                    }
                                    .onFailure { probeError = it.message ?: "Could not inspect link" }
                                probing = false
                            }
                        },
                        enabled = !probing && urlValid,
                        modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                    ) {
                        Text(if (probing) "Inspecting..." else "Inspect URL")
                    }

                    probeResult?.let { pr ->
                        val summary = if (pr.isHls) "HLS stream" else if (pr.supportsRange) "${Formatters.bytes(pr.totalBytes)} • Range OK" else Formatters.bytes(pr.totalBytes)
                        Text(
                            text = summary,
                            style = VoltNumericStyles.inlineMetric,
                            color = if (pr.supportsRange || pr.isHls) t.statusComplete else t.statusWarning,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            torrentPreview?.let { tp ->
                Surface(
                    color = t.bgSurface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(sp.hairline, t.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
                        Text(tp.name, style = MaterialTheme.typography.titleMedium, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "InfoHash ${tp.infoHashHex.take(16)}… • ${tp.files.size} file(s) • ${tp.trackers.size} trackers",
                            style = VoltNumericStyles.inlineMetric,
                            color = t.textSecondary
                        )
                    }
                }
            }

            probeError?.let { err ->
                Text(err, style = MaterialTheme.typography.bodyMedium, color = t.statusError)
            }

            if (hlsVariants.isNotEmpty()) {
                Text("Stream quality", style = MaterialTheme.typography.labelLarge, color = t.textSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(sp.xs)
                ) {
                    hlsVariants.forEach { variant ->
                        FilterChip(
                            selected = selectedVariant == variant.url,
                            onClick = { selectedVariant = variant.url },
                            label = { Text("${variant.resolution} (${variant.bandwidthKbps}k)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = t.textPrimary,
                                selectedLabelColor = t.bgCanvas
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        )
                    }
                }
            }

            // Thread / Connection Slider (1 to 16 threads)
            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Connections / Threads", style = MaterialTheme.typography.labelLarge, color = t.textPrimary)
                        Text("${threads}x threads", style = VoltNumericStyles.statCounter, color = t.statusDownloading)
                    }
                    Slider(
                        value = threads.toFloat(),
                        onValueChange = { threads = it.roundToInt().coerceIn(1, 16) },
                        valueRange = 1f..16f,
                        steps = 0,
                        colors = SliderDefaults.colors(
                            thumbColor = t.accentPrimary,
                            activeTrackColor = t.accentPrimary,
                            inactiveTrackColor = t.bgElevated
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf(1, 4, 8, 12, 16).forEach { mark ->
                            Text("${mark}x", style = VoltNumericStyles.inlineMetric, color = t.textTertiary)
                        }
                    }
                }
            }

            // Expandable Advanced Options
            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = sp.touchTarget)
                            .clickable { advancedExpanded = !advancedExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Advanced Options", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                        Icon(
                            imageVector = if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle advanced options",
                            tint = t.textSecondary
                        )
                    }

                    AnimatedVisibility(visible = advancedExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                            OutlinedTextField(
                                value = headerUa,
                                onValueChange = { headerUa = it },
                                label = { Text("Custom User-Agent") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = headerReferer,
                                onValueChange = { headerReferer = it },
                                label = { Text("Referer URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = headerCookie,
                                onValueChange = { headerCookie = it },
                                label = { Text("Cookie header") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(sp.xs)
                            ) {
                                OutlinedTextField(
                                    value = authUser,
                                    onValueChange = { authUser = it },
                                    label = { Text("Basic Auth User") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = authPass,
                                    onValueChange = { authPass = it },
                                    label = { Text("Password") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ToggleRow(
                                icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = t.statusWarning) },
                                title = "Save inside Private Vault",
                                subtitle = "Encrypts with Keystore AES-256-GCM",
                                checked = isVault,
                                onCheckedChange = { isVault = it }
                            )
                            ToggleRow(
                                icon = { Icon(Icons.Rounded.Wifi, contentDescription = null, tint = t.statusDownloading) },
                                title = "Wi-Fi only guard",
                                subtitle = "Pause automatically on metered/cellular data",
                                checked = wifiOnly,
                                onCheckedChange = { wifiOnly = it }
                            )
                            ToggleRow(
                                icon = { Icon(Icons.Rounded.Schedule, contentDescription = null, tint = t.textSecondary) },
                                title = "Overnight schedule window",
                                subtitle = "Wait until configured schedule hours",
                                checked = scheduled,
                                onCheckedChange = { scheduled = it }
                            )
                            ToggleRow(
                                icon = { Icon(Icons.Rounded.Download, contentDescription = null, tint = t.textSecondary) },
                                title = "Speed limit cap (2 MB/s)",
                                subtitle = "Throttle this transfer below global cap",
                                checked = speedCapEnabled,
                                onCheckedChange = { speedCapEnabled = it }
                            )
                        }
                    }
                }
            }
        }

        // Sticky Bottom Primary & Secondary Actions
        Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
            Button(
                onClick = { dispatchDownload(startImmediately = !scheduled) },
                enabled = urlValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = t.accentPrimary,
                    contentColor = t.accentOnPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(sp.iconMd))
                Spacer(Modifier.width(sp.xs))
                Text(if (scheduled) "Schedule Download" else "Start Download")
            }
            OutlinedButton(
                onClick = { dispatchDownload(startImmediately = false) },
                enabled = urlValid,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Text("Add to Queue", color = t.textPrimary)
            }
        }
    }
}

@Composable
private fun ToggleRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = sp.touchTarget)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = sp.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sp.sm)
    ) {
        icon()
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
