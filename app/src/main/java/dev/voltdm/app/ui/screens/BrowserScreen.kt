package dev.voltdm.app.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import dev.voltdm.app.engine.AdBlockEngine
import dev.voltdm.app.engine.BatchAndGrabber
import dev.voltdm.app.engine.SegmentedDownloadEngine
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.BrowserBookmark
import dev.voltdm.app.model.BrowserTab
import dev.voltdm.app.model.MediaKind
import dev.voltdm.app.model.SniffedMedia
import dev.voltdm.app.ui.theme.VoltExtraShapes
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSemantics
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.util.Formatters
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicReference

private val DESKTOP_UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowserScreen(
    tabs: List<BrowserTab>,
    activeTabIndex: Int,
    bookmarks: List<BrowserBookmark>,
    settings: AppSettings,
    sniffedMedia: List<SniffedMedia>,
    refreshTaskId: String?,
    navigateRequest: String?,
    initialOpenSniffer: Boolean = false,
    isExpandedWidth: Boolean = false,
    onConsumeNavigateRequest: () -> Unit,
    onConsumeOpenSniffer: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onAddTab: (incognito: Boolean) -> Unit,
    onCloseTab: (Int) -> Unit,
    onUpdateActiveTab: ((BrowserTab) -> BrowserTab) -> Unit,
    onToggleBookmark: (title: String, url: String) -> Unit,
    onRemoveBookmark: (url: String) -> Unit,
    onMediaDetected: (SniffedMedia) -> Unit,
    onDownloadMedia: (SniffedMedia) -> Unit,
    onApplyRefreshedLink: (SniffedMedia) -> Unit,
    onCancelRefreshMode: () -> Unit,
    onClearSniffed: () -> Unit,
    onToggleDarkWebCss: () -> Unit,
    onOpenMagnetUrl: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
    val sp = MaterialTheme.voltSpacing

    val activeTab = tabs.getOrNull(activeTabIndex) ?: tabs.first()
    var addressInput by remember(activeTab.id, activeTab.url) {
        mutableStateOf(if (activeTab.url == "about:voltdm") "" else activeTab.url)
    }
    var showSnifferSheet by remember { mutableStateOf(false) }
    var showTabsSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var overflowOpen by remember { mutableStateOf(false) }
    var snifferKindFilter by remember { mutableStateOf<MediaKind?>(null) }

    val webViews = remember { mutableMapOf<String, WebView>() }
    val currentWebView = webViews[activeTab.id]

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "about:voltdm"
        if (trimmed.startsWith("https://", true)) return trimmed
        if (trimmed.startsWith("http://", true)) {
            return if (trimmed.contains("localhost") || trimmed.contains("127.0.0.1")) trimmed
            else "https://${trimmed.removePrefix("http://").removePrefix("HTTP://")}"
        }
        if (trimmed.contains('.') && !trimmed.contains(' ')) return "https://$trimmed"
        return "https://duckduckgo.com/?q=${URLEncoder.encode(trimmed, "UTF-8")}"
    }

    fun navigateTo(raw: String) {
        val target = normalizeUrl(raw)
        addressInput = if (target == "about:voltdm") "" else target
        onUpdateActiveTab { it.copy(url = target) }
        if (target != "about:voltdm") {
            currentWebView?.loadUrl(target)
        }
    }

    LaunchedEffect(navigateRequest) {
        if (!navigateRequest.isNullOrBlank()) {
            navigateTo(navigateRequest)
            onConsumeNavigateRequest()
        }
    }

    LaunchedEffect(initialOpenSniffer) {
        if (initialOpenSniffer) {
            showSnifferSheet = true
            onConsumeOpenSniffer()
        }
    }

    BackHandler(enabled = currentWebView?.canGoBack() == true) {
        currentWebView?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webViews.values.forEach { wv -> runCatching { wv.destroy() } }
            webViews.clear()
        }
    }

    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.sm
    val isCurrentBookmarked = bookmarks.any { it.url == activeTab.url }

    Column(modifier = Modifier.fillMaxSize().background(cs.background)) {
        if (refreshTaskId != null) {
            Surface(color = sem.warningContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = horizontalGutter, vertical = sp.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Refreshing expired link", style = MaterialTheme.typography.labelLarge, color = sem.warning)
                        Text(
                            "Start playback or tap the link, then pick the newly captured stream.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface
                        )
                    }
                    IconButton(onClick = onCancelRefreshMode, modifier = Modifier.size(sp.touchTarget)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel link refresh", tint = cs.onSurface)
                    }
                }
            }
        }

        // Single Compact Top Omnibox
        Surface(color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sp.xs, vertical = sp.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(sp.xxs)
                ) {
                    IconButton(
                        onClick = { navigateTo("about:voltdm") },
                        modifier = Modifier.size(sp.touchTarget)
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = "Speed dial home", tint = cs.onSurface)
                    }

                    OutlinedTextField(
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        placeholder = { Text("Search or paste URL") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
                        leadingIcon = {
                            Icon(
                                imageVector = when {
                                    activeTab.isIncognito -> Icons.Rounded.VisibilityOff
                                    activeTab.url.startsWith("https://", true) -> Icons.Rounded.Lock
                                    else -> Icons.Rounded.Shield
                                },
                                contentDescription = if (activeTab.isIncognito) "Incognito tab" else "Protected browser",
                                tint = when {
                                    activeTab.isIncognito -> sem.warning
                                    activeTab.url.startsWith("https://", true) -> sem.success
                                    else -> cs.onSurfaceVariant
                                },
                                modifier = Modifier.size(sp.iconSm)
                            )
                        },
                        trailingIcon = {
                            if (activeTab.url != "about:voltdm") {
                                IconButton(
                                    onClick = { currentWebView?.reload() },
                                    modifier = Modifier.size(sp.touchTarget)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Reload page", tint = cs.onSurfaceVariant)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    Box {
                        IconButton(
                            onClick = { overflowOpen = true },
                            modifier = Modifier.size(sp.touchTarget)
                        ) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Browser menu", tint = cs.onSurface)
                        }
                        DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("New incognito tab") },
                                leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null) },
                                onClick = {
                                    overflowOpen = false
                                    onAddTab(true)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (activeTab.isDesktopUa) "Switch to mobile site" else "Request desktop site") },
                                leadingIcon = {
                                    Icon(if (activeTab.isDesktopUa) Icons.Rounded.PhoneAndroid else Icons.Rounded.Computer, contentDescription = null)
                                },
                                onClick = {
                                    overflowOpen = false
                                    val nextDesktop = !activeTab.isDesktopUa
                                    onUpdateActiveTab { it.copy(isDesktopUa = nextDesktop) }
                                    currentWebView?.settings?.userAgentString =
                                        if (nextDesktop) DESKTOP_UA else SegmentedDownloadEngine.DEFAULT_UA
                                    currentWebView?.reload()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (settings.darkWebCssEnabled) "Disable dark web filter" else "Enable dark web filter") },
                                leadingIcon = { Icon(Icons.Rounded.DarkMode, contentDescription = null) },
                                onClick = {
                                    overflowOpen = false
                                    onToggleDarkWebCss()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Bookmarks (${bookmarks.size})") },
                                leadingIcon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                                onClick = {
                                    overflowOpen = false
                                    showBookmarksSheet = true
                                }
                            )
                        }
                    }
                }

                if (activeTab.isLoading && activeTab.progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { activeTab.progress / 100f },
                        modifier = Modifier.fillMaxWidth().height(sp.xxs),
                        color = cs.primary,
                        trackColor = cs.surfaceContainerHighest
                    )
                }
            }
        }

        // Main Browser Viewport or Speed Dial
        Box(modifier = Modifier.weight(1f)) {
            if (activeTab.url == "about:voltdm") {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalGutter, vertical = sp.md),
                    verticalArrangement = Arrangement.spacedBy(sp.md)
                ) {
                    Surface(
                        color = cs.surfaceContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(sp.xs)
                            ) {
                                Icon(
                                    imageVector = if (activeTab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = if (activeTab.isIncognito) sem.warning else sem.success
                                )
                                Text(
                                    if (activeTab.isIncognito) "Incognito Privacy Tab" else "Volt Privacy Browser",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = cs.onSurface
                                )
                            }
                            Text(
                                "Tracker blocking: ${if (settings.adBlockEnabled) "Enabled (${activeTab.blockedAdsCount} blocked)" else "Disabled"} • File/content URL access locked off.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }

                    Text("Quick Links", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)

                    val shortcuts = listOf(
                        "Internet Archive" to "https://archive.org",
                        "DuckDuckGo" to "https://duckduckgo.com",
                        "Pexels Videos" to "https://www.pexels.com/videos/",
                        "Wikimedia Commons" to "https://commons.wikimedia.org",
                        "GitHub Releases" to "https://github.com",
                        "Sample Test Files" to "https://ash-speed.hetzner.com/"
                    )
                    val cols = if (isExpandedWidth) 3 else 2
                    Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        shortcuts.chunked(cols).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(sp.xs), modifier = Modifier.fillMaxWidth()) {
                                rowItems.forEach { (title, link) ->
                                    Surface(
                                        color = cs.surfaceContainerLowest,
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = sp.huge)
                                            .clip(MaterialTheme.shapes.medium)
                                            .semantics { role = Role.Button }
                                            .clickable { navigateTo(link) }
                                    ) {
                                        Box(modifier = Modifier.padding(sp.md), contentAlignment = Alignment.CenterStart) {
                                            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (bookmarks.isNotEmpty()) {
                        Text("Bookmarks", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                        bookmarks.forEach { bm ->
                            Surface(
                                color = cs.surfaceContainerLowest,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { navigateTo(bm.url) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = sp.md, vertical = sp.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(sp.sm)
                                ) {
                                    Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = cs.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(bm.url, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { onRemoveBookmark(bm.url) }, modifier = Modifier.size(sp.touchTarget)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove bookmark ${bm.title}", tint = cs.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                KeyedWebViewContainer(
                    tab = activeTab,
                    settings = settings,
                    webViews = webViews,
                    onUpdateTab = onUpdateActiveTab,
                    onMediaDetected = onMediaDetected,
                    onOpenMagnetUrl = onOpenMagnetUrl,
                    onDirectDownload = { url, ua, mime, size ->
                        val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull().orEmpty()
                        val hdrs = buildMap {
                            if (cookie.isNotBlank()) put("Cookie", cookie)
                            if (ua.isNotBlank()) put("User-Agent", ua)
                            put("Referer", activeTab.url)
                        }
                        val sniffed = SniffedMedia(
                            url = url,
                            fileName = SegmentedDownloadEngine.inferFileName(url, null, mime),
                            mimeType = mime,
                            sizeBytes = size,
                            pageTitle = activeTab.title,
                            pageUrl = activeTab.url,
                            headers = hdrs,
                            kind = BatchAndGrabber.classifyUrlKind(url, mime)
                        )
                        if (refreshTaskId != null) onApplyRefreshedLink(sniffed) else onDownloadMedia(sniffed)
                    }
                )
            }
        }

        // Thumb-Friendly Bottom Browser Toolbar (Page 5 Spec)
        Surface(color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = sp.xs, vertical = sp.xxs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { currentWebView?.goBack() },
                    enabled = activeTab.canGoBack,
                    modifier = Modifier.size(sp.touchTarget)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Browser back",
                        tint = if (activeTab.canGoBack) cs.onSurface else cs.outline
                    )
                }

                IconButton(
                    onClick = { currentWebView?.goForward() },
                    enabled = activeTab.canGoForward,
                    modifier = Modifier.size(sp.touchTarget)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Browser forward",
                        tint = if (activeTab.canGoForward) cs.onSurface else cs.outline
                    )
                }

                Surface(
                    color = cs.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .defaultMinSize(minWidth = sp.touchTarget, minHeight = sp.touchTarget)
                        .clip(MaterialTheme.shapes.small)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Open tab switcher, ${tabs.size} tabs open"
                        }
                        .clickable { showTabsSheet = true }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = sp.sm)) {
                        Text("${tabs.size}", style = VoltNumericStyles.statCounter, color = cs.onSurface)
                    }
                }

                IconButton(
                    onClick = { onToggleBookmark(activeTab.title, activeTab.url) },
                    enabled = activeTab.url.startsWith("http", true),
                    modifier = Modifier.size(sp.touchTarget)
                ) {
                    Icon(
                        imageVector = if (isCurrentBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isCurrentBookmarked) "Remove bookmark" else "Bookmark current page",
                        tint = if (isCurrentBookmarked) cs.primary else cs.onSurfaceVariant
                    )
                }

                Surface(
                    color = if (sniffedMedia.isNotEmpty()) cs.primaryContainer else cs.surfaceContainerHigh,
                    shape = VoltExtraShapes.pill,
                    modifier = Modifier
                        .defaultMinSize(minHeight = sp.touchTarget)
                        .clip(VoltExtraShapes.pill)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Open media sniffer sheet, ${sniffedMedia.size} streams detected"
                        }
                        .clickable { showSnifferSheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = sp.sm, vertical = sp.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(sp.xxs)
                    ) {
                        Icon(
                            Icons.Rounded.Radar,
                            contentDescription = null,
                            tint = if (sniffedMedia.isNotEmpty()) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            modifier = Modifier.size(sp.iconMd)
                        )
                        Text(
                            text = if (sniffedMedia.isNotEmpty()) "Media (${sniffedMedia.size})" else "Sniffer",
                            style = VoltNumericStyles.inlineMetric,
                            color = if (sniffedMedia.isNotEmpty()) cs.onPrimaryContainer else cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showSnifferSheet) {
        val filteredSniffed = remember(sniffedMedia, snifferKindFilter) {
            if (snifferKindFilter == null) sniffedMedia else sniffedMedia.filter { it.kind == snifferKindFilter }
        }
        ModalBottomSheet(
            onDismissRequest = { showSnifferSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = cs.surfaceContainerLow,
            contentColor = cs.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = sp.md)
                    .padding(bottom = sp.xl),
                verticalArrangement = Arrangement.spacedBy(sp.sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (refreshTaskId != null) "Select Fresh Link to Resume" else "Media Sniffer (${sniffedMedia.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = cs.onSurface
                        )
                        Text(
                            if (settings.adBlockEnabled) "${activeTab.blockedAdsCount} trackers filtered on active tab" else "Tracker filter paused",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                    if (sniffedMedia.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onClearSniffed(); showSnifferSheet = false },
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        ) {
                            Text("Clear")
                        }
                    }
                }

                if (sniffedMedia.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        FilterChip(
                            selected = snifferKindFilter == null,
                            onClick = { snifferKindFilter = null },
                            label = { Text("All (${sniffedMedia.size})") },
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        )
                        listOf(MediaKind.VIDEO, MediaKind.HLS, MediaKind.AUDIO, MediaKind.ARCHIVE).forEach { k ->
                            val cnt = sniffedMedia.count { it.kind == k }
                            if (cnt > 0) {
                                FilterChip(
                                    selected = snifferKindFilter == k,
                                    onClick = { snifferKindFilter = k },
                                    label = { Text("${k.badge} ($cnt)") },
                                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                )
                            }
                        }
                    }
                }

                if (filteredSniffed.isEmpty()) {
                    Surface(color = cs.surfaceContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No media streams detected yet. Play a video or open a downloadable file inside the browser.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(sp.lg)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.huge).height(sp.huge * 7),
                        verticalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        items(filteredSniffed, key = { it.id }) { item ->
                            Surface(
                                color = cs.surfaceContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(sp.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(sp.sm)
                                ) {
                                    Surface(color = cs.primaryContainer, shape = MaterialTheme.shapes.extraSmall) {
                                        Text(
                                            item.kind.badge,
                                            style = VoltNumericStyles.codeLabel,
                                            color = cs.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = sp.xs, vertical = sp.xxs)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.fileName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val meta = if (item.sizeBytes > 0L) Formatters.bytes(item.sizeBytes) else item.mimeType ?: item.url.take(44)
                                        Text(meta, style = VoltNumericStyles.inlineMetric, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Button(
                                        onClick = {
                                            showSnifferSheet = false
                                            if (refreshTaskId != null) onApplyRefreshedLink(item) else onDownloadMedia(item)
                                        },
                                        contentPadding = PaddingValues(horizontal = sp.sm, vertical = sp.xs),
                                        modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                    ) {
                                        Text(if (refreshTaskId != null) "Resume" else "Download")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTabsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTabsSheet = false },
            containerColor = cs.surfaceContainerLow,
            contentColor = cs.onSurface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = sp.md).padding(bottom = sp.xl),
                verticalArrangement = Arrangement.spacedBy(sp.sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Open Tabs (${tabs.size})", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                        OutlinedButton(
                            onClick = { onAddTab(true); showTabsSheet = false },
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        ) {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(sp.iconSm))
                            Spacer(Modifier.width(sp.xxs))
                            Text("Private")
                        }
                        Button(
                            onClick = { onAddTab(false); showTabsSheet = false },
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(sp.iconSm))
                            Spacer(Modifier.width(sp.xxs))
                            Text("New tab")
                        }
                    }
                }

                tabs.forEachIndexed { idx, tab ->
                    val selected = idx == activeTabIndex
                    Surface(
                        color = if (selected) cs.primaryContainer else cs.surfaceContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                onSelectTab(idx)
                                showTabsSheet = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = sp.md, vertical = sp.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            Icon(
                                imageVector = if (tab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                                contentDescription = null,
                                tint = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tab.title.ifBlank { "Tab ${idx + 1}" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tab.url, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(
                                onClick = { onCloseTab(idx) },
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close tab ${idx + 1}")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBookmarksSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBookmarksSheet = false },
            containerColor = cs.surfaceContainerLow,
            contentColor = cs.onSurface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = sp.md).padding(bottom = sp.xl),
                verticalArrangement = Arrangement.spacedBy(sp.sm)
            ) {
                Text("Saved Bookmarks (${bookmarks.size})", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                if (bookmarks.isEmpty()) {
                    Text("No bookmarks saved yet. Tap the bookmark icon on any page.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                } else {
                    bookmarks.forEach { bm ->
                        Surface(
                            color = cs.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable {
                                showBookmarksSheet = false
                                navigateTo(bm.url)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = sp.md, vertical = sp.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(sp.sm)
                            ) {
                                Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = cs.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(bm.url, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onRemoveBookmark(bm.url) }, modifier = Modifier.size(sp.touchTarget)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bookmark")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun KeyedWebViewContainer(
    tab: BrowserTab,
    settings: AppSettings,
    webViews: MutableMap<String, WebView>,
    onUpdateTab: ((BrowserTab) -> BrowserTab) -> Unit,
    onMediaDetected: (SniffedMedia) -> Unit,
    onOpenMagnetUrl: (String) -> Unit,
    onDirectDownload: (url: String, ua: String, mime: String?, size: Long) -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val latestMetaRef = remember(tab.id) { AtomicReference(tab.url to tab.title) }
    latestMetaRef.set(tab.url to tab.title)

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            webViews.getOrPut(tab.id) {
                WebView(ctx).apply {
                    with(this.settings) {
                        javaScriptEnabled = true
                        domStorageEnabled = !tab.isIncognito
                        allowFileAccess = false
                        allowContentAccess = false
                        mediaPlaybackRequiresUserGesture = false
                        setSupportMultipleWindows(true)
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        userAgentString = if (tab.isDesktopUa) DESKTOP_UA else SegmentedDownloadEngine.DEFAULT_UA
                    }
                    val cm = CookieManager.getInstance()
                    cm.setAcceptThirdPartyCookies(this, false)

                    setDownloadListener { dlUrl, ua, _, mime, contentLength ->
                        onDirectDownload(dlUrl, ua, mime, contentLength)
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            onUpdateTab { it.copy(progress = newProgress, isLoading = newProgress in 1..99) }
                        }

                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            if (!title.isNullOrBlank()) onUpdateTab { it.copy(title = title) }
                        }

                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?
                        ): Boolean {
                            if (settings.popupBlockEnabled) {
                                onUpdateTab { it.copy(blockedAdsCount = it.blockedAdsCount + 1) }
                                return false
                            }
                            return super.onCreateWindow(view, isDialog, isUserGesture, resultMsg)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val reqUrl = request?.url?.toString() ?: return true
                            if (reqUrl.startsWith("magnet:", ignoreCase = true)) {
                                mainHandler.post { onOpenMagnetUrl(reqUrl) }
                                return true
                            }
                            val allowed = reqUrl.startsWith("https://", ignoreCase = true) ||
                                (reqUrl.startsWith("http://", ignoreCase = true) &&
                                    (reqUrl.contains("localhost") || reqUrl.contains("127.0.0.1")))
                            return !allowed
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            if (!url.isNullOrBlank()) {
                                onUpdateTab {
                                    it.copy(
                                        url = url,
                                        isLoading = true,
                                        canGoBack = view?.canGoBack() ?: false,
                                        canGoForward = view?.canGoForward() ?: false
                                    )
                                }
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (settings.adBlockEnabled) {
                                view?.evaluateJavascript(AdBlockEngine.COSMETIC_AD_HIDE_JS, null)
                            }
                            if (settings.darkWebCssEnabled) {
                                view?.evaluateJavascript(AdBlockEngine.DARK_WEB_CSS_JS, null)
                            }
                            onUpdateTab {
                                it.copy(
                                    isLoading = false,
                                    canGoBack = view?.canGoBack() ?: false,
                                    canGoForward = view?.canGoForward() ?: false
                                )
                            }
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString() ?: return null
                            if (settings.adBlockEnabled && AdBlockEngine.isAdOrTracker(reqUrl)) {
                                mainHandler.post {
                                    onUpdateTab { it.copy(blockedAdsCount = it.blockedAdsCount + 1) }
                                }
                                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                            }
                            val (pageUrlNow, pageTitleNow) = latestMetaRef.get()
                            val reqHeaders = LinkedHashMap<String, String>()
                            request.requestHeaders?.forEach { (k, v) -> reqHeaders[k] = v }
                            if (!tab.isIncognito) {
                                runCatching { CookieManager.getInstance().getCookie(reqUrl) }.getOrNull()?.let { c ->
                                    if (c.isNotBlank()) reqHeaders["Cookie"] = c
                                }
                            }
                            val accept = request.requestHeaders?.get("Accept")
                            AdBlockEngine.detectSniffedMedia(
                                url = reqUrl,
                                mimeType = accept,
                                contentLength = -1L,
                                pageUrl = pageUrlNow,
                                pageTitle = pageTitleNow,
                                headers = reqHeaders
                            )?.let { media ->
                                mainHandler.post { onMediaDetected(media) }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }
                    }

                    if (tab.url.startsWith("http", ignoreCase = true)) {
                        loadUrl(tab.url)
                    }
                }
            }
        },
        update = { wv ->
            if (tab.url.startsWith("http", ignoreCase = true) && wv.url != tab.url && !tab.isLoading) {
                wv.loadUrl(tab.url)
            }
        }
    )
}
