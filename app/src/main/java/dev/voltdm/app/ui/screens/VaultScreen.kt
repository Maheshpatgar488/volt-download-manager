package dev.voltdm.app.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.DownloadCategory
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.ui.components.DownloadTaskCard
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSemantics
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.util.Formatters
import java.io.File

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
    onShowMessage: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
    val sp = MaterialTheme.voltSpacing
    val context = LocalContext.current
    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.screenGutterCompact

    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf(DownloadCategory.ALL) }
    var pendingDelete by remember { mutableStateOf<DownloadTask?>(null) }
    var showAddChoice by remember { mutableStateOf(false) }

    val vaultTasks = remember(tasks) { tasks.filter { it.isVault } }
    val encryptedCount = remember(vaultTasks) { vaultTasks.count { it.isEncryptedAtRest } }
    val totalVaultBytes = remember(vaultTasks) { vaultTasks.sumOf { it.totalBytes.coerceAtLeast(it.downloadedBytes) } }

    val filtered = remember(vaultTasks, categoryFilter, query) {
        vaultTasks.filter { task ->
            val catOk = categoryFilter == DownloadCategory.ALL || task.category == categoryFilter
            val qOk = query.isBlank() || task.fileName.contains(query, ignoreCase = true)
            catOk && qOk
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

    Box(modifier = Modifier.fillMaxSize().background(cs.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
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
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = cs.primary)
                            Text("Private Vault", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
                        }

                        if (vaultUnlocked) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" },
                                    modifier = Modifier.size(sp.touchTarget)
                                ) {
                                    Icon(
                                        if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                        contentDescription = "Search vault",
                                        tint = cs.onSurface
                                    )
                                }
                                if (settings.hasVaultPin) {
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

                    if (vaultUnlocked && searchOpen) {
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

            if (!vaultUnlocked && settings.hasVaultPin) {
                VaultPinUnlockPane(onUnlockVault = onUnlockVault)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (isExpandedWidth) 2 else 1),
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
                    item(key = "vault_banner", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Surface(
                            color = cs.surfaceContainer,
                            shape = MaterialTheme.shapes.large,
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
                                        Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = sem.success)
                                        Text(
                                            "Keystore AES-256-GCM Storage",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = cs.onSurface
                                        )
                                    }
                                    Text(
                                        Formatters.bytes(totalVaultBytes),
                                        style = VoltNumericStyles.statCounter,
                                        color = cs.primary
                                    )
                                }
                                Text(
                                    if (settings.hasVaultPin) {
                                        "${vaultTasks.size} file(s) isolated in .nomedia Vault • $encryptedCount sealed at rest with Android Keystore."
                                    } else {
                                        "${vaultTasks.size} file(s) isolated in .nomedia Vault • $encryptedCount sealed at rest. Set a Vault PIN in Settings to lock access."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurfaceVariant
                                )
                                if (!settings.hasVaultPin) {
                                    OutlinedButton(
                                        onClick = onOpenSettingsForPin,
                                        modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                    ) {
                                        Text("Configure Vault PIN")
                                    }
                                }
                            }
                        }
                    }

                    item(key = "vault_cats", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            listOf(
                                DownloadCategory.ALL,
                                DownloadCategory.VIDEO,
                                DownloadCategory.DOCS,
                                DownloadCategory.ARCHIVE,
                                DownloadCategory.MUSIC,
                                DownloadCategory.OTHER
                            ).forEach { cat ->
                                FilterChip(
                                    selected = categoryFilter == cat,
                                    onClick = { categoryFilter = cat },
                                    label = { Text(cat.label) },
                                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "vault_empty", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                            Surface(
                                color = cs.surfaceContainerLowest,
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(sp.xl),
                                    verticalArrangement = Arrangement.spacedBy(sp.sm)
                                ) {
                                    Text("Private Vault is empty", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                    Text(
                                        "Tap + to import an existing file for AES-256-GCM sealing or start a new Vault download hidden from media galleries.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { task ->
                            DownloadTaskCard(
                                task = task,
                                onTogglePauseResume = { onToggleTask(task) },
                                onCancel = { pendingDelete = task },
                                onInspect = { onInspectTask(task) },
                                onOpenFile = { onOpenCompletedFile(task) },
                                onRefreshExpiredLink = { onRefreshExpiredLink(task) }
                            )
                        }
                    }
                }
            }
        }

        if (vaultUnlocked || !settings.hasVaultPin) {
            FloatingActionButton(
                onClick = { showAddChoice = true },
                containerColor = cs.primary,
                contentColor = cs.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(sp.lg)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add to Vault")
            }
        }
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
            title = { Text("Delete Vault file?") },
            text = { Text("Permanently erase ${target.fileName} from Private Vault storage.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTask(target, true)
                        pendingDelete = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Delete", color = sem.danger)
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
    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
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
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = cs.primary, modifier = Modifier.size(sp.huge))
            Text("Vault Locked", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
            Text(
                "Enter your Vault PIN to view protected downloads.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Surface(
                color = cs.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (entry.isEmpty()) "••••" else "•".repeat(entry.length),
                    style = VoltNumericStyles.heroMetric,
                    color = cs.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = sp.md)
                )
            }

            errorMsg?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = sem.danger) }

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
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.huge)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace")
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
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.huge)
                                ) {
                                    Text("Unlock")
                                }
                            }
                            else -> {
                                FilledTonalButton(
                                    onClick = {
                                        if (entry.length < 12) entry += key
                                        errorMsg = null
                                    },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.huge)
                                ) {
                                    Text(key, style = VoltNumericStyles.statCounter)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
