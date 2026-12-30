package dev.voltdm.app.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.DownloadCategory
import dev.voltdm.app.model.DownloadSort
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.ui.components.DownloadTaskCard
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSemantics
import dev.voltdm.app.ui.theme.voltSpacing

enum class DownloadsFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    settings: AppSettings,
    initialFilter: DownloadsFilter = DownloadsFilter.ALL,
    initialSearchOpen: Boolean = false,
    isExpandedWidth: Boolean = false,
    onOpenAddUrl: () -> Unit,
    onTogglePauseAll: () -> Unit,
    onToggleTask: (DownloadTask) -> Unit,
    onDeleteTask: (DownloadTask, deleteFile: Boolean) -> Unit,
    onPauseBatch: (Set<String>) -> Unit,
    onResumeBatch: (Set<String>) -> Unit,
    onDeleteBatch: (Set<String>, deleteFiles: Boolean) -> Unit,
    onInspectTask: (DownloadTask) -> Unit,
    onOpenCompletedFile: (DownloadTask) -> Unit,
    onRefreshExpiredLink: (DownloadTask) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
    val sp = MaterialTheme.voltSpacing

    var statusFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var categoryFilter by remember { mutableStateOf(DownloadCategory.ALL) }
    var sortMode by remember { mutableStateOf(DownloadSort.NEWEST) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var searchOpen by remember(initialSearchOpen) { mutableStateOf(initialSearchOpen) }
    var query by remember { mutableStateOf("") }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDeleteSingle by remember { mutableStateOf<DownloadTask?>(null) }
    var pendingDeleteBatch by remember { mutableStateOf(false) }

    val publicTasks = remember(tasks) { tasks.filterNot { it.isVault } }
    val activeCount = remember(publicTasks) {
        publicTasks.count { it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.PROBING }
    }
    val pausedCount = remember(publicTasks) {
        publicTasks.count { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.SCHEDULED }
    }
    val completedCount = remember(publicTasks) {
        publicTasks.count { it.status == DownloadStatus.COMPLETED }
    }
    val failedCount = remember(publicTasks) {
        publicTasks.count { it.status == DownloadStatus.FAILED }
    }

    val filtered = remember(publicTasks, statusFilter, categoryFilter, query, sortMode) {
        val list = publicTasks.filter { task ->
            val statusOk = when (statusFilter) {
                DownloadsFilter.ALL -> true
                DownloadsFilter.ACTIVE -> task.status == DownloadStatus.ACTIVE || task.status == DownloadStatus.PROBING
                DownloadsFilter.PAUSED -> task.status == DownloadStatus.PAUSED || task.status == DownloadStatus.QUEUED || task.status == DownloadStatus.SCHEDULED
                DownloadsFilter.COMPLETED -> task.status == DownloadStatus.COMPLETED
                DownloadsFilter.FAILED -> task.status == DownloadStatus.FAILED
            }
            val catOk = categoryFilter == DownloadCategory.ALL || task.category == categoryFilter
            val qOk = query.isBlank() || task.fileName.contains(query, ignoreCase = true) || task.url.contains(query, ignoreCase = true)
            statusOk && catOk && qOk
        }
        when (sortMode) {
            DownloadSort.NEWEST -> list.sortedByDescending { it.createdAt }
            DownloadSort.NAME -> list.sortedBy { it.fileName.lowercase() }
            DownloadSort.SIZE -> list.sortedByDescending { it.totalBytes }
            DownloadSort.SPEED -> list.sortedByDescending { it.speedBps }
        }
    }

    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.screenGutterCompact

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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Downloads", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
                            Text(
                                "${publicTasks.size} total • $activeCount active • ${settings.defaultThreads}x default",
                                style = VoltNumericStyles.inlineMetric,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                IconButton(
                                    onClick = { sortMenuOpen = true },
                                    modifier = Modifier.size(sp.touchTarget)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort downloads", tint = cs.onSurface)
                                }
                                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                    DownloadSort.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text("Sort by ${option.label}${if (sortMode == option) " ✓" else ""}") },
                                            onClick = {
                                                sortMode = option
                                                sortMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    selectionMode = !selectionMode
                                    if (!selectionMode) selectedIds = emptySet()
                                },
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(
                                    Icons.Rounded.Checklist,
                                    contentDescription = if (selectionMode) "Exit multi-select" else "Select multiple downloads",
                                    tint = if (selectionMode) cs.primary else cs.onSurface
                                )
                            }

                            IconButton(
                                onClick = {
                                    searchOpen = !searchOpen
                                    if (!searchOpen) query = ""
                                },
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(
                                    if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = "Search downloads",
                                    tint = cs.onSurface
                                )
                            }

                            if (publicTasks.isNotEmpty()) {
                                IconButton(onClick = onTogglePauseAll, modifier = Modifier.size(sp.touchTarget)) {
                                    Icon(
                                        imageVector = if (activeCount > 0) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (activeCount > 0) "Pause all downloads" else "Resume all downloads",
                                        tint = if (activeCount > 0) sem.warning else cs.primary
                                    )
                                }
                            }
                        }
                    }

                    if (selectionMode) {
                        Surface(
                            color = cs.primaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = sp.sm, vertical = sp.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${selectedIds.size} selected",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = cs.onPrimaryContainer
                                )
                                Row {
                                    IconButton(
                                        onClick = { onPauseBatch(selectedIds); selectionMode = false; selectedIds = emptySet() },
                                        enabled = selectedIds.isNotEmpty(),
                                        modifier = Modifier.size(sp.touchTarget)
                                    ) {
                                        Icon(Icons.Rounded.Pause, contentDescription = "Pause selected", tint = cs.onPrimaryContainer)
                                    }
                                    IconButton(
                                        onClick = { onResumeBatch(selectedIds); selectionMode = false; selectedIds = emptySet() },
                                        enabled = selectedIds.isNotEmpty(),
                                        modifier = Modifier.size(sp.touchTarget)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume selected", tint = cs.onPrimaryContainer)
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteBatch = true },
                                        enabled = selectedIds.isNotEmpty(),
                                        modifier = Modifier.size(sp.touchTarget)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove selected", tint = sem.danger)
                                    }
                                }
                            }
                        }
                    }

                    if (searchOpen) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Filter transfers") },
                            placeholder = { Text("Filename or host") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }, modifier = Modifier.size(sp.touchTarget)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search query")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        val chipSpecs = listOf(
                            Triple(DownloadsFilter.ALL, "All", publicTasks.size),
                            Triple(DownloadsFilter.ACTIVE, "Active", activeCount),
                            Triple(DownloadsFilter.PAUSED, "Paused", pausedCount),
                            Triple(DownloadsFilter.COMPLETED, "Completed", completedCount),
                            Triple(DownloadsFilter.FAILED, "Failed", failedCount)
                        )
                        chipSpecs.forEach { (filter, label, count) ->
                            FilterChip(
                                selected = statusFilter == filter,
                                onClick = { statusFilter = filter },
                                label = { Text("$label ($count)") },
                                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        DownloadCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = categoryFilter == cat,
                                onClick = { categoryFilter = cat },
                                label = { Text(cat.label) },
                                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalGutter, vertical = sp.xl),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = cs.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(sp.xl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            val title = when {
                                query.isNotBlank() -> "No matches for \"$query\""
                                statusFilter == DownloadsFilter.ACTIVE -> "No active transfers"
                                statusFilter == DownloadsFilter.PAUSED -> "No paused or queued transfers"
                                statusFilter == DownloadsFilter.COMPLETED -> "No completed downloads"
                                statusFilter == DownloadsFilter.FAILED -> "No failed transfers"
                                else -> "Your download list is empty"
                            }
                            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Text(
                                "Tap + below to inspect and queue a direct link, HLS stream, or multi-connection transfer.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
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
                    items(filtered, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            selectionMode = selectionMode,
                            selected = task.id in selectedIds,
                            onToggleSelect = {
                                selectedIds = if (task.id in selectedIds) selectedIds - task.id else selectedIds + task.id
                            },
                            onTogglePauseResume = { onToggleTask(task) },
                            onCancel = { pendingDeleteSingle = task },
                            onInspect = { onInspectTask(task) },
                            onOpenFile = { onOpenCompletedFile(task) },
                            onRefreshExpiredLink = { onRefreshExpiredLink(task) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenAddUrl,
            containerColor = cs.primary,
            contentColor = cs.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(sp.lg)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add download")
        }
    }

    pendingDeleteSingle?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSingle = null },
            title = { Text("Cancel & remove transfer?") },
            text = { Text("Remove ${target.fileName} and delete partial segments from storage.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTask(target, true)
                        pendingDeleteSingle = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Remove", color = sem.danger)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteSingle = null },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Keep")
                }
            }
        )
    }

    if (pendingDeleteBatch) {
        AlertDialog(
            onDismissRequest = { pendingDeleteBatch = false },
            title = { Text("Remove ${selectedIds.size} transfers?") },
            text = { Text("Selected entries and incomplete partial files will be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteBatch(selectedIds, true)
                        selectedIds = emptySet()
                        selectionMode = false
                        pendingDeleteBatch = false
                    },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Remove all", color = sem.danger)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteBatch = false },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
