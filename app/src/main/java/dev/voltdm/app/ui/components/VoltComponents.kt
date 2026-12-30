package dev.voltdm.app.ui.components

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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import dev.voltdm.app.engine.ProbeResult
import dev.voltdm.app.engine.SegmentedDownloadEngine
import dev.voltdm.app.model.ChunkState
import dev.voltdm.app.model.ChunkStatus
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.model.HlsVariant
import dev.voltdm.app.ui.theme.VoltExtraShapes
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSemantics
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.util.Formatters
import kotlinx.coroutines.launch

@Composable
fun SegmentedThreadBar(
    chunks: List<ChunkState>,
    fallbackProgress: Float,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
    val sp = MaterialTheme.voltSpacing

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(sp.progressSegment)
            .clip(VoltExtraShapes.bar)
            .background(cs.surfaceContainerHighest)
    ) {
        if (chunks.isEmpty()) {
            val fillWidth = (size.width * fallbackProgress.coerceIn(0f, 1f)).coerceAtLeast(0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = cs.primary,
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            return@Canvas
        }

        val count = chunks.size.coerceAtLeast(1)
        val gap = if (count > 20) 2f else 4f
        val totalGap = gap * (count - 1).coerceAtLeast(0)
        val cellW = ((size.width - totalGap) / count).coerceAtLeast(2f)

        chunks.forEachIndexed { idx, chunk ->
            val x = idx * (cellW + gap)
            drawRoundRect(
                color = cs.surfaceContainerHigh,
                topLeft = Offset(x, 0f),
                size = Size(cellW, size.height),
                cornerRadius = CornerRadius(3f, 3f)
            )
            val fillFrac = when (chunk.status) {
                ChunkStatus.DONE -> 1f
                else -> chunk.progressFraction
            }
            if (fillFrac > 0f) {
                val color = when (chunk.status) {
                    ChunkStatus.DONE -> sem.success
                    ChunkStatus.ACTIVE -> cs.primary
                    ChunkStatus.ERROR -> sem.danger
                    ChunkStatus.IDLE -> cs.primary.copy(alpha = 0.55f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, 0f),
                    size = Size(cellW * fillFrac, size.height),
                    cornerRadius = CornerRadius(3f, 3f)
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
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing
    val primaryColor = cs.primary
    val secondaryColor = cs.secondary
    val gridColor = cs.outlineVariant

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(sp.chartHeight)
            .clip(MaterialTheme.shapes.small)
            .background(cs.surfaceContainerLow)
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
                color = secondaryColor.copy(alpha = 0.45f),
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

        drawPath(
            path = fillPath,
            color = primaryColor.copy(alpha = 0.16f)
        )
        drawPath(
            path = linePath,
            color = primaryColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round)
        )
    }
}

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
    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
    val sp = MaterialTheme.voltSpacing
    val isActive = task.status == DownloadStatus.ACTIVE || task.status == DownloadStatus.PROBING
    val pct = (task.progressFraction * 100f).toInt().coerceIn(0, 100)

    val cardColor = when {
        selected -> cs.primaryContainer.copy(alpha = 0.45f)
        isActive -> cs.surfaceContainer
        else -> cs.surfaceContainerLowest
    }

    val statusTint = when (task.status) {
        DownloadStatus.ACTIVE, DownloadStatus.PROBING -> cs.primary
        DownloadStatus.COMPLETED -> sem.success
        DownloadStatus.PAUSED -> sem.warning
        DownloadStatus.FAILED -> sem.danger
        DownloadStatus.QUEUED, DownloadStatus.SCHEDULED -> cs.onSurfaceVariant
    }

    val badgeText = when {
        task.isHls -> "HLS"
        task.isTorrent -> "MAG"
        else -> task.category.label.take(3).uppercase()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "${task.fileName}, ${task.status.name}, $pct percent"
            }
            .clip(MaterialTheme.shapes.medium)
            .clickable { if (selectionMode) onToggleSelect() else onInspect() },
        color = cardColor,
        shape = MaterialTheme.shapes.medium,
        border = if (selected) BorderStroke(sp.hairline, cs.primary) else null
    ) {
        Column(
            modifier = Modifier.padding(sp.md),
            verticalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(sp.sm)
            ) {
                if (selectionMode) {
                    Icon(
                        imageVector = if (selected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (selected) "Selected" else "Not selected",
                        tint = if (selected) cs.primary else cs.onSurfaceVariant,
                        modifier = Modifier.size(sp.iconLg)
                    )
                }

                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = sp.badgeBox, minHeight = sp.badgeBox)
                        .clip(MaterialTheme.shapes.small)
                        .background(if (isActive) cs.primaryContainer else cs.surfaceContainerHigh)
                        .padding(horizontal = sp.xs, vertical = sp.xxs),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        style = VoltNumericStyles.codeLabel,
                        color = if (isActive) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(sp.xxs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        Text(
                            text = task.fileName,
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (task.isVault) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = if (task.isEncryptedAtRest) "Encrypted in Vault" else "Private Vault item",
                                tint = if (task.isEncryptedAtRest) sem.success else sem.warning,
                                modifier = Modifier.size(sp.iconSm)
                            )
                        }
                    }

                    val sizeLine = when {
                        task.totalBytes > 0L -> "${Formatters.bytes(task.downloadedBytes)} / ${Formatters.bytes(task.totalBytes)}"
                        task.isHls && task.hlsTotalSegments > 0 -> "Seg ${task.hlsDoneSegments}/${task.hlsTotalSegments} • ${Formatters.bytes(task.downloadedBytes)}"
                        else -> Formatters.bytes(task.downloadedBytes)
                    }

                    val rightMetric = when (task.status) {
                        DownloadStatus.ACTIVE -> "${Formatters.speed(task.speedBps)} • ${task.activeWorkers.coerceAtLeast(1)}x"
                        DownloadStatus.PROBING -> "Probing..."
                        DownloadStatus.QUEUED -> "Queued"
                        DownloadStatus.SCHEDULED -> "Scheduled"
                        DownloadStatus.PAUSED -> "Paused ($pct%)"
                        DownloadStatus.COMPLETED -> if (task.isTorrent) "Metadata" else "Done"
                        DownloadStatus.FAILED -> if (task.errorCode > 0) "HTTP ${task.errorCode}" else "Failed"
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(sp.xxs)
                    ) {
                        Text(
                            text = sizeLine,
                            style = VoltNumericStyles.inlineMetric,
                            color = cs.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = rightMetric,
                            style = VoltNumericStyles.inlineMetric,
                            color = statusTint,
                            maxLines = 1
                        )
                    }
                }

                if (!selectionMode) {
                    when (task.status) {
                        DownloadStatus.COMPLETED -> {
                            IconButton(
                                onClick = onOpenFile,
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = "Open ${task.fileName}",
                                    tint = sem.success
                                )
                            }
                        }
                        DownloadStatus.FAILED -> {
                            IconButton(
                                onClick = onTogglePauseResume,
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry ${task.fileName}",
                                    tint = cs.primary
                                )
                            }
                        }
                        else -> {
                            IconButton(
                                onClick = onTogglePauseResume,
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(
                                    imageVector = if (isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isActive) "Pause ${task.fileName}" else "Resume ${task.fileName}",
                                    tint = if (isActive) sem.warning else cs.primary
                                )
                            }
                        }
                    }
                }
            }

            if (task.status != DownloadStatus.COMPLETED) {
                SegmentedThreadBar(
                    chunks = task.chunks,
                    fallbackProgress = task.progressFraction
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val footerText = when {
                    task.status == DownloadStatus.ACTIVE && task.etaSeconds > 0L ->
                        "ETA ${Formatters.eta(task.etaSeconds)} • $pct%"
                    task.status == DownloadStatus.ACTIVE -> "$pct% transferring"
                    task.status == DownloadStatus.FAILED ->
                        task.errorMessage ?: "Transfer interrupted"
                    task.status == DownloadStatus.COMPLETED && task.isEncryptedAtRest ->
                        "AES-256-GCM Sealed • Tap for details"
                    task.wifiOnly -> "Wi-Fi guard enabled"
                    else -> "${task.threads}x connections configured"
                }

                Text(
                    text = footerText,
                    style = VoltNumericStyles.inlineMetric,
                    color = if (task.status == DownloadStatus.FAILED) sem.danger else cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (!selectionMode) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(sp.xxs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (task.isExpiredAuthError) {
                            TextButton(
                                onClick = onRefreshExpiredLink,
                                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                            ) {
                                Text("Refresh link")
                            }
                        }
                        if (task.status != DownloadStatus.COMPLETED) {
                            IconButton(
                                onClick = onCancel,
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel ${task.fileName}",
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(sp.iconMd)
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
    onDismiss: () -> Unit,
    onProbe: suspend (String, Map<String, String>) -> ProbeResult,
    onInspectHls: suspend (String, Map<String, String>) -> List<HlsVariant>,
    onStart: (
        url: String,
        fileName: String,
        threads: Int,
        probe: ProbeResult?,
        selectedHlsVariant: String?,
        isVault: Boolean,
        wifiOnly: Boolean,
        scheduled: Boolean
    ) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surfaceContainerLow,
        contentColor = cs.onSurface
    ) {
        NewDownloadSheetContent(
            initialUrl = initialUrl,
            initialFileName = initialFileName,
            initialHeaders = initialHeaders,
            defaultThreads = defaultThreads,
            defaultWifiOnly = defaultWifiOnly,
            defaultIsVault = defaultIsVault,
            onDismiss = onDismiss,
            onProbe = onProbe,
            onInspectHls = onInspectHls,
            onStart = onStart
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewDownloadSheetContent(
    initialUrl: String = "",
    initialFileName: String = "",
    initialHeaders: Map<String, String> = emptyMap(),
    defaultThreads: Int = 16,
    defaultWifiOnly: Boolean = false,
    defaultIsVault: Boolean = false,
    onDismiss: () -> Unit,
    onProbe: suspend (String, Map<String, String>) -> ProbeResult,
    onInspectHls: suspend (String, Map<String, String>) -> List<HlsVariant>,
    onStart: (
        url: String,
        fileName: String,
        threads: Int,
        probe: ProbeResult?,
        selectedHlsVariant: String?,
        isVault: Boolean,
        wifiOnly: Boolean,
        scheduled: Boolean
    ) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
    val sp = MaterialTheme.voltSpacing
    val scope = rememberCoroutineScope()

    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var fileName by remember(initialFileName) { mutableStateOf(initialFileName) }
    var threads by remember { mutableStateOf(defaultThreads.coerceIn(1, 32)) }
    var isVault by remember { mutableStateOf(defaultIsVault) }
    var wifiOnly by remember { mutableStateOf(defaultWifiOnly) }
    var scheduled by remember { mutableStateOf(false) }

    var probing by remember { mutableStateOf(false) }
    var probeResult by remember { mutableStateOf<ProbeResult?>(null) }
    var hlsVariants by remember { mutableStateOf<List<HlsVariant>>(emptyList()) }
    var selectedVariant by remember { mutableStateOf<String?>(null) }
    var probeError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialUrl) {
        if (initialUrl.startsWith("http", ignoreCase = true) && fileName.isBlank()) {
            fileName = SegmentedDownloadEngine.inferFileName(initialUrl, null, null)
        }
    }

    val urlValid = url.trim().startsWith("http://", true) || url.trim().startsWith("https://", true)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sp.lg)
            .padding(bottom = sp.xl),
        verticalArrangement = Arrangement.spacedBy(sp.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = cs.primary)
                Text("Add Download", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(sp.touchTarget)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close add download dialog", tint = cs.onSurfaceVariant)
            }
        }

        OutlinedTextField(
            value = url,
            onValueChange = {
                url = it
                probeResult = null
                probeError = null
            },
            label = { Text("Direct URL or HLS (.m3u8)") },
            placeholder = { Text("https://example.com/archive.zip") },
            singleLine = true,
            isError = url.isNotBlank() && !urlValid,
            supportingText = if (url.isNotBlank() && !urlValid) {
                { Text("Enter a valid http:// or https:// URL") }
            } else null,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(sp.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = {
                    val trimmed = url.trim()
                    if (!urlValid) {
                        probeError = "Enter an HTTP or HTTPS URL first"
                        return@FilledTonalButton
                    }
                    probing = true
                    probeError = null
                    scope.launch {
                        runCatching { onProbe(trimmed, initialHeaders) }
                            .onSuccess { pr ->
                                probeResult = pr
                                if (fileName.isBlank() || fileName.startsWith("download_")) {
                                    fileName = pr.fileName
                                }
                                if (pr.isHls) {
                                    val variants = onInspectHls(pr.finalUrl, initialHeaders)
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
                    color = if (pr.supportsRange || pr.isHls) sem.success else sem.warning,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        probeError?.let { err ->
            Text(err, style = MaterialTheme.typography.bodyMedium, color = sem.danger)
        }

        if (hlsVariants.isNotEmpty()) {
            Text("Stream quality", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(sp.xs)
            ) {
                hlsVariants.forEach { variant ->
                    FilterChip(
                        selected = selectedVariant == variant.url,
                        onClick = { selectedVariant = variant.url },
                        label = { Text("${variant.resolution} (${variant.bandwidthKbps}k)") },
                        modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Connections", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                Text("${threads}x sockets", style = VoltNumericStyles.statCounter, color = cs.primary)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(sp.xs),
                verticalArrangement = Arrangement.spacedBy(sp.xs)
            ) {
                listOf(4, 8, 16, 32).forEach { count ->
                    FilterChip(
                        selected = threads == count,
                        onClick = { threads = count },
                        label = { Text("${count}x") },
                        modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                    )
                }
            }
        }

        Surface(
            color = cs.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(sp.md),
                verticalArrangement = Arrangement.spacedBy(sp.xs)
            ) {
                ToggleRow(
                    icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = sem.warning) },
                    title = "Save inside Private Vault",
                    subtitle = "Encrypts with Keystore AES-256-GCM",
                    checked = isVault,
                    onCheckedChange = { isVault = it }
                )
                ToggleRow(
                    icon = { Icon(Icons.Rounded.Wifi, contentDescription = null, tint = cs.primary) },
                    title = "Wi-Fi only guard",
                    subtitle = "Pause automatically on cellular data",
                    checked = wifiOnly,
                    onCheckedChange = { wifiOnly = it }
                )
                ToggleRow(
                    icon = { Icon(Icons.Rounded.Schedule, contentDescription = null, tint = cs.secondary) },
                    title = "Queue for schedule window",
                    subtitle = "Wait for scheduled overnight window",
                    checked = scheduled,
                    onCheckedChange = { scheduled = it }
                )
            }
        }

        Button(
            onClick = {
                val targetUrl = selectedVariant ?: probeResult?.finalUrl ?: url.trim()
                val resolvedName = fileName.ifBlank {
                    probeResult?.fileName ?: SegmentedDownloadEngine.inferFileName(targetUrl, null, null)
                }
                onStart(
                    targetUrl,
                    resolvedName,
                    threads,
                    probeResult,
                    selectedVariant,
                    isVault,
                    wifiOnly,
                    scheduled
                )
            },
            enabled = urlValid,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = sp.touchTarget)
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(sp.iconMd))
            Spacer(Modifier.width(sp.xs))
            Text(if (scheduled) "Schedule Download" else "Start Download")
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
    val cs = MaterialTheme.colorScheme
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
            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
