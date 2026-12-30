package dev.voltdm.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import dev.voltdm.app.engine.ChecksumResult
import dev.voltdm.app.engine.ChecksumVerifier
import dev.voltdm.app.model.ChunkState
import dev.voltdm.app.model.ChunkStatus
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.ui.components.FlatProgressPillBar
import dev.voltdm.app.ui.components.MonochromeFilterPill
import dev.voltdm.app.ui.components.SegmentedThreadBar
import dev.voltdm.app.ui.components.SpeedSparklineChart
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.ui.theme.voltTokens
import dev.voltdm.app.util.Formatters
import kotlinx.coroutines.launch
import java.io.File
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class TorrentInspectorTab(val label: String) {
    FILES("Files"),
    PEERS_TRACKERS("Peers/Trackers"),
    PIECES("Pieces")
}

/**
 * Step 4.3: Download Inspector & Multi-Thread Details Sheet
 * - Multi-thread chunk visualizer (6dp discrete blocks) + live per-thread speed table
 * - Metadata grid: Source URL (one-tap refresh expired link), MIME type, Accept-Ranges, Protocol
 * - SHA-256 / MD5 Checksum Verifier
 * - Torrent/Magnet Segmented Tabs: Files (selective checkboxes), Peers/Trackers, Pieces.
 */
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
    onRefreshExpiredLink: () -> Unit,
    onVerifyChecksum: (suspend (algorithm: String, expectedHex: String) -> ChecksumResult)? = null,
    onToggleTorrentFile: ((fileIndex: Int) -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val scope = rememberCoroutineScope()
    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.screenGutterCompact

    var overflowOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var torrentTab by remember { mutableStateOf(TorrentInspectorTab.FILES) }

    var checksumAlgo by remember(task.id) { mutableStateOf(task.checksumAlgorithm.ifBlank { "SHA-256" }) }
    var expectedHash by remember(task.id) { mutableStateOf(task.expectedChecksum ?: "") }
    var verifyingHash by remember { mutableStateOf(false) }
    var checksumStatusMsg by remember(task.checksumVerifiedHex, task.checksumMatch) {
        mutableStateOf(
            when (task.checksumMatch) {
                true -> "Matched ${task.checksumAlgorithm}: ${task.checksumVerifiedHex}"
                false -> "Checksum mismatch! Computed: ${task.checksumVerifiedHex}"
                null -> task.checksumVerifiedHex?.let { "${task.checksumAlgorithm}: $it" }
            }
        )
    }

    val isActive = task.status == DownloadStatus.ACTIVE || task.status == DownloadStatus.PROBING
    val pct = (task.progressFraction * 100f).toInt().coerceIn(0, 100)
    val remainingBytes = if (task.totalBytes > 0L) (task.totalBytes - task.downloadedBytes).coerceAtLeast(0L) else -1L
    val hostName = remember(task.url) { runCatching { URI(task.url).host }.getOrNull() ?: "Direct link" }
    val protocolLabel = remember(task.url, task.isHls, task.isTorrent) {
        when {
            task.isHls -> "HLS (.m3u8)"
            task.isTorrent -> "BitTorrent / Magnet"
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

    Box(modifier = Modifier.fillMaxSize().background(t.bgCanvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Header Bar
            Surface(color = t.bgCanvas, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = sp.xs, vertical = sp.xs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onBack, modifier = Modifier.size(sp.touchTarget)) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = t.textPrimary)
                            }
                            Text("Download Details", style = MaterialTheme.typography.titleLarge, color = t.textPrimary)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (task.status == DownloadStatus.COMPLETED) {
                                IconButton(onClick = onShareFile, modifier = Modifier.size(sp.touchTarget)) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share file", tint = t.textPrimary)
                                }
                            }
                            Box {
                                IconButton(onClick = { overflowOpen = true }, modifier = Modifier.size(sp.touchTarget)) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", tint = t.textPrimary)
                                }
                                DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Refresh link in browser") },
                                        onClick = {
                                            overflowOpen = false
                                            onRefreshExpiredLink()
                                        }
                                    )
                                    if (!task.isHls && task.status != DownloadStatus.COMPLETED) {
                                        listOf(4, 8, 16).forEach { count ->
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
                                        text = { Text("Delete transfer", color = t.statusError) },
                                        onClick = {
                                            overflowOpen = false
                                            confirmDelete = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(thickness = sp.hairline, color = t.borderSubtle)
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
                // Hero Inspector & Multi-Thread Segment Visualizer Card
                item(key = "hero") {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(sp.sm)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = sp.badgeBox, minHeight = sp.badgeBox)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(t.bgElevated)
                                        .padding(horizontal = sp.xs, vertical = sp.xxs),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val badge = when {
                                        task.isTorrent -> "TOR"
                                        task.isHls -> "HLS"
                                        else -> task.fileName.substringAfterLast('.', "").uppercase().take(4)
                                            .ifBlank { task.category.label.take(3).uppercase() }
                                    }
                                    Text(badge, style = VoltNumericStyles.codeLabel, color = t.textPrimary, maxLines = 1, softWrap = false)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        task.fileName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = t.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "$hostName • ${task.status.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = t.textSecondary,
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
                                Text("$pct%", style = VoltNumericStyles.heroMetric, color = t.statusDownloading)
                                Text(
                                    if (isActive) Formatters.speed(task.speedBps) else task.status.name,
                                    style = VoltNumericStyles.statCounter,
                                    color = t.textPrimary
                                )
                            }

                            SegmentedThreadBar(chunks = task.chunks, fallbackProgress = task.progressFraction)

                            val denseFont = LocalDensity.current.fontScale >= 1.4f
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

                // Torrent / Magnet Segmented Inspector (Files / Peers & Trackers / Pieces)
                if (task.isTorrent) {
                    item(key = "torrent_inspector") {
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
                                Text("Torrent Swarm Inspector", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(sp.xs),
                                    verticalArrangement = Arrangement.spacedBy(sp.xs)
                                ) {
                                    TorrentInspectorTab.entries.forEach { tabItem ->
                                        MonochromeFilterPill(
                                            label = tabItem.label,
                                            selected = torrentTab == tabItem,
                                            onClick = { torrentTab = tabItem }
                                        )
                                    }
                                }

                                when (torrentTab) {
                                    TorrentInspectorTab.FILES -> {
                                        if (task.torrentFiles.isEmpty()) {
                                            Text("No embedded file list in magnet metadata yet.", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                                        } else {
                                            task.torrentFiles.forEachIndexed { idx, file ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .defaultMinSize(minHeight = sp.touchTarget)
                                                        .clickable { onToggleTorrentFile?.invoke(idx) },
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(sp.xs)
                                                ) {
                                                    Checkbox(
                                                        checked = file.selected,
                                                        onCheckedChange = { onToggleTorrentFile?.invoke(idx) }
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(file.path, style = MaterialTheme.typography.bodyMedium, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(Formatters.bytes(file.sizeBytes), style = VoltNumericStyles.inlineMetric, color = t.textSecondary)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    TorrentInspectorTab.PEERS_TRACKERS -> {
                                        SpecRow("InfoHash", task.infoHashHex ?: "Unknown")
                                        HorizontalDivider(color = t.borderSubtle)
                                        SpecRow("Peers / Seeds", "${task.torrentPeers} peers • ${task.torrentSeeds} seeds")
                                        HorizontalDivider(color = t.borderSubtle)
                                        SpecRow("Trackers", "${task.torrentTrackers.size} configured")
                                        task.torrentTrackers.take(6).forEach { tr ->
                                            Text(tr, style = VoltNumericStyles.inlineMetric, color = t.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    TorrentInspectorTab.PIECES -> {
                                        SpecRow("Pieces", "${task.torrentPiecesDone} / ${task.torrentPiecesTotal.coerceAtLeast(1)} verified")
                                        SegmentedThreadBar(chunks = task.chunks, fallbackProgress = task.progressFraction)
                                    }
                                }
                            }
                        }
                    }
                }

                // Speed Sparkline Card
                item(key = "speed_chart") {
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Transfer Speed", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                                Text(
                                    text = if (peakSpeedBps > 0L) "Peak ${Formatters.speed(peakSpeedBps)}" else "Awaiting samples",
                                    style = VoltNumericStyles.inlineMetric,
                                    color = t.statusDownloading
                                )
                            }
                            SpeedSparklineChart(samplesBps = task.speedHistoryBps)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Average: ${Formatters.speed(avgSpeedBps)}", style = VoltNumericStyles.inlineMetric, color = t.textSecondary)
                                Text(
                                    if (task.speedLimitKbps > 0) "Cap: ${task.speedLimitKbps} KB/s" else "Uncapped",
                                    style = VoltNumericStyles.inlineMetric,
                                    color = t.textSecondary
                                )
                            }
                        }
                    }
                }

                // Multi-Connection Breakdown Header + Rows
                item(key = "segments_hdr") {
                    Surface(
                        color = t.bgSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(sp.hairline, t.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(sp.md),
                            verticalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            val title = when {
                                task.isHls -> "HLS Segment Pipeline (${task.hlsDoneSegments}/${task.hlsTotalSegments})"
                                task.chunks.isNotEmpty() -> "Per-Thread Breakdown (${task.chunks.size})"
                                else -> "Single-Stream Transfer"
                            }
                            Text(title, style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                            Text(
                                when {
                                    task.isHls -> "Segments fetch across up to ${task.threads}x concurrent sockets."
                                    task.chunks.isNotEmpty() -> "Lock-free FileChannel range writes with work-stealing."
                                    else -> "Server did not advertise HTTP byte-range support."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = t.textSecondary
                            )
                        }
                    }
                }

                if (task.chunks.isNotEmpty()) {
                    items(task.chunks, key = { "chunk_${it.index}" }) { chunk ->
                        ChunkRowCard(chunk = chunk)
                    }
                }

                // Metadata Grid (Source URL + Refresh + MIME + Accept-Ranges)
                item(key = "file_info") {
                    Surface(
                        color = t.bgSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(sp.hairline, t.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(sp.md),
                            verticalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Metadata", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                                TextButton(
                                    onClick = onRefreshExpiredLink,
                                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                ) {
                                    Text("Refresh link", color = t.accentPrimary)
                                }
                            }
                            SpecRow("Source URL", task.url)
                            HorizontalDivider(color = t.borderSubtle)
                            SpecRow("MIME Type", task.mimeType ?: "application/octet-stream")
                            HorizontalDivider(color = t.borderSubtle)
                            SpecRow("Accept-Ranges", if (task.supportsRange) "Yes (HTTP 206)" else "No")
                            HorizontalDivider(color = t.borderSubtle)
                            SpecRow("Total Size", if (task.totalBytes > 0L) Formatters.bytes(task.totalBytes) else "Unknown")
                            HorizontalDivider(color = t.borderSubtle)
                            SpecRow("Storage Path", task.localPath)
                            HorizontalDivider(color = t.borderSubtle)
                            SpecRow("Protocol", protocolLabel)
                            HorizontalDivider(color = t.borderSubtle)
                            SpecRow("Added", addedDateText)
                        }
                    }
                }

                // SHA-256 / MD5 Checksum Verifier
                item(key = "checksum_verifier") {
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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = t.textPrimary, modifier = Modifier.size(sp.iconMd))
                                Text("Checksum Verifier", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                                listOf("SHA-256", "MD5").forEach { algo ->
                                    MonochromeFilterPill(
                                        label = algo,
                                        selected = checksumAlgo == algo,
                                        onClick = { checksumAlgo = algo }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = expectedHash,
                                onValueChange = { expectedHash = it },
                                label = { Text("Expected $checksumAlgo hex (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    verifyingHash = true
                                    scope.launch {
                                        runCatching {
                                            onVerifyChecksum?.invoke(checksumAlgo, expectedHash)
                                                ?: ChecksumVerifier.computeAndVerify(File(task.localPath), checksumAlgo, expectedHash)
                                        }.onSuccess { res ->
                                            checksumStatusMsg = when (res.matches) {
                                                true -> "MATCHED (${res.algorithm}): ${res.computedHex}"
                                                false -> "MISMATCH! Computed ${res.algorithm}: ${res.computedHex}"
                                                null -> "${res.algorithm}: ${res.computedHex}"
                                            }
                                        }.onFailure { err ->
                                            checksumStatusMsg = err.message ?: "Hash calculation failed"
                                        }
                                        verifyingHash = false
                                    }
                                },
                                enabled = !verifyingHash,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = t.accentPrimary,
                                    contentColor = t.accentOnPrimary
                                ),
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                            ) {
                                Text(if (verifyingHash) "Calculating..." else "Calculate & Verify $checksumAlgo")
                            }
                            checksumStatusMsg?.let { msg ->
                                Text(
                                    text = msg,
                                    style = VoltNumericStyles.inlineMetric,
                                    color = when {
                                        msg.startsWith("MATCHED") -> t.statusComplete
                                        msg.startsWith("MISMATCH") -> t.statusError
                                        else -> t.textSecondary
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Pinned Bottom Action Bar (responsive for 200% fontScale)
            Surface(color = t.bgCanvas, modifier = Modifier.fillMaxWidth()) {
                Column {
                    HorizontalDivider(thickness = sp.hairline, color = t.borderSubtle)
                    val nextCap = when (task.speedLimitKbps) {
                        0 -> 512
                        512 -> 2048
                        2048 -> 5120
                        else -> 0
                    }
                    val isLargeFont = LocalDensity.current.fontScale >= 1.4f

                    @Composable
                    fun PrimaryDetailAction(mod: Modifier) {
                        val ctaColors = ButtonDefaults.buttonColors(
                            containerColor = t.accentPrimary,
                            contentColor = t.accentOnPrimary
                        )
                        when (task.status) {
                            DownloadStatus.COMPLETED -> {
                                Button(onClick = onOpenFile, colors = ctaColors, modifier = mod.defaultMinSize(minHeight = sp.touchTarget)) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(sp.iconMd))
                                    Spacer(Modifier.width(sp.xs))
                                    Text("Open File", maxLines = 1, softWrap = false)
                                }
                            }
                            DownloadStatus.FAILED -> {
                                if (task.isExpiredAuthError) {
                                    Button(onClick = onRefreshExpiredLink, colors = ctaColors, modifier = mod.defaultMinSize(minHeight = sp.touchTarget)) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(sp.iconMd))
                                        Spacer(Modifier.width(sp.xs))
                                        Text("Refresh Link", maxLines = 1, softWrap = false)
                                    }
                                } else {
                                    Button(onClick = onTogglePauseResume, colors = ctaColors, modifier = mod.defaultMinSize(minHeight = sp.touchTarget)) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(sp.iconMd))
                                        Spacer(Modifier.width(sp.xs))
                                        Text("Retry", maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            else -> {
                                Button(onClick = onTogglePauseResume, colors = ctaColors, modifier = mod.defaultMinSize(minHeight = sp.touchTarget)) {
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
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.touchTarget)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = t.textPrimary, modifier = Modifier.size(sp.iconMd))
                                    Spacer(Modifier.width(sp.xxs))
                                    Text("Cancel", color = t.textPrimary, maxLines = 1, softWrap = false)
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
                                border = BorderStroke(sp.hairline, t.borderSubtle),
                                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = t.textPrimary, modifier = Modifier.size(sp.iconMd))
                                Spacer(Modifier.width(sp.xxs))
                                Text("Cancel", color = t.textPrimary, maxLines = 1, softWrap = false)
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
                    Text("Delete", color = t.statusError)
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
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = t.bgElevated,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(sp.hairline, t.borderSubtle),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(sp.sm), verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = t.textSecondary, maxLines = 1)
            Text(value, style = VoltNumericStyles.inlineMetric, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ChunkRowCard(chunk: ChunkState) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val pct = if (chunk.status == ChunkStatus.DONE) 100 else (chunk.progressFraction * 100f).toInt().coerceIn(0, 100)
    val barStatus = when (chunk.status) {
        ChunkStatus.DONE -> DownloadStatus.COMPLETED
        ChunkStatus.ACTIVE -> DownloadStatus.ACTIVE
        ChunkStatus.ERROR -> DownloadStatus.FAILED
        ChunkStatus.IDLE -> DownloadStatus.PAUSED
    }

    Surface(
        color = t.bgSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(sp.hairline, t.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(sp.sm), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Thread #${chunk.index + 1}", style = MaterialTheme.typography.labelLarge, color = t.textPrimary)
                val right = if (chunk.status == ChunkStatus.ACTIVE && chunk.speedBps > 0L) {
                    "${Formatters.speed(chunk.speedBps)} • $pct%"
                } else {
                    "${chunk.status.name.lowercase().replaceFirstChar { it.uppercase() }} • $pct%"
                }
                Text(
                    right,
                    style = VoltNumericStyles.inlineMetric,
                    color = when (chunk.status) {
                        ChunkStatus.DONE -> t.statusComplete
                        ChunkStatus.ACTIVE -> t.statusDownloading
                        ChunkStatus.ERROR -> t.statusError
                        ChunkStatus.IDLE -> t.textSecondary
                    }
                )
            }
            FlatProgressPillBar(
                progress = if (chunk.status == ChunkStatus.DONE) 1f else chunk.progressFraction,
                status = barStatus
            )
            Text(
                text = if (chunk.endByte >= chunk.startByte) {
                    "${Formatters.bytes(chunk.startByte)} – ${Formatters.bytes(chunk.endByte)}"
                } else {
                    "Streamed ${Formatters.bytes(chunk.downloadedByte)}"
                },
                style = VoltNumericStyles.inlineMetric,
                color = t.textSecondary
            )
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    val t = MaterialTheme.voltTokens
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
            color = t.textSecondary,
            modifier = Modifier.padding(end = sp.md)
        )
        Text(
            value,
            style = VoltNumericStyles.inlineMetric,
            color = t.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
