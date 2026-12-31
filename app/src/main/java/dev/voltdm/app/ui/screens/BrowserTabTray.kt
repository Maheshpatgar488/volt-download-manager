package dev.voltdm.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.voltdm.app.engine.AdBlockEngine
import dev.voltdm.app.engine.SearchSuggestionEngine
import dev.voltdm.app.model.AdBlockLevel
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.BrowserBookmark
import dev.voltdm.app.model.BrowserHistoryEntry
import dev.voltdm.app.model.BrowserTab
import dev.voltdm.app.model.CookieBlockMode
import dev.voltdm.app.model.DohMode
import dev.voltdm.app.model.DohProvider
import dev.voltdm.app.model.HttpsMode
import dev.voltdm.app.model.PopupBlockMode
import dev.voltdm.app.ui.components.MonochromeFilterPill
import dev.voltdm.app.ui.theme.VoltExtraShapes
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.ui.theme.voltTokens
import dev.voltdm.app.util.Formatters

enum class TabTraySection {
    PRIVATE,
    NORMAL,
    BOOKMARKS,
    HISTORY
}

@Composable
fun FirefoxTabTrayOverlay(
    tabs: List<BrowserTab>,
    activeTabIndex: Int,
    thumbnails: Map<String, Bitmap>,
    bookmarks: List<BrowserBookmark>,
    history: List<BrowserHistoryEntry>,
    isExpandedWidth: Boolean,
    initialSection: TabTraySection = TabTraySection.NORMAL,
    onDismiss: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onAddTab: (incognito: Boolean) -> Unit,
    onCloseTab: (Int) -> Unit,
    onCloseAllTabs: (incognitoOnly: Boolean) -> Unit,
    onOpenUrlInTab: (url: String, incognito: Boolean) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenShieldSettings: () -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing

    val activeTab = tabs.getOrNull(activeTabIndex)
    var section by remember(initialSection) {
        mutableStateOf(
            if (initialSection == TabTraySection.NORMAL && activeTab?.isIncognito == true) {
                TabTraySection.PRIVATE
            } else initialSection
        )
    }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var overflowOpen by remember { mutableStateOf(false) }

    val normalTabsWithIndex = remember(tabs) {
        tabs.mapIndexedNotNull { idx, tab -> if (!tab.isIncognito) idx to tab else null }
    }
    val privateTabsWithIndex = remember(tabs) {
        tabs.mapIndexedNotNull { idx, tab -> if (tab.isIncognito) idx to tab else null }
    }

    BackHandler {
        if (searchOpen) {
            searchOpen = false
            searchQuery = ""
        } else {
            onDismiss()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(t.bgCanvas)
    ) {
        // Firefox-style top 4-icon Tab Tray navigation bar (Private | Normal | Bookmarks | History)
        Surface(color = t.bgCanvas, modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabTraySectionTab(
                        selected = section == TabTraySection.PRIVATE,
                        icon = Icons.Rounded.VisibilityOff,
                        label = "Private (${privateTabsWithIndex.size})",
                        onClick = { section = TabTraySection.PRIVATE },
                        modifier = Modifier.weight(1f)
                    )
                    TabTraySectionTab(
                        selected = section == TabTraySection.NORMAL,
                        icon = Icons.Rounded.Tab,
                        label = "Tabs (${normalTabsWithIndex.size})",
                        onClick = { section = TabTraySection.NORMAL },
                        modifier = Modifier.weight(1f)
                    )
                    TabTraySectionTab(
                        selected = section == TabTraySection.BOOKMARKS,
                        icon = Icons.Rounded.Bookmark,
                        label = "Saved",
                        onClick = { section = TabTraySection.BOOKMARKS },
                        modifier = Modifier.weight(1f)
                    )
                    TabTraySectionTab(
                        selected = section == TabTraySection.HISTORY,
                        icon = Icons.Rounded.History,
                        label = "History",
                        onClick = { section = TabTraySection.HISTORY },
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(thickness = sp.hairline, color = t.borderSubtle)
            }
        }

        if (searchOpen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter open tabs, bookmarks, or history") },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = {
                        searchQuery = ""
                        searchOpen = false
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close tab filter")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = sp.md, vertical = sp.xs)
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when (section) {
                TabTraySection.NORMAL, TabTraySection.PRIVATE -> {
                    val isPrivateView = section == TabTraySection.PRIVATE
                    val sourceList = if (isPrivateView) privateTabsWithIndex else normalTabsWithIndex
                    val filtered = remember(sourceList, searchQuery) {
                        val q = searchQuery.trim()
                        if (q.isEmpty()) sourceList
                        else sourceList.filter { (_, tab) ->
                            tab.title.contains(q, true) || tab.url.contains(q, true)
                        }
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(sp.xl),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = t.bgSurface,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(sp.hairline, t.borderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(sp.lg),
                                    verticalArrangement = Arrangement.spacedBy(sp.sm),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = if (isPrivateView) Icons.Rounded.VisibilityOff else Icons.Rounded.Tab,
                                        contentDescription = null,
                                        tint = if (isPrivateView) t.statusWarning else t.accentPrimary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = if (isPrivateView) "No private tabs open" else "No matching tabs",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = t.textPrimary
                                    )
                                    Text(
                                        text = if (isPrivateView) {
                                            "Private tabs never save browsing history or search suggestions."
                                        } else {
                                            "Tap + below to open a new browser tab."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = t.textSecondary
                                    )
                                    Button(
                                        onClick = {
                                            onAddTab(isPrivateView)
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = t.accentPrimary,
                                            contentColor = t.accentOnPrimary
                                        ),
                                        modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null)
                                        Spacer(Modifier.width(sp.xxs))
                                        Text(if (isPrivateView) "New Private Tab" else "New Tab")
                                    }
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (isExpandedWidth) 3 else 2),
                            contentPadding = PaddingValues(
                                start = sp.md,
                                end = sp.md,
                                top = sp.md,
                                bottom = sp.huge + sp.lg
                            ),
                            horizontalArrangement = Arrangement.spacedBy(sp.sm),
                            verticalArrangement = Arrangement.spacedBy(sp.sm),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { (_, tab) -> tab.id }) { (origIdx, tab) ->
                                val isActive = origIdx == activeTabIndex
                                FirefoxTabPreviewCard(
                                    tab = tab,
                                    isActive = isActive,
                                    thumbnail = thumbnails[tab.id],
                                    onSelect = {
                                        onSelectTab(origIdx)
                                        onDismiss()
                                    },
                                    onClose = { onCloseTab(origIdx) }
                                )
                            }
                        }
                    }

                    // Bottom-right solid accentPrimary + New Tab FAB
                    FloatingActionButton(
                        onClick = {
                            onAddTab(isPrivateView)
                            onDismiss()
                        },
                        containerColor = t.accentPrimary,
                        contentColor = t.accentOnPrimary,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(sp.md)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = if (isPrivateView) "Open new private tab" else "Open new tab"
                        )
                    }
                }

                TabTraySection.BOOKMARKS -> {
                    val q = searchQuery.trim()
                    val filteredBookmarks = remember(bookmarks, q) {
                        if (q.isEmpty()) bookmarks
                        else bookmarks.filter { it.title.contains(q, true) || it.url.contains(q, true) }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(sp.md),
                        verticalArrangement = Arrangement.spacedBy(sp.xs),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (filteredBookmarks.isEmpty()) {
                            item {
                                Surface(
                                    color = t.bgSurface,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "No bookmarks saved yet. Tap the bookmark icon on any page.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = t.textSecondary,
                                        modifier = Modifier.padding(sp.lg)
                                    )
                                }
                            }
                        } else {
                            items(filteredBookmarks, key = { it.id }) { bm ->
                                Surface(
                                    color = t.bgSurface,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.medium)
                                        .clickable {
                                            onOpenUrlInTab(bm.url, activeTab?.isIncognito ?: false)
                                            onDismiss()
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = sp.md, vertical = sp.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(sp.sm)
                                    ) {
                                        Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = t.accentPrimary)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bm.title, style = MaterialTheme.typography.titleMedium, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(bm.url, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { onRemoveBookmark(bm.url) }, modifier = Modifier.size(sp.touchTarget)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bookmark", tint = t.textSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                TabTraySection.HISTORY -> {
                    val q = searchQuery.trim()
                    val filteredHistory = remember(history, q) {
                        if (q.isEmpty()) history
                        else history.filter { it.title.contains(q, true) || it.url.contains(q, true) }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(sp.md),
                        verticalArrangement = Arrangement.spacedBy(sp.xs),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (filteredHistory.isNotEmpty()) {
                            item(key = "clear_hist") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Recently visited (${filteredHistory.size})", style = MaterialTheme.typography.labelLarge, color = t.textSecondary)
                                    OutlinedButton(
                                        onClick = onClearHistory,
                                        border = BorderStroke(sp.hairline, t.borderSubtle),
                                        modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(sp.iconSm))
                                        Spacer(Modifier.width(sp.xxs))
                                        Text("Clear History", color = t.textPrimary)
                                    }
                                }
                            }
                        }
                        if (filteredHistory.isEmpty()) {
                            item {
                                Surface(
                                    color = t.bgSurface,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "No browsing history yet. Visits in Private tabs are never recorded.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = t.textSecondary,
                                        modifier = Modifier.padding(sp.lg)
                                    )
                                }
                            }
                        } else {
                            items(filteredHistory, key = { it.id }) { entry ->
                                Surface(
                                    color = t.bgSurface,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.medium)
                                        .clickable {
                                            onOpenUrlInTab(entry.url, activeTab?.isIncognito ?: false)
                                            onDismiss()
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = sp.md, vertical = sp.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(sp.sm)
                                    ) {
                                        Icon(Icons.Rounded.History, contentDescription = null, tint = t.textSecondary)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(entry.title, style = MaterialTheme.typography.titleMedium, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${SearchSuggestionEngine.displayHostOrUrl(entry.url)} • ${Formatters.relativeTime(entry.visitedAt)}",
                                                style = VoltNumericStyles.inlineMetric,
                                                color = t.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Tab Tray Action Bar (Close | Search | Overflow)
        Surface(color = t.bgSurface, modifier = Modifier.fillMaxWidth()) {
            Column {
                HorizontalDivider(thickness = sp.hairline, color = t.borderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sp.sm, vertical = sp.xxs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(sp.hairline, t.borderSubtle),
                        modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                    ) {
                        Text("Back to page", color = t.textPrimary)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { searchOpen = !searchOpen },
                            modifier = Modifier.size(sp.touchTarget)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search open tabs", tint = t.textPrimary)
                        }

                        Box {
                            IconButton(
                                onClick = { overflowOpen = true },
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Tab tray menu", tint = t.textPrimary)
                            }
                            DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("New private tab") },
                                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null) },
                                    onClick = {
                                        overflowOpen = false
                                        onAddTab(true)
                                        onDismiss()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Close all normal tabs") },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                    onClick = {
                                        overflowOpen = false
                                        onCloseAllTabs(false)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Close all private tabs") },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                    onClick = {
                                        overflowOpen = false
                                        onCloseAllTabs(true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("AdBlock & DoH DNS Settings") },
                                    leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null) },
                                    onClick = {
                                        overflowOpen = false
                                        onOpenShieldSettings()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabTraySectionTab(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = sp.touchTarget)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.padding(vertical = sp.xs, horizontal = sp.xxs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(sp.xxs)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) t.accentPrimary else t.textSecondary,
                modifier = Modifier.size(sp.iconMd)
            )
            Text(
                text = label,
                style = VoltNumericStyles.inlineMetric,
                color = if (selected) t.textPrimary else t.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (selected) 3.dp else 0.dp)
                .background(t.accentPrimary)
        )
    }
}

@Composable
private fun FirefoxTabPreviewCard(
    tab: BrowserTab,
    isActive: Boolean,
    thumbnail: Bitmap?,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = t.bgSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (isActive) 2.dp else sp.hairline,
            color = if (isActive) t.accentPrimary else t.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .semantics {
                role = Role.Button
                contentDescription = "Switch to tab ${tab.title}"
            }
            .clickable(onClick = onSelect)
    ) {
        Column {
            // Card Top Header Row (icon + title + X)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(t.bgElevated)
                    .padding(start = sp.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (tab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                    contentDescription = null,
                    tint = if (tab.isIncognito) t.statusWarning else if (isActive) t.accentPrimary else t.textSecondary,
                    modifier = Modifier.size(sp.iconSm)
                )
                Spacer(Modifier.width(sp.xxs))
                Text(
                    text = tab.title.ifBlank { SearchSuggestionEngine.displayHostOrUrl(tab.url).ifBlank { "Speed Dial" } },
                    style = MaterialTheme.typography.labelLarge,
                    color = t.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(sp.touchTarget)
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close tab ${tab.title}",
                        tint = t.textSecondary,
                        modifier = Modifier.size(sp.iconSm)
                    )
                }
            }

            // Live Page Thumbnail or Speed Dial Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(t.bgCanvas),
                contentAlignment = Alignment.Center
            ) {
                when {
                    thumbnail != null && tab.url != "about:voltdm" -> {
                        Image(
                            bitmap = thumbnail.asImageBitmap(),
                            contentDescription = "Preview of ${tab.title}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    tab.url == "about:voltdm" -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(sp.xxs),
                            modifier = Modifier.padding(sp.sm)
                        ) {
                            Icon(
                                imageVector = if (tab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Search,
                                contentDescription = null,
                                tint = if (tab.isIncognito) t.statusWarning else t.accentPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = if (tab.isIncognito) "Private Search" else "Speed Dial",
                                style = MaterialTheme.typography.labelLarge,
                                color = t.textSecondary
                            )
                        }
                    }
                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(sp.xxs),
                            modifier = Modifier.padding(sp.sm)
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = t.textSecondary, modifier = Modifier.size(24.dp))
                            Text(
                                text = SearchSuggestionEngine.displayHostOrUrl(tab.url),
                                style = VoltNumericStyles.inlineMetric,
                                color = t.textSecondary,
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

/**
 * Firefox Shield / Privacy, AdBlock Level (Off / Standard / Aggressive),
 * Smart Popup Exception Controls, and DNS-over-HTTPS (DoH) Selector Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TrackingProtectionAndDnsSheet(
    activeTab: BrowserTab,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onClearSiteData: () -> Unit,
    onReloadPage: () -> Unit,
    onShredAllData: () -> Unit = {}
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing

    val currentHost = remember(activeTab.url) { AdBlockEngine.extractHost(activeTab.url) }
    val adLevel = AdBlockLevel.fromKey(settings.adBlockLevel)
    val popupMode = PopupBlockMode.fromKey(settings.popupBlockMode)
    val dohMode = DohMode.fromKey(settings.dohMode)
    val dohProvider = DohProvider.fromKey(settings.dohProvider)
    val httpsMode = HttpsMode.fromKey(settings.httpsMode)
    val cookieMode = CookieBlockMode.fromKey(settings.cookieBlockMode)
    var customDohDraft by remember(settings.customDohUrl) { mutableStateOf(settings.customDohUrl) }
    var customBlockHostDraft by remember { mutableStateOf("") }

    val isAdException = currentHost != null && AdBlockEngine.isHostWhitelisted(activeTab.url, settings.adBlockAllowedHosts)
    val isPopupException = currentHost != null && AdBlockEngine.isHostWhitelisted(activeTab.url, settings.popupAllowedHosts)
    val isScriptBlockedForSite = currentHost != null &&
        (settings.blockScriptsEnabled || AdBlockEngine.isHostWhitelisted(activeTab.url, settings.scriptBlockedHosts))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = t.bgElevated,
        contentColor = t.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = sp.md)
                .padding(bottom = sp.xl),
            verticalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            // Site Header Card
            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        Icon(
                            imageVector = if (activeTab.url.startsWith("https://", true)) Icons.Rounded.Lock else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (activeTab.url.startsWith("https://", true)) t.statusComplete else t.accentPrimary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentHost ?: "Volt Shields & Firefox Privacy",
                                style = MaterialTheme.typography.titleMedium,
                                color = t.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    currentHost == null -> "AdBlock, Shields, Fingerprinting, Cookies & DoH"
                                    activeTab.url.startsWith("https://", true) -> "Connection is HTTPS encrypted"
                                    else -> "HTTP site (unencrypted connection)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = t.textSecondary
                            )
                        }
                    }
                    Text(
                        text = "${activeTab.blockedAdsCount} ads/trackers blocked • ${activeTab.blockedPopupsCount} popups blocked",
                        style = VoltNumericStyles.inlineMetric,
                        color = t.accentPrimary
                    )
                }
            }

            // Per-site exceptions (crucial for movie / video download sites)
            if (currentHost != null) {
                Surface(
                    color = t.bgSurface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(sp.hairline, t.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                        Text("Site Controls • $currentHost", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Ad & Tracker Blocker", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                                Text(
                                    if (isAdException) "Paused for $currentHost" else "Active (${adLevel.label})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = t.textSecondary
                                )
                            }
                            Switch(
                                checked = !isAdException && adLevel != AdBlockLevel.OFF,
                                onCheckedChange = { enableShield ->
                                    onUpdateSettings { s ->
                                        val nextSet = if (enableShield) s.adBlockAllowedHosts - currentHost else s.adBlockAllowedHosts + currentHost
                                        s.copy(adBlockAllowedHosts = nextSet)
                                    }
                                    onReloadPage()
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = t.accentOnPrimary, checkedTrackColor = t.accentPrimary)
                            )
                        }
                        HorizontalDivider(color = t.borderSubtle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Allow popups on this site", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                                Text(
                                    "Turn on for movie/video download link generators",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = t.textSecondary
                                )
                            }
                            Switch(
                                checked = isPopupException,
                                onCheckedChange = { allow ->
                                    onUpdateSettings { s ->
                                        val nextSet = if (allow) s.popupAllowedHosts + currentHost else s.popupAllowedHosts - currentHost
                                        s.copy(popupAllowedHosts = nextSet)
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = t.accentOnPrimary, checkedTrackColor = t.accentPrimary)
                            )
                        }
                        HorizontalDivider(color = t.borderSubtle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Block scripts (JS) on this site", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                                Text(
                                    if (settings.blockScriptsEnabled) "Global JS block active" else "Disables JavaScript on $currentHost",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = t.textSecondary
                                )
                            }
                            Switch(
                                checked = isScriptBlockedForSite,
                                enabled = !settings.blockScriptsEnabled,
                                onCheckedChange = { blockJs ->
                                    onUpdateSettings { s ->
                                        val nextSet = if (blockJs) s.scriptBlockedHosts + currentHost else s.scriptBlockedHosts - currentHost
                                        s.copy(scriptBlockedHosts = nextSet)
                                    }
                                    onReloadPage()
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = t.accentOnPrimary, checkedTrackColor = t.accentPrimary)
                            )
                        }
                        OutlinedButton(
                            onClick = onClearSiteData,
                            border = BorderStroke(sp.hairline, t.borderSubtle),
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(sp.iconSm))
                            Spacer(Modifier.width(sp.xxs))
                            Text("Clear site cookies & cache", color = t.textPrimary)
                        }
                    }
                }
            }

            // Ad & Tracker Protection Level
            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = t.accentPrimary, modifier = Modifier.size(sp.iconSm))
                        Text("Ad & Tracker Blocking", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                    }
                    Text(adLevel.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(sp.xs),
                        verticalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        AdBlockLevel.entries.forEach { lvl ->
                            MonochromeFilterPill(
                                label = lvl.label,
                                selected = adLevel == lvl,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(
                                            adBlockLevel = lvl.name,
                                            adBlockEnabled = lvl != AdBlockLevel.OFF
                                        )
                                    }
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle, modifier = Modifier.padding(vertical = sp.xxs))
                    Text("Popup Blocking Behavior", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    Text(popupMode.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(sp.xs),
                        verticalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        PopupBlockMode.entries.forEach { pm ->
                            MonochromeFilterPill(
                                label = pm.label,
                                selected = popupMode == pm,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(
                                            popupBlockMode = pm.name,
                                            popupBlockEnabled = pm != PopupBlockMode.ALLOW_ALL
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Brave Shields & Privacy Card
            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = t.accentPrimary, modifier = Modifier.size(sp.iconSm))
                        Text("Brave Shields & Privacy", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fingerprint Protection", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                            Text(
                                "Randomizes canvas/WebGL & hides battery/CPU count",
                                style = MaterialTheme.typography.bodyMedium,
                                color = t.textSecondary
                            )
                        }
                        Switch(
                            checked = settings.fingerprintProtectionEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(fingerprintProtectionEnabled = enabled) }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = t.accentOnPrimary, checkedTrackColor = t.accentPrimary)
                        )
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Block Cookie Banners & Push Prompts", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                            Text(
                                "Hides GDPR popups & denies push notification spam",
                                style = MaterialTheme.typography.bodyMedium,
                                color = t.textSecondary
                            )
                        }
                        Switch(
                            checked = settings.cookieConsentBlockEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(cookieConsentBlockEnabled = enabled) }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = t.accentOnPrimary, checkedTrackColor = t.accentPrimary)
                        )
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Block Media Autoplay", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                            Text(
                                "Require user tap before video/audio playback starts",
                                style = MaterialTheme.typography.bodyMedium,
                                color = t.textSecondary
                            )
                        }
                        Switch(
                            checked = settings.blockAutoplayEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(blockAutoplayEnabled = enabled) }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = t.accentOnPrimary, checkedTrackColor = t.accentPrimary)
                        )
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Global Script Blocker (JS)", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                            Text(
                                "Disables JavaScript on all sites (strict anti-malware mode)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = t.textSecondary
                            )
                        }
                        Switch(
                            checked = settings.blockScriptsEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(blockScriptsEnabled = enabled) }
                                onReloadPage()
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = t.accentOnPrimary, checkedTrackColor = t.accentPrimary)
                        )
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    Text("Cookie Blocking Policy", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    Text(cookieMode.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(sp.xs),
                        verticalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        CookieBlockMode.entries.forEach { cm ->
                            MonochromeFilterPill(
                                label = cm.label,
                                selected = cookieMode == cm,
                                onClick = { onUpdateSettings { it.copy(cookieBlockMode = cm.name) } }
                            )
                        }
                    }
                }
            }

            // Custom Blocked Domains Card
            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                    Text("Custom Blocked Domains", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                    Text(
                        "Block extra ad networks or popunder hosts across every site",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(sp.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customBlockHostDraft,
                            onValueChange = { customBlockHostDraft = it },
                            label = { Text("Domain to block") },
                            placeholder = { Text("ads.example.com") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val normalized = (AdBlockEngine.extractHost(
                                    if (customBlockHostDraft.contains("://")) customBlockHostDraft.trim()
                                    else "https://${customBlockHostDraft.trim()}"
                                ) ?: customBlockHostDraft.trim().lowercase().removePrefix("www."))
                                if (normalized.contains(".")) {
                                    onUpdateSettings { s ->
                                        s.copy(customAdBlockHosts = s.customAdBlockHosts + normalized)
                                    }
                                    customBlockHostDraft = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        ) {
                            Text("Block")
                        }
                    }
                    if (settings.customAdBlockHosts.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(sp.xs),
                            verticalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            settings.customAdBlockHosts.sorted().forEach { host ->
                                Surface(
                                    color = t.bgElevated,
                                    shape = VoltExtraShapes.pill,
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .clip(VoltExtraShapes.pill)
                                        .clickable {
                                            onUpdateSettings { s ->
                                                s.copy(customAdBlockHosts = s.customAdBlockHosts - host)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = sp.sm, vertical = sp.xxs),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(sp.xxs)
                                    ) {
                                        Text(host, style = MaterialTheme.typography.labelLarge, color = t.textPrimary)
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove $host",
                                            tint = t.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // DNS-over-HTTPS (DoH) Control Card
            Surface(
                color = t.bgSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(sp.hairline, t.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = t.accentPrimary, modifier = Modifier.size(sp.iconSm))
                        Text("DNS over HTTPS (DoH)", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                    }
                    Text(dohMode.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(sp.xs),
                        verticalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        DohMode.entries.forEach { dm ->
                            MonochromeFilterPill(
                                label = dm.label,
                                selected = dohMode == dm,
                                onClick = { onUpdateSettings { it.copy(dohMode = dm.name) } }
                            )
                        }
                    }

                    if (dohMode != DohMode.OFF) {
                        HorizontalDivider(color = t.borderSubtle, modifier = Modifier.padding(vertical = sp.xxs))
                        Text("DNS Provider", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                        Text(dohProvider.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(sp.xs),
                            verticalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            DohProvider.entries.forEach { dp ->
                                MonochromeFilterPill(
                                    label = dp.label,
                                    selected = dohProvider == dp,
                                    onClick = { onUpdateSettings { it.copy(dohProvider = dp.name) } }
                                )
                            }
                        }
                        if (dohProvider == DohProvider.CUSTOM) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(sp.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customDohDraft,
                                    onValueChange = { customDohDraft = it },
                                    label = { Text("Custom DoH URL") },
                                    placeholder = { Text("https://dns.example.com/dns-query") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { onUpdateSettings { it.copy(customDohUrl = customDohDraft.trim()) } },
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
                                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                ) {
                                    Text("Save")
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = t.borderSubtle, modifier = Modifier.padding(vertical = sp.xxs))
                    Text("HTTPS Connection Mode", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    Text(httpsMode.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(sp.xs),
                        verticalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        HttpsMode.entries.forEach { hm ->
                            MonochromeFilterPill(
                                label = hm.label,
                                selected = httpsMode == hm,
                                onClick = { onUpdateSettings { it.copy(httpsMode = hm.name) } }
                            )
                        }
                    }
                }
            }

            // Brave Shred / Erase All Site Data & History
            OutlinedButton(
                onClick = onShredAllData,
                border = BorderStroke(sp.hairline, t.statusError),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = t.statusError, modifier = Modifier.size(sp.iconSm))
                Spacer(Modifier.width(sp.xs))
                Text("Shred all cookies, cache & history", color = t.statusError)
            }
        }
    }
}
