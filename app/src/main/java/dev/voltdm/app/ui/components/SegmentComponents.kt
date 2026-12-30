package dev.voltdm.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.voltdm.app.engine.ProbeResult
import dev.voltdm.app.engine.SegmentedDownloadEngine
import dev.voltdm.app.model.ChunkState
import dev.voltdm.app.model.ChunkStatus
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.model.HlsVariant
import dev.voltdm.app.ui.theme.LocalVoltPalette
import dev.voltdm.app.util.Formatters
import kotlinx.coroutines.launch

/**
 * Real-time visual map of all 1..32 concurrent segments.
 */
@Composable
fun SegmentedThreadBar(
    chunks: List<ChunkState>,
    fallbackProgress: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val p = LocalVoltPalette.current
    val pulseTransition = rememberInfiniteTransition(label = "chunkPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(p.surfaceElevated)
    ) {
        if (chunks.isEmpty()) {
            val w = size.width * fallbackProgress.coerceIn(0f, 1f)
            if (w > 0f) {
                drawRoundRect(
                    color = if (isActive) p.accent else p.success,
                    topLeft = Offset.Zero,
                    size = Size(w, size.height),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            return@Canvas
        }

        val count = chunks.size
        val gap = if (count > 16) 2f else 3f
        val totalGap = gap * (count - 1).coerceAtLeast(0)
        val cellW = ((size.width - totalGap) / count).coerceAtLeast(2f)

        chunks.forEachIndexed { idx, chunk ->
            val x = idx * (cellW + gap)
            drawRoundRect(
                color = p.border.copy(alpha = 0.55f),
                topLeft = Offset(x, 0f),
                size = Size(cellW, size.height),
                cornerRadius = CornerRadius(3f, 3f)
            )
            val fillFrac = chunk.progressFraction
            if (fillFrac > 0f) {
                val color = when (chunk.status) {
                    ChunkStatus.DONE -> p.accent
                    ChunkStatus.ACTIVE -> p.accentText.copy(alpha = if (isActive) pulseAlpha else 0.9f)
                    ChunkStatus.ERROR -> p.danger
                    ChunkStatus.IDLE -> p.accent.copy(alpha = 0.65f)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadTaskCard(
    task: DownloadTask,
    onTogglePauseResume: () -> Unit,
    onInspect: () -> Unit,
    onOpenFile: () -> Unit,
    onRefreshExpiredLink: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalVoltPalette.current
    val isActive = task.status == DownloadStatus.ACTIVE || task.status == DownloadStatus.PROBING
    val pct = (task.progressFraction * 100f).toInt().coerceIn(0, 100)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = 1.dp,
                color = if (isActive) p.accent.copy(alpha = 0.45f) else p.border,
                shape = RoundedCornerShape(14.dp)
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "${task.fileName}, ${task.status.name}, $pct percent"
            }
            .clickable(onClick = onInspect),
        color = p.surface
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.surfaceElevated)
                        .border(1.dp, p.border, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val badge = if (task.isHls) "HLS" else task.category.label.take(3).uppercase()
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) p.accentText else p.textMuted
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = task.fileName,
                            style = MaterialTheme.typography.titleMedium,
                            color = p.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (task.isVault) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Stored in private vault",
                                tint = p.warning,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    val sizeLine = if (task.totalBytes > 0L) {
                        "${Formatters.bytes(task.downloadedBytes)} / ${Formatters.bytes(task.totalBytes)}"
                    } else if (task.isHls && task.hlsTotalSegments > 0) {
                        "Seg ${task.hlsDoneSegments}/${task.hlsTotalSegments} • ${Formatters.bytes(task.downloadedBytes)}"
                    } else {
                        Formatters.bytes(task.downloadedBytes)
                    }

                    val rightMetric = when (task.status) {
                        DownloadStatus.ACTIVE -> "${Formatters.speed(task.speedBps)} • ${task.activeWorkers.coerceAtLeast(1)}x"
                        DownloadStatus.PROBING -> "Probing..."
                        DownloadStatus.COMPLETED -> "Done"
                        DownloadStatus.PAUSED -> "Paused • $pct%"
                        DownloadStatus.QUEUED -> "Queued"
                        DownloadStatus.SCHEDULED -> "Scheduled"
                        DownloadStatus.FAILED -> if (task.isExpiredAuthError) "Link Expired" else "Failed"
                    }

                    // FlowRow adapts gracefully on 320dp narrow phones & 1.5x font scale
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = sizeLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = p.textMuted
                        )
                        Text(
                            text = rightMetric,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = when (task.status) {
                                DownloadStatus.ACTIVE -> p.accentText
                                DownloadStatus.COMPLETED -> p.success
                                DownloadStatus.FAILED -> p.danger
                                DownloadStatus.SCHEDULED -> p.warning
                                else -> p.textMuted
                            }
                        )
                    }
                }

                when {
                    task.status == DownloadStatus.COMPLETED -> {
                        IconButton(
                            onClick = onOpenFile,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(p.surfaceElevated)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = "Open ${task.fileName}", tint = p.success)
                        }
                    }
                    task.isExpiredAuthError -> {
                        IconButton(
                            onClick = onRefreshExpiredLink,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(p.warning.copy(alpha = 0.16f))
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh expired link for ${task.fileName}", tint = p.warning)
                        }
                    }
                    else -> {
                        IconButton(
                            onClick = onTogglePauseResume,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (isActive) p.accent.copy(alpha = 0.15f) else p.surfaceElevated)
                        ) {
                            Icon(
                                imageVector = if (isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isActive) "Pause ${task.fileName}" else "Resume ${task.fileName}",
                                tint = if (isActive) p.accentText else p.text
                            )
                        }
                    }
                }
            }

            if (task.status != DownloadStatus.COMPLETED) {
                SegmentedThreadBar(
                    chunks = task.chunks,
                    fallbackProgress = task.progressFraction,
                    isActive = isActive
                )
            }

            AnimatedVisibility(visible = task.status == DownloadStatus.FAILED && !task.errorMessage.isNullOrBlank()) {
                Text(
                    text = task.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = p.danger,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewDownloadSheet(
    initialUrl: String,
    initialFileName: String = "",
    initialHeaders: Map<String, String> = emptyMap(),
    pageUrl: String? = null,
    defaultThreads: Int,
    defaultWifiOnly: Boolean,
    onProbe: suspend (String, Map<String, String>) -> ProbeResult,
    onInspectHls: suspend (String, Map<String, String>) -> List<HlsVariant>,
    onConfirm: (
        url: String,
        fileName: String,
        threads: Int,
        totalBytes: Long,
        supportsRange: Boolean,
        mimeType: String?,
        isHls: Boolean,
        isVault: Boolean,
        wifiOnly: Boolean,
        speedLimitKbps: Int,
        scheduled: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalVoltPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.surface,
        contentColor = p.text
    ) {
        NewDownloadSheetContent(
            initialUrl = initialUrl,
            initialFileName = initialFileName,
            initialHeaders = initialHeaders,
            pageUrl = pageUrl,
            defaultThreads = defaultThreads,
            defaultWifiOnly = defaultWifiOnly,
            onProbe = onProbe,
            onInspectHls = onInspectHls,
            onConfirm = onConfirm,
            onDismiss = onDismiss
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewDownloadSheetContent(
    initialUrl: String,
    initialFileName: String = "",
    initialHeaders: Map<String, String> = emptyMap(),
    pageUrl: String? = null,
    defaultThreads: Int,
    defaultWifiOnly: Boolean,
    onProbe: suspend (String, Map<String, String>) -> ProbeResult,
    onInspectHls: suspend (String, Map<String, String>) -> List<HlsVariant>,
    onConfirm: (
        url: String,
        fileName: String,
        threads: Int,
        totalBytes: Long,
        supportsRange: Boolean,
        mimeType: String?,
        isHls: Boolean,
        isVault: Boolean,
        wifiOnly: Boolean,
        speedLimitKbps: Int,
        scheduled: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalVoltPalette.current
    val scope = rememberCoroutineScope()

    var url by remember { mutableStateOf(initialUrl) }
    var fileName by remember { mutableStateOf(initialFileName) }
    var threads by remember { mutableFloatStateOf(defaultThreads.coerceIn(1, 32).toFloat()) }
    var isVault by remember { mutableStateOf(false) }
    var wifiOnly by remember { mutableStateOf(defaultWifiOnly) }
    var scheduled by remember { mutableStateOf(false) }
    var probing by remember { mutableStateOf(false) }
    var probeInfo by remember { mutableStateOf<ProbeResult?>(null) }
    var probeError by remember { mutableStateOf<String?>(null) }
    var hlsVariants by remember { mutableStateOf<List<HlsVariant>>(emptyList()) }
    var selectedVariantUrl by remember { mutableStateOf<String?>(null) }
    var speedLimitKbps by remember { mutableStateOf(0) }

    fun runProbe(target: String) {
        if (!target.startsWith("http://", true) && !target.startsWith("https://", true)) return
        probing = true
        probeError = null
        scope.launch {
            runCatching { onProbe(target, initialHeaders) }
                .onSuccess { res ->
                    probeInfo = res
                    if (fileName.isBlank()) fileName = res.fileName
                    if (res.isHls) {
                        hlsVariants = onInspectHls(res.finalUrl, initialHeaders)
                        selectedVariantUrl = hlsVariants.firstOrNull()?.url
                    }
                }
                .onFailure { probeError = it.message ?: "Probe failed — direct download still available" }
            probing = false
        }
    }

    LaunchedEffect(initialUrl) {
        if (initialUrl.isNotBlank()) runProbe(initialUrl)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = p.accentText)
                    Text("New Turbo Download", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (probeInfo != null) {
                    val info = probeInfo!!
                    val chipText = buildString {
                        if (info.totalBytes > 0) append(Formatters.bytes(info.totalBytes)) else append("Stream")
                        append(if (info.supportsRange) " • Resume OK" else " • Single")
                    }
                    Surface(color = p.surfaceElevated, shape = RoundedCornerShape(999.dp)) {
                        Text(
                            chipText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (info.supportsRange) p.success else p.textMuted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Download URL") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = p.accent,
                    unfocusedBorderColor = p.borderInput,
                    focusedTextColor = p.text,
                    unfocusedTextColor = p.text
                )
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("File name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.borderInput,
                        focusedTextColor = p.text,
                        unfocusedTextColor = p.text
                    )
                )
                OutlinedButton(
                    onClick = { runProbe(url.trim()) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (probing) "..." else "Probe")
                }
            }

            if (probeError != null) {
                Text(probeError!!, style = MaterialTheme.typography.labelMedium, color = p.warning)
            }

            if (hlsVariants.isNotEmpty()) {
                Text("HLS Quality", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    hlsVariants.take(4).forEach { v ->
                        FilterChip(
                            selected = selectedVariantUrl == v.url,
                            onClick = { selectedVariantUrl = v.url },
                            label = { Text(v.resolution) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.accent.copy(alpha = 0.2f),
                                selectedLabelColor = p.accentText
                            )
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Parallel Connections", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    Text(
                        "${threads.toInt()} threads",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = p.accentText
                    )
                }
                Slider(
                    value = threads,
                    onValueChange = { threads = it },
                    valueRange = 1f..32f,
                    steps = 30,
                    colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(4, 8, 16, 32).forEach { preset ->
                        FilterChip(
                            selected = threads.toInt() == preset,
                            onClick = { threads = preset.toFloat() },
                            label = { Text(if (preset == 32) "32 Turbo" else "${preset}x") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.accent,
                                selectedLabelColor = p.onAccent
                            )
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = isVault,
                    onClick = { isVault = !isVault },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Private Vault") }
                )
                FilterChip(
                    selected = wifiOnly,
                    onClick = { wifiOnly = !wifiOnly },
                    leadingIcon = { Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Wi-Fi Only") }
                )
                FilterChip(
                    selected = scheduled,
                    onClick = { scheduled = !scheduled },
                    label = { Text("Schedule") }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val finalUrl = selectedVariantUrl ?: probeInfo?.finalUrl ?: url.trim()
                        val resolvedName = fileName.trim().ifBlank {
                            probeInfo?.fileName ?: SegmentedDownloadEngine.inferFileName(finalUrl, null, null)
                        }
                        onConfirm(
                            finalUrl,
                            resolvedName,
                            threads.toInt().coerceIn(1, 32),
                            probeInfo?.totalBytes ?: -1L,
                            probeInfo?.supportsRange ?: false,
                            probeInfo?.mimeType,
                            probeInfo?.isHls ?: finalUrl.contains(".m3u8", true),
                            isVault,
                            wifiOnly,
                            speedLimitKbps,
                            scheduled
                        )
                    },
                    enabled = url.trim().startsWith("http", ignoreCase = true),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                    modifier = Modifier
                        .weight(1.5f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (scheduled) "Schedule" else "Download", fontWeight = FontWeight.Bold)
                }
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskInspectorSheet(
    task: DownloadTask,
    onPauseResume: () -> Unit,
    onUpdateThreads: (Int) -> Unit,
    onSetSpeedLimit: (Int) -> Unit,
    onRefreshExpiredLink: () -> Unit,
    onOpenFile: () -> Unit,
    onShareFile: () -> Unit,
    onDelete: (deleteFile: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalVoltPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var deleteLocalToo by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.surface,
        contentColor = p.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(task.fileName, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${task.status.name} • ${Formatters.bytes(task.downloadedBytes)} / ${Formatters.bytes(task.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close inspector")
                }
            }

            if (task.chunks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Connection Segments (${task.chunks.count { it.status == ChunkStatus.DONE }}/${task.chunks.size} complete)",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textMuted
                    )
                    SegmentedThreadBar(
                        chunks = task.chunks,
                        fallbackProgress = task.progressFraction,
                        isActive = task.status == DownloadStatus.ACTIVE
                    )
                }
            }

            if (task.status == DownloadStatus.FAILED || task.status == DownloadStatus.PAUSED) {
                OutlinedButton(
                    onClick = onRefreshExpiredLink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = p.accentText)
                    Spacer(Modifier.width(8.dp))
                    Text("Refresh Expired Link in Browser", color = p.accentText)
                }
            }

            if (task.status != DownloadStatus.COMPLETED) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Threads (${task.threads}x)", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(4, 8, 16, 32).forEach { n ->
                            FilterChip(
                                selected = task.threads == n,
                                onClick = { onUpdateThreads(n) },
                                label = { Text("${n}x") }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Speed Cap", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Max", 512 to "512K", 2048 to "2M").forEach { (kbps, lbl) ->
                            FilterChip(
                                selected = task.speedLimitKbps == kbps,
                                onClick = { onSetSpeedLimit(kbps) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (task.status == DownloadStatus.COMPLETED) {
                    Button(
                        onClick = onOpenFile,
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Open")
                    }
                    OutlinedButton(
                        onClick = onShareFile,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                } else {
                    Button(
                        onClick = onPauseResume,
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (task.status == DownloadStatus.ACTIVE) "Pause" else "Resume")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(checked = deleteLocalToo, onCheckedChange = { deleteLocalToo = it })
                    Text("Delete file on disk", style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(
                    onClick = { onDelete(deleteLocalToo) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Remove", color = p.danger)
                }
            }
        }
    }
}
