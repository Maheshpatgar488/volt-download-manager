package dev.voltdm.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import dev.voltdm.app.engine.BatchAndGrabber
import dev.voltdm.app.engine.TorrentParser
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.BatchEnqueueResult
import dev.voltdm.app.model.GrabbedLink
import dev.voltdm.app.model.MediaKind
import dev.voltdm.app.model.TorrentPreview
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.ui.theme.voltTokens
import dev.voltdm.app.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

enum class PowerToolKind {
    BATCH,
    GRABBER,
    TORRENT,
    SCHEDULER
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PowerToolSheet(
    kind: PowerToolKind,
    client: OkHttpClient,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onEnqueueBatch: (urls: List<String>, threads: Int, isVault: Boolean) -> BatchEnqueueResult,
    onEnqueueTorrentPreview: (TorrentPreview, threads: Int, isVault: Boolean) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val t = MaterialTheme.voltTokens
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = t.bgElevated,
        contentColor = t.textPrimary
    ) {
        when (kind) {
            PowerToolKind.BATCH -> BatchToolPane(settings, onDismiss, onEnqueueBatch, onShowMessage)
            PowerToolKind.GRABBER -> GrabberToolPane(client, settings, onDismiss, onEnqueueBatch, onShowMessage)
            PowerToolKind.TORRENT -> TorrentToolPane(settings, onDismiss, onEnqueueTorrentPreview, onShowMessage)
            PowerToolKind.SCHEDULER -> SchedulerToolPane(settings, onDismiss, onUpdateSettings, onShowMessage)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchToolPane(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onEnqueueBatch: (urls: List<String>, threads: Int, isVault: Boolean) -> BatchEnqueueResult,
    onShowMessage: (String) -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val context = LocalContext.current

    var rawInput by remember { mutableStateOf("") }
    var threads by remember { mutableStateOf(settings.defaultThreads.coerceIn(1, 16)) }
    var toVault by remember { mutableStateOf(false) }

    val txtPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            if (content.isNotBlank()) {
                rawInput = listOf(rawInput, content).filter { it.isNotBlank() }.joinToString("\n")
            }
        }
    }

    val expanded = remember(rawInput) {
        rawInput.lines()
            .flatMap { BatchAndGrabber.expandPattern(it) }
            .distinct()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sp.lg)
            .padding(bottom = sp.xl),
        verticalArrangement = Arrangement.spacedBy(sp.md)
    ) {
        SheetHeader("Batch & Wildcard Queue", Icons.Rounded.AutoAwesomeMotion, onDismiss)

        OutlinedTextField(
            value = rawInput,
            onValueChange = { rawInput = it },
            label = { Text("URLs or wildcard pattern ([001..024], [a..f])") },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth()
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(sp.xs),
            verticalArrangement = Arrangement.spacedBy(sp.xs)
        ) {
            OutlinedButton(
                onClick = { txtPicker.launch(arrayOf("text/plain", "*/*")) },
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = t.textPrimary, modifier = Modifier.size(sp.iconMd))
                Spacer(Modifier.width(sp.xs))
                Text("Import .txt", color = t.textPrimary)
            }
            listOf(4, 8, 12, 16).forEach { count ->
                MonochromeFilterPill(
                    label = "${count}x",
                    selected = threads == count,
                    onClick = { threads = count }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = sp.touchTarget)
                .clickable { toVault = !toVault },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Save batch into Private Vault", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
            Switch(checked = toVault, onCheckedChange = { toVault = it })
        }

        if (expanded.isNotEmpty()) {
            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
                    Text("${expanded.size} URLs resolved", style = VoltNumericStyles.inlineMetric, color = t.statusDownloading)
                    expanded.take(4).forEach { url ->
                        Text(url, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Button(
            onClick = {
                val res = onEnqueueBatch(expanded, threads, toVault)
                onShowMessage("Added ${res.added} • Skipped ${res.skippedDuplicates} duplicates")
                onDismiss()
            },
            enabled = expanded.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(sp.iconMd))
            Spacer(Modifier.width(sp.xs))
            Text("Queue ${expanded.size} transfers")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrabberToolPane(
    client: OkHttpClient,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onEnqueueBatch: (urls: List<String>, threads: Int, isVault: Boolean) -> BatchEnqueueResult,
    onShowMessage: (String) -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val scope = rememberCoroutineScope()

    var pageUrl by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var links by remember { mutableStateOf<List<GrabbedLink>>(emptyList()) }
    var kindFilter by remember { mutableStateOf<MediaKind?>(null) }

    val filtered = remember(links, kindFilter) {
        if (kindFilter == null) links else links.filter { it.kind == kindFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sp.lg)
            .padding(bottom = sp.xl),
        verticalArrangement = Arrangement.spacedBy(sp.md)
    ) {
        SheetHeader("Site Link Grabber", Icons.Rounded.TravelExplore, onDismiss)

        OutlinedTextField(
            value = pageUrl,
            onValueChange = { pageUrl = it; errorMsg = null },
            label = { Text("Webpage URL") },
            placeholder = { Text("https://example.com/releases") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        FilledTonalButton(
            onClick = {
                val u = pageUrl.trim()
                if (!u.startsWith("http://", true) && !u.startsWith("https://", true)) {
                    errorMsg = "Enter a valid HTTP or HTTPS page URL"
                    return@FilledTonalButton
                }
                scanning = true
                errorMsg = null
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) { BatchAndGrabber.grabLinksFromPage(client, u) }
                    }.onSuccess { found ->
                        links = found
                        if (found.isEmpty()) errorMsg = "No downloadable media links found on this page"
                    }.onFailure { errorMsg = it.message ?: "Scan failed" }
                    scanning = false
                }
            },
            enabled = !scanning && pageUrl.isNotBlank(),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
        ) {
            Text(if (scanning) "Scanning HTML..." else "Scan Webpage for Links")
        }

        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = t.statusError) }

        if (links.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(sp.xs),
                verticalArrangement = Arrangement.spacedBy(sp.xs)
            ) {
                MonochromeFilterPill(
                    label = "All (${links.size})",
                    selected = kindFilter == null,
                    onClick = { kindFilter = null }
                )
                listOf(MediaKind.VIDEO, MediaKind.ARCHIVE, MediaKind.APK, MediaKind.DOCUMENT).forEach { kind ->
                    val count = links.count { it.kind == kind }
                    if (count > 0) {
                        MonochromeFilterPill(
                            label = "${kind.badge} ($count)",
                            selected = kindFilter == kind,
                            onClick = { kindFilter = kind }
                        )
                    }
                }
            }

            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.sm), verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
                    filtered.take(30).forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = sp.touchTarget)
                                .clickable {
                                    links = links.map { if (it.url == item.url) it.copy(selected = !it.selected) else it }
                                }
                                .padding(horizontal = sp.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            Checkbox(
                                checked = item.selected,
                                onCheckedChange = { checked ->
                                    links = links.map { if (it.url == item.url) it.copy(selected = checked) else it }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.fileName, style = MaterialTheme.typography.bodyMedium, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.kind.badge, style = VoltNumericStyles.codeLabel, color = t.textSecondary)
                            }
                        }
                    }
                }
            }

            val selectedCount = filtered.count { it.selected }
            Button(
                onClick = {
                    val chosen = filtered.filter { it.selected }.map { it.url }
                    val res = onEnqueueBatch(chosen, settings.defaultThreads, false)
                    onShowMessage("Added ${res.added} • Skipped ${res.skippedDuplicates} duplicates")
                    onDismiss()
                },
                enabled = selectedCount > 0,
                colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Text("Queue $selectedCount selected")
            }
        }
    }
}

@Composable
private fun TorrentToolPane(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onEnqueueTorrentPreview: (TorrentPreview, threads: Int, isVault: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val context = LocalContext.current

    var magnetInput by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<TorrentPreview?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var toVault by remember { mutableStateOf(false) }

    val torrentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Empty .torrent file")
                TorrentParser.parseTorrentBytes(bytes)
            }.onSuccess {
                preview = it
                errorMsg = null
            }.onFailure {
                errorMsg = it.message ?: "Failed to decode .torrent Bencode"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sp.lg)
            .padding(bottom = sp.xl),
        verticalArrangement = Arrangement.spacedBy(sp.md)
    ) {
        SheetHeader("Torrent & Magnet Swarm", Icons.Rounded.Download, onDismiss)

        OutlinedTextField(
            value = magnetInput,
            onValueChange = { magnetInput = it; errorMsg = null },
            label = { Text("Magnet URI (magnet:?xt=urn:btih:...)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(sp.sm), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(
                onClick = {
                    val parsed = TorrentParser.parseMagnet(magnetInput.trim())
                    if (parsed == null) {
                        errorMsg = "Invalid magnet URI — missing urn:btih info hash"
                    } else {
                        preview = parsed
                        errorMsg = null
                    }
                },
                enabled = magnetInput.isNotBlank(),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Text("Parse Magnet")
            }
            OutlinedButton(
                onClick = { torrentPicker.launch(arrayOf("application/x-bittorrent", "*/*")) },
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Text("Load .torrent", color = t.textPrimary)
            }
        }

        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = t.statusError) }

        preview?.let { tp ->
            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                    Text(tp.name, style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                    Text("InfoHash: ${tp.infoHashHex}", style = VoltNumericStyles.codeLabel, color = t.statusDownloading)
                    val modeLabel = if (tp.webSeeds.isNotEmpty()) {
                        "BEP-19 HTTP WebSeed + libtorrent4j native P2P engine"
                    } else {
                        "libtorrent4j native DHT & P2P swarm • ${tp.trackers.size} trackers"
                    }
                    Text(modeLabel, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    if (tp.totalBytes > 0L) {
                        Text("Reported size: ${Formatters.bytes(tp.totalBytes)}", style = VoltNumericStyles.inlineMetric, color = t.textPrimary)
                    }
                    tp.files.take(6).forEach { f ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(f.path, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(Formatters.bytes(f.sizeBytes), style = VoltNumericStyles.inlineMetric, color = t.textPrimary)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget).clickable { toVault = !toVault },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Store inside Private Vault", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                Switch(checked = toVault, onCheckedChange = { toVault = it })
            }

            Button(
                onClick = {
                    onEnqueueTorrentPreview(tp, settings.defaultThreads, toVault)
                    onShowMessage("Queued ${tp.name}")
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Text(if (tp.webSeeds.isNotEmpty()) "Start HTTP WebSeed Transfer" else "Start Torrent Transfer")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SchedulerToolPane(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sp.lg)
            .padding(bottom = sp.xl),
        verticalArrangement = Arrangement.spacedBy(sp.md)
    ) {
        SheetHeader("Overnight Scheduler Window", Icons.Rounded.Schedule, onDismiss)

        Surface(
            color = t.bgSurface,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(sp.hairline, t.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                        .clickable { onUpdateSettings { it.copy(scheduleEnabled = !it.scheduleEnabled) } },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable auto-start window", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                        Text("Starts Scheduled items automatically between window hours", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    }
                    Switch(
                        checked = settings.scheduleEnabled,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(scheduleEnabled = on) } }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                        .clickable { onUpdateSettings { it.copy(strictSchedulePauseOutsideWindow = !it.strictSchedulePauseOutsideWindow) } },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pause active outside window", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                        Text("Suspends active transfers when off-peak window ends", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    }
                    Switch(
                        checked = settings.strictSchedulePauseOutsideWindow,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(strictSchedulePauseOutsideWindow = on) } }
                    )
                }
            }
        }

        Text(
            "Active window: ${Formatters.minuteOfDay(settings.scheduleStartMinute)} → ${Formatters.minuteOfDay(settings.scheduleEndMinute)}",
            style = VoltNumericStyles.statCounter,
            color = t.statusDownloading
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(sp.xs),
            verticalArrangement = Arrangement.spacedBy(sp.xs)
        ) {
            listOf(
                Triple("Night (23:00–06:00)", 23 * 60, 6 * 60),
                Triple("Late (00:00–05:00)", 0, 5 * 60),
                Triple("Early (02:00–07:00)", 2 * 60, 7 * 60)
            ).forEach { (label, startM, endM) ->
                val selected = settings.scheduleStartMinute == startM && settings.scheduleEndMinute == endM
                MonochromeFilterPill(
                    label = label,
                    selected = selected,
                    onClick = {
                        onUpdateSettings { it.copy(scheduleStartMinute = startM, scheduleEndMinute = endM) }
                        onShowMessage("Window set to $label")
                    }
                )
            }
        }

        Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
        ) {
            Text("Done")
        }
    }
}

@Composable
private fun SheetHeader(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onDismiss: () -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
            Icon(icon, contentDescription = null, tint = t.textPrimary)
            Text(title, style = MaterialTheme.typography.titleLarge, color = t.textPrimary)
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(sp.touchTarget)) {
            Icon(Icons.Rounded.Close, contentDescription = "Close $title", tint = t.textSecondary)
        }
    }
}
