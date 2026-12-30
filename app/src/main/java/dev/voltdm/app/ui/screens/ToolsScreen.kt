package dev.voltdm.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.voltdm.app.engine.BatchAndGrabber
import dev.voltdm.app.engine.TorrentParser
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.GrabbedLink
import dev.voltdm.app.model.MediaKind
import dev.voltdm.app.model.TorrentPreview
import dev.voltdm.app.ui.theme.LocalVoltPalette
import dev.voltdm.app.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

private enum class ToolMode(val label: String) {
    BATCH("Batch / Import"),
    GRABBER("Site Grabber"),
    TORRENT("Torrent / Magnet"),
    SCHEDULER("Scheduler & Speed")
}

@Composable
fun ToolsScreen(
    client: OkHttpClient,
    settings: AppSettings,
    isExpandedWidth: Boolean = false,
    onEnqueueBatch: (urls: List<String>, threads: Int, isVault: Boolean) -> Int,
    onInspectTorrentPreview: (TorrentPreview, threads: Int, isVault: Boolean) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onExportAllLinks: () -> String,
    onShowMessage: (String) -> Unit
) {
    val p = LocalVoltPalette.current
    val context = LocalContext.current
    var mode by remember { mutableStateOf(ToolMode.BATCH) }
    val horizontalMargin = if (isExpandedWidth) 24.dp else 16.dp

    Column(modifier = Modifier.fillMaxSize().background(p.bg)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surface)
                .padding(horizontal = horizontalMargin, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Power Tools", style = MaterialTheme.typography.headlineSmall, color = p.text)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.accent,
                            selectedLabelColor = p.onAccent
                        )
                    )
                }
            }
        }

        // Constrain content readability width to 640dp max on tablets/foldables
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp)) {
                when (mode) {
                    ToolMode.BATCH -> BatchToolsSection(
                        defaultThreads = settings.defaultThreads,
                        onEnqueueBatch = onEnqueueBatch,
                        onExportAllLinks = onExportAllLinks,
                        onShowMessage = onShowMessage
                    )

                    ToolMode.GRABBER -> GrabberToolsSection(
                        client = client,
                        defaultThreads = settings.defaultThreads,
                        onEnqueueBatch = onEnqueueBatch,
                        onShowMessage = onShowMessage
                    )

                    ToolMode.TORRENT -> TorrentToolsSection(
                        defaultThreads = settings.defaultThreads,
                        onParseFileUri = { uri: Uri ->
                            runCatching {
                                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                    ?.let { TorrentParser.parseTorrentBytes(it) }
                            }.getOrNull()
                        },
                        onEnqueueTorrent = onInspectTorrentPreview,
                        onShowMessage = onShowMessage
                    )

                    ToolMode.SCHEDULER -> SchedulerAndSpeedSection(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchToolsSection(
    defaultThreads: Int,
    onEnqueueBatch: (urls: List<String>, threads: Int, isVault: Boolean) -> Int,
    onExportAllLinks: () -> String,
    onShowMessage: (String) -> Unit
) {
    val p = LocalVoltPalette.current
    val context = LocalContext.current
    var patternInput by remember { mutableStateOf("") }
    var threads by remember { mutableFloatStateOf(defaultThreads.toFloat()) }
    var toVault by remember { mutableStateOf(false) }

    val expanded = remember(patternInput) { BatchAndGrabber.expandPattern(patternInput, maxUrls = 500) }
    val txtPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.onSuccess { content ->
                val links = BatchAndGrabber.extractLinksFromText(content)
                patternInput = links.joinToString("\n")
                onShowMessage("Loaded ${links.size} link(s) from text file")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(color = p.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.border(1.dp, p.border, RoundedCornerShape(14.dp))) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesomeMotion, contentDescription = null, tint = p.accentText)
                    Text("Batch Pattern or Bulk Link List", style = MaterialTheme.typography.titleMedium, color = p.text)
                }
                Text(
                    "Use ranges like https://cdn.host/ep-[001..024].mp4 or [a..f], paste multiple URLs, or import a .txt link file.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textMuted
                )
                OutlinedTextField(
                    value = patternInput,
                    onValueChange = { patternInput = it },
                    label = { Text("Pattern URL or link list") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.borderInput,
                        focusedTextColor = p.text,
                        unfocusedTextColor = p.text
                    )
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { txtPicker.launch(arrayOf("text/*")) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Import .txt")
                    }
                    OutlinedButton(
                        onClick = {
                            val links = onExportAllLinks()
                            if (links.isBlank()) onShowMessage("No transfers to export")
                            else {
                                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("VoltDM Links", links))
                                onShowMessage("Copied all transfer URLs to clipboard")
                            }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Export URLs")
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Connections per file: ${threads.toInt()}x", style = MaterialTheme.typography.labelMedium, color = p.text)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Vault", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                        Switch(checked = toVault, onCheckedChange = { toVault = it })
                    }
                }
                Slider(
                    value = threads,
                    onValueChange = { threads = it },
                    valueRange = 1f..32f,
                    steps = 30,
                    colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent)
                )

                if (expanded.isNotEmpty()) {
                    Surface(color = p.surfaceElevated, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Preview (${expanded.size} matched)", style = MaterialTheme.typography.labelMedium, color = p.accentText)
                            expanded.take(4).forEach { u ->
                                Text(u, style = MaterialTheme.typography.labelSmall, color = p.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (expanded.size > 4) {
                                Text("... +${expanded.size - 4} more", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        val count = onEnqueueBatch(expanded, threads.toInt(), toVault)
                        onShowMessage("Queued $count batch download(s)")
                    },
                    enabled = expanded.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Queue ${expanded.size} Download(s)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GrabberToolsSection(
    client: OkHttpClient,
    defaultThreads: Int,
    onEnqueueBatch: (urls: List<String>, threads: Int, isVault: Boolean) -> Int,
    onShowMessage: (String) -> Unit
) {
    val p = LocalVoltPalette.current
    val scope = rememberCoroutineScope()
    var pageUrl by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var kindFilter by remember { mutableStateOf<MediaKind?>(null) }
    var grabbed by remember { mutableStateOf<List<GrabbedLink>>(emptyList()) }

    val shown = remember(grabbed, kindFilter) {
        if (kindFilter == null) grabbed else grabbed.filter { it.kind == kindFilter }
    }

    Column(modifier = Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = pageUrl,
                onValueChange = { pageUrl = it },
                label = { Text("Webpage URL to crawl") },
                placeholder = { Text("https://example.com/gallery") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = p.accent,
                    unfocusedBorderColor = p.borderInput,
                    focusedTextColor = p.text,
                    unfocusedTextColor = p.text
                )
            )
            Button(
                onClick = {
                    val target = pageUrl.trim().let { if (it.startsWith("http", true)) it else "https://$it" }
                    busy = true
                    scope.launch {
                        runCatching { withContext(Dispatchers.IO) { BatchAndGrabber.grabLinksFromPage(client, target) } }
                            .onSuccess { list ->
                                grabbed = list
                                onShowMessage("Found ${list.size} downloadable resource(s)")
                            }
                            .onFailure { onShowMessage("Grabber error: ${it.message}") }
                        busy = false
                    }
                },
                enabled = pageUrl.isNotBlank() && !busy,
                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                modifier = Modifier.defaultMinSize(minHeight = 52.dp)
            ) {
                Icon(Icons.Rounded.TravelExplore, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(if (busy) "..." else "Grab", fontWeight = FontWeight.Bold)
            }
        }

        if (grabbed.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = kindFilter == null, onClick = { kindFilter = null }, label = { Text("All (${grabbed.size})") })
                listOf(MediaKind.VIDEO, MediaKind.HLS, MediaKind.AUDIO, MediaKind.ARCHIVE, MediaKind.DOCUMENT, MediaKind.IMAGE).forEach { k ->
                    val count = grabbed.count { it.kind == k }
                    if (count > 0) {
                        FilterChip(selected = kindFilter == k, onClick = { kindFilter = k }, label = { Text("${k.badge} ($count)") })
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(shown, key = { it.url }) { link ->
                    Surface(
                        color = p.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, p.border, RoundedCornerShape(10.dp))
                            .clickable {
                                grabbed = grabbed.map { if (it.url == link.url) it.copy(selected = !it.selected) else it }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = link.selected,
                                onCheckedChange = { checked ->
                                    grabbed = grabbed.map { if (it.url == link.url) it.copy(selected = checked) else it }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(link.fileName, style = MaterialTheme.typography.bodyMedium, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(link.url, style = MaterialTheme.typography.labelSmall, color = p.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Surface(color = p.surfaceElevated, shape = RoundedCornerShape(6.dp)) {
                                Text(link.kind.badge, style = MaterialTheme.typography.labelSmall, color = p.accentText, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                            }
                        }
                    }
                }
            }

            val selectedUrls = grabbed.filter { it.selected }.map { it.url }
            Button(
                onClick = {
                    val added = onEnqueueBatch(selectedUrls, defaultThreads, false)
                    onShowMessage("Started $added grabbed download(s)")
                },
                enabled = selectedUrls.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Download Selected (${selectedUrls.size})", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TorrentToolsSection(
    defaultThreads: Int,
    onParseFileUri: (Uri) -> TorrentPreview?,
    onEnqueueTorrent: (TorrentPreview, threads: Int, isVault: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val p = LocalVoltPalette.current
    var magnetInput by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<TorrentPreview?>(null) }
    val torrentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val parsed = onParseFileUri(uri)
            if (parsed != null) preview = parsed
            else onShowMessage("Could not parse .torrent file")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(color = p.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.border(1.dp, p.border, RoundedCornerShape(14.dp))) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = p.accentText)
                    Text("Torrent & Magnet Inspector", style = MaterialTheme.typography.titleMedium, color = p.text)
                }
                Text(
                    "Parse any .torrent file or magnet:? URI to inspect info-hash, file tree, trackers, and accelerate BEP-19 WebSeeds up to 32x.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textMuted
                )
                OutlinedTextField(
                    value = magnetInput,
                    onValueChange = {
                        magnetInput = it
                        preview = TorrentParser.parseMagnet(it.trim())
                    },
                    label = { Text("magnet:?xt=urn:btih:...") },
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
                OutlinedButton(
                    onClick = { torrentPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Open .torrent File")
                }

                preview?.let { tp ->
                    Surface(color = p.surfaceElevated, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(tp.name, style = MaterialTheme.typography.titleMedium, color = p.text)
                            Text("Hash: ${tp.infoHashHex}", style = MaterialTheme.typography.labelSmall, color = p.accentText)
                            Text(
                                "${tp.files.size} file(s) • ${if (tp.totalBytes > 0) Formatters.bytes(tp.totalBytes) else "Size via peers"} • ${tp.trackers.size} tracker(s) • ${tp.webSeeds.size} HTTP WebSeed(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.textMuted
                            )
                            tp.files.take(5).forEach { f ->
                                Text("• ${f.path} (${Formatters.bytes(f.sizeBytes)})", style = MaterialTheme.typography.labelSmall, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = {
                                    onEnqueueTorrent(tp, defaultThreads, false)
                                    onShowMessage(if (tp.webSeeds.isNotEmpty()) "Started 32x WebSeed torrent download!" else "Saved torrent metadata to Torrent category")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(if (tp.webSeeds.isNotEmpty()) "Download via 32x WebSeed" else "Save Magnet & Trackers", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SchedulerAndSpeedSection(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
    val p = LocalVoltPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(color = p.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.border(1.dp, p.border, RoundedCornerShape(14.dp))) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = p.accentText)
                        Column {
                            Text("Scheduled Queue Window", style = MaterialTheme.typography.titleMedium, color = p.text)
                            Text("Auto-start scheduled transfers during window", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        }
                    }
                    Switch(
                        checked = settings.scheduleEnabled,
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(scheduleEnabled = enabled) } }
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            onUpdateSettings { it.copy(scheduleStartMinute = (it.scheduleStartMinute + 60) % 1440) }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Start: ${Formatters.minuteOfDay(settings.scheduleStartMinute)}")
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateSettings { it.copy(scheduleEndMinute = (it.scheduleEndMinute + 60) % 1440) }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("End: ${Formatters.minuteOfDay(settings.scheduleEndMinute)}")
                    }
                }
            }
        }

        Surface(color = p.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.border(1.dp, p.border, RoundedCornerShape(14.dp))) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = p.accentText)
                    Text("Global Speed Limit & Concurrency", style = MaterialTheme.typography.titleMedium, color = p.text)
                }
                Text("Max Simultaneous Downloads: ${settings.maxConcurrentDownloads}", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3, 5, 8).forEach { n ->
                        FilterChip(
                            selected = settings.maxConcurrentDownloads == n,
                            onClick = { onUpdateSettings { it.copy(maxConcurrentDownloads = n) } },
                            label = { Text("$n") }
                        )
                    }
                }

                Text("Global Speed Cap", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Unlimited", 512 to "512 KB/s", 2048 to "2 MB/s", 10240 to "10 MB/s").forEach { (kbps, lbl) ->
                        FilterChip(
                            selected = settings.globalSpeedLimitKbps == kbps,
                            onClick = { onUpdateSettings { it.copy(globalSpeedLimitKbps = kbps) } },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        }
    }
}
