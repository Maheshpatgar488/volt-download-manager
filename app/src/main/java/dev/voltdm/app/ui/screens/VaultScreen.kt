package dev.voltdm.app.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.voltdm.app.engine.ChecksumResult
import dev.voltdm.app.engine.ChecksumVerifier
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.DownloadCategory
import dev.voltdm.app.model.DownloadSort
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.ui.components.DownloadTaskCard
import dev.voltdm.app.ui.components.MonochromeFilterPill
import dev.voltdm.app.ui.theme.VoltExtraShapes
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.ui.theme.voltTokens
import dev.voltdm.app.util.Formatters
import kotlinx.coroutines.launch
import java.io.File

private enum class VaultScope(val label: String) {
    VAULT("Encrypted Vault"),
    COMPLETED("Completed Library")
}

/**
 * Step 4.5: Completed Files & Categories Vault
 * List/grid toggle, sorted by Date, Size, or Type (Videos, Music, Documents, APKs, Compressed),
 * quick actions (Open, Share, Rename, Calculate Hash, Move) + Keystore AES-256-GCM PIN protection.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultScreen(
    tasks: List<DownloadTask>,
    settings: AppSettings,
    vaultUnlocked: Boolean,
    isExpandedWidth: Boolean = false,
    onUnlockVault: (String) -> Boolean,
    onLockVault: () -> Unit,
    onOpenSettingsForPin: () -> Unit,
    onImportVaultFile: (sourceFile: File, displayName: String, mimeType: String?) -> Unit,
    onOpenAddVaultUrl: () -> Unit,
    onToggleTask: (DownloadTask) -> Unit,
    onDeleteTask: (DownloadTask, deleteFile: Boolean) -> Unit,
    onInspectTask: (DownloadTask) -> Unit,
    onOpenCompletedFile: (DownloadTask) -> Unit,
    onRefreshExpiredLink: (DownloadTask) -> Unit,
    onShowMessage: (String) -> Unit,
    onShareFile: ((DownloadTask) -> Unit)? = null,
    onRenameTask: ((DownloadTask, String) -> Boolean)? = null,
    onMoveTaskVault: ((DownloadTask, Boolean) -> Unit)? = null,
    onCalculateHash: (suspend (DownloadTask) -> ChecksumResult)? = null
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.screenGutterCompact

    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var vaultScope by remember { mutableStateOf(VaultScope.VAULT) }
    var categoryFilter by remember { mutableStateOf(DownloadCategory.ALL) }
    var sortMode by remember { mutableStateOf(DownloadSort.NEWEST) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var gridMode by remember { mutableStateOf(isExpandedWidth) }
    var pendingDelete by remember { mutableStateOf<DownloadTask?>(null) }
    var showAddChoice by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DownloadTask?>(null) }
    var quickActionTarget by remember { mutableStateOf<DownloadTask?>(null) }

    val vaultTasks = remember(tasks) { tasks.filter { it.isVault } }
    val completedPublicTasks = remember(tasks) { tasks.filter { !it.isVault && it.status == DownloadStatus.COMPLETED } }
    val activeSource = if (vaultScope == VaultScope.VAULT) vaultTasks else completedPublicTasks

    val encryptedCount = remember(vaultTasks) { vaultTasks.count { it.isEncryptedAtRest } }
    val totalBytes = remember(activeSource) { activeSource.sumOf { it.totalBytes.coerceAtLeast(it.downloadedBytes) } }

    val filtered = remember(activeSource, categoryFilter, query, sortMode) {
        val base = activeSource.filter { task ->
            val catOk = categoryFilter == DownloadCategory.ALL || task.category == categoryFilter
            val qOk = query.isBlank() || task.fileName.contains(query, ignoreCase = true)
            catOk && qOk
        }
        when (sortMode) {
            DownloadSort.NEWEST -> base.sortedByDescending { it.createdAt }
            DownloadSort.NAME -> base.sortedBy { it.fileName.lowercase() }
            DownloadSort.SIZE -> base.sortedByDescending { it.totalBytes.coerceAtLeast(it.downloadedBytes) }
            DownloadSort.SPEED -> base.sortedByDescending { it.speedBps }
        }
    }

    val fileImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val resolver = context.contentResolver
                var name = "vault_item"
                resolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
                }
                val mime = resolver.getType(uri)
                val tmp = File(context.cacheDir, "import_${System.currentTimeMillis()}_tmp")
                resolver.openInputStream(uri)?.use { inp ->
                    tmp.outputStream().use { out -> inp.copyTo(out) }
                } ?: error("Cannot read selected file")
                onImportVaultFile(tmp, name, mime)
                tmp.delete()
                onShowMessage("Sealed \"$name\" into AES-256-GCM Vault")
            }.onFailure {
                onShowMessage(it.message ?: "Import failed")
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(t.bgCanvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = t.bgCanvas, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(horizontal = horizontalGutter, vertical = sp.sm),
                    verticalArrangement = Arrangement.spacedBy(sp.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.xs),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = t.textPrimary)
                            Text("Private Vault", style = MaterialTheme.typography.titleLarge, color = t.textPrimary)
                        }

                        if (vaultUnlocked || vaultScope == VaultScope.COMPLETED) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { gridMode = !gridMode },
                                    modifier = Modifier.size(sp.touchTarget)
                                ) {
                                    Icon(
                                        if (gridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                        contentDescription = "Toggle list or grid view",
                                        tint = t.textPrimary
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { sortMenuOpen = true },
                                        modifier = Modifier.size(sp.touchTarget)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort vault files", tint = t.textPrimary)
                                    }
                                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                        listOf(
                                            DownloadSort.NEWEST to "Date",
                                            DownloadSort.SIZE to "Size",
                                            DownloadSort.NAME to "Name"
                                        ).forEach { (option, label) ->
                                            DropdownMenuItem(
                                                text = { Text("Sort by $label${if (sortMode == option) " ✓" else ""}") },
                                                onClick = {
                                                    sortMode = option
                                                    sortMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" },
                                    modifier = Modifier.size(sp.touchTarget)
                                ) {
                                    Icon(
                                        if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                        contentDescription = "Search vault",
                                        tint = t.textPrimary
                                    )
                                }
                                if (vaultUnlocked && settings.hasVaultPin) {
                                    FilledTonalButton(
                                        onClick = onLockVault,
                                        modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                    ) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(sp.iconSm))
                                        Spacer(Modifier.width(sp.xxs))
                                        Text("Lock")
                                    }
                                }
                            }
                        }
                    }

                    if ((vaultUnlocked || vaultScope == VaultScope.COMPLETED) && searchOpen) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Search vault") },
                            placeholder = { Text("File name") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }, modifier = Modifier.size(sp.touchTarget)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear vault search")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            HorizontalDivider(thickness = sp.hairline, color = t.borderSubtle)

            if (!vaultUnlocked && settings.hasVaultPin && vaultScope == VaultScope.VAULT) {
                VaultPinUnlockPane(onUnlockVault = onUnlockVault)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (gridMode || isExpandedWidth) 2 else 1),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = horizontalGutter,
                        end = horizontalGutter,
                        top = sp.md,
                        bottom = sp.huge + sp.xl
                    ),
                    horizontalArrangement = Arrangement.spacedBy(sp.sm),
                    verticalArrangement = Arrangement.spacedBy(sp.sm)
                ) {
                    item(key = "vault_scope", span = { GridItemSpan(maxLineSpan) }) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(sp.xs),
                            verticalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            VaultScope.entries.forEach { sc ->
                                MonochromeFilterPill(
                                    label = sc.label,
                                    selected = vaultScope == sc,
                                    onClick = { vaultScope = sc }
                                )
                            }
                        }
                    }

                    item(key = "vault_banner", span = { GridItemSpan(maxLineSpan) }) {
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
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                                        Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = t.statusComplete)
                                        Text(
                                            if (vaultScope == VaultScope.VAULT) "Keystore AES-256-GCM Storage" else "Completed Files Library",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = t.textPrimary
                                        )
                                    }
                                    Text(
                                        Formatters.bytes(totalBytes),
                                        style = VoltNumericStyles.statCounter,
                                        color = t.statusDownloading
                                    )
                                }
                                Text(
                                    if (vaultScope == VaultScope.VAULT) {
                                        if (settings.hasVaultPin) {
                                            "${vaultTasks.size} file(s) isolated in .nomedia Vault • $encryptedCount sealed at rest."
                                        } else {
                                            "${vaultTasks.size} file(s) isolated in .nomedia Vault • $encryptedCount sealed. Set Vault PIN in Settings to lock."
                                        }
                                    } else {
                                        "${completedPublicTasks.size} finished download(s) ready to open, rename, verify hash, or seal to Vault."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = t.textSecondary
                                )
                                if (vaultScope == VaultScope.VAULT && !settings.hasVaultPin) {
                                    OutlinedButton(
                                        onClick = onOpenSettingsForPin,
                                        border = BorderStroke(sp.hairline, t.borderSubtle),
                                        modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                    ) {
                                        Text("Configure Vault PIN", color = t.textPrimary)
                                    }
                                }
                            }
                        }
                    }

                    item(key = "vault_cats", span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            listOf(
                                DownloadCategory.ALL,
                                DownloadCategory.VIDEO,
                                DownloadCategory.MUSIC,
                                DownloadCategory.DOCS,
                                DownloadCategory.APK,
                                DownloadCategory.ARCHIVE
                            ).forEach { cat ->
                                MonochromeFilterPill(
                                    label = cat.label,
                                    selected = categoryFilter == cat,
                                    onClick = { categoryFilter = cat }
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "vault_empty", span = { GridItemSpan(maxLineSpan) }) {
                            Surface(
                                color = t.bgSurface,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(sp.hairline, t.borderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(sp.xl),
                                    verticalArrangement = Arrangement.spacedBy(sp.sm)
                                ) {
                                    Text(
                                        if (vaultScope == VaultScope.VAULT) "Private Vault is empty" else "No completed downloads",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = t.textPrimary
                                    )
                                    Text(
                                        "Tap Add below to import a file into the encrypted Vault or queue a protected download.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = t.textSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { task ->
                            Column(verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
                                DownloadTaskCard(
                                    task = task,
                                    onTogglePauseResume = { onToggleTask(task) },
                                    onCancel = { pendingDelete = task },
                                    onInspect = { onInspectTask(task) },
                                    onOpenFile = { onOpenCompletedFile(task) },
                                    onRefreshExpiredLink = { onRefreshExpiredLink(task) }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = sp.xs),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TextButton(
                                        onClick = { quickActionTarget = task },
                                        modifier = Modifier.defaultMinSize(minHeight = sp.iconActionTarget)
                                    ) {
                                        Text("File actions (Open / Rename / Hash / Move)", color = t.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (vaultUnlocked || !settings.hasVaultPin) {
            ExtendedFloatingActionButton(
                onClick = { showAddChoice = true },
                containerColor = t.accentPrimary,
                contentColor = t.accentOnPrimary,
                shape = VoltExtraShapes.pill,
                icon = { Icon(Icons.Rounded.Add, contentDescription = "Add to Vault") },
                text = { Text("Add", maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(sp.lg)
            )
        }
    }

    quickActionTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { quickActionTarget = null },
            title = { Text(item.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                    OutlinedButton(
                        onClick = { quickActionTarget = null; onOpenCompletedFile(item) },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                    ) { Text("Open") }
                    OutlinedButton(
                        onClick = { quickActionTarget = null; onShareFile?.invoke(item) },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                    ) { Text("Share") }
                    OutlinedButton(
                        onClick = { quickActionTarget = null; renameTarget = item },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                    ) { Text("Rename") }
                    OutlinedButton(
                        onClick = {
                            quickActionTarget = null
                            scope.launch {
                                runCatching {
                                    onCalculateHash?.invoke(item) ?: ChecksumVerifier.computeAndVerify(File(item.localPath), "SHA-256", null)
                                }.onSuccess { res ->
                                    onShowMessage("SHA-256: ${res.computedHex.take(18)}…")
                                }.onFailure { err ->
                                    onShowMessage(err.message ?: "Hash failed")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                    ) { Text("Calculate SHA-256 Hash") }
                    OutlinedButton(
                        onClick = {
                            quickActionTarget = null
                            onMoveTaskVault?.invoke(item, !item.isVault)
                            onShowMessage(if (item.isVault) "Moved out to Downloads" else "Moved & sealed into Private Vault")
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                    ) { Text(if (item.isVault) "Move to Public Downloads" else "Move to Private Vault") }
                }
            },
            confirmButton = {
                TextButton(onClick = { quickActionTarget = null }, modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)) {
                    Text("Close")
                }
            }
        )
    }

    renameTarget?.let { item ->
        var newName by remember(item.id) { mutableStateOf(item.fileName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New file name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ok = onRenameTask?.invoke(item, newName) ?: false
                        renameTarget = null
                        onShowMessage(if (ok) "Renamed to $newName" else "Rename failed")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }, modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddChoice) {
        AlertDialog(
            onDismissRequest = { showAddChoice = false },
            title = { Text("Add to Private Vault") },
            text = { Text("Choose whether to download a remote URL directly into the encrypted Vault or seal an existing device file.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAddChoice = false
                        fileImporter.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Import file")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddChoice = false
                        onOpenAddVaultUrl()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Download URL")
                }
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete file?") },
            text = { Text("Permanently erase ${target.fileName} from storage.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTask(target, true)
                        pendingDelete = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Delete", color = t.statusError)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDelete = null },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun VaultPinUnlockPane(
    onUnlockVault: (String) -> Boolean
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    var entry by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(sp.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = sp.huge * 7),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = t.accentPrimary, modifier = Modifier.size(sp.huge))
            Text("Vault Locked", style = MaterialTheme.typography.headlineSmall, color = t.textPrimary)
            Text(
                "Enter your Vault PIN to view protected downloads.",
                style = MaterialTheme.typography.bodyMedium,
                color = t.textSecondary,
                textAlign = TextAlign.Center
            )

            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (entry.isEmpty()) "••••" else "•".repeat(entry.length),
                    style = VoltNumericStyles.heroMetric,
                    color = t.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = sp.md)
                )
            }

            errorMsg?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = t.statusError) }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("DEL", "0", "OK")
            )

            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(sp.xs)
                ) {
                    row.forEach { key ->
                        when (key) {
                            "DEL" -> {
                                OutlinedButton(
                                    onClick = { if (entry.isNotEmpty()) entry = entry.dropLast(1); errorMsg = null },
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.huge)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = t.textPrimary)
                                }
                            }
                            "OK" -> {
                                Button(
                                    onClick = {
                                        if (!onUnlockVault(entry)) {
                                            errorMsg = "Incorrect Vault PIN"
                                            entry = ""
                                        }
                                    },
                                    enabled = entry.length >= 4,
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.huge)
                                ) {
                                    Text("Unlock")
                                }
                            }
                            else -> {
                                OutlinedButton(
                                    onClick = {
                                        if (entry.length < 12) entry += key
                                        errorMsg = null
                                    },
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.huge)
                                ) {
                                    Text(key, style = VoltNumericStyles.statCounter, color = t.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
