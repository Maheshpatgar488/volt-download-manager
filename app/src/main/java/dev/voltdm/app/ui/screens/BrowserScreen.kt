package dev.voltdm.app.ui.screens

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.voltdm.app.engine.AdBlockEngine
import dev.voltdm.app.engine.BatchAndGrabber
import dev.voltdm.app.engine.SearchSuggestionEngine
import dev.voltdm.app.engine.SegmentedDownloadEngine
import dev.voltdm.app.model.AdBlockLevel
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.BrowserBookmark
import dev.voltdm.app.model.BrowserHistoryEntry
import dev.voltdm.app.model.BrowserTab
import dev.voltdm.app.model.CookieBlockMode
import dev.voltdm.app.model.DohMode
import dev.voltdm.app.model.DohProvider
import dev.voltdm.app.model.HttpsMode
import dev.voltdm.app.model.MediaKind
import dev.voltdm.app.model.PendingPopupRequest
import dev.voltdm.app.model.PopupBlockMode
import dev.voltdm.app.model.SearchEngine
import dev.voltdm.app.model.SniffedMedia
import dev.voltdm.app.ui.components.MonochromeFilterPill
import dev.voltdm.app.ui.theme.VoltExtraShapes
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.ui.theme.voltTokens
import dev.voltdm.app.util.Formatters
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicReference

private val DESKTOP_UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private data class LongPressTarget(
    val url: String,
    val isImage: Boolean
)

private class TabCallbackBridge(
    var settings: AppSettings,
    var refreshTaskId: String?,
    var tabUrl: String,
    var tabIncognito: Boolean,
    var readerModeEnabled: Boolean,
    var onUpdateTab: ((BrowserTab) -> BrowserTab) -> Unit,
    var onNavigateInTab: (String) -> Unit,
    var onOpenPopupInNewTab: (String) -> Unit,
    var onRequestPopupPermission: (PendingPopupRequest) -> Unit,
    var onLongPressLink: (LongPressTarget) -> Unit,
    var onRecordHistory: (title: String, url: String) -> Unit,
    var onMediaDetected: (SniffedMedia) -> Unit,
    var onOpenMagnetUrl: (String) -> Unit,
    var onDirectDownload: (url: String, ua: String, contentDisposition: String?, mime: String?, size: Long) -> Unit
)

private class VoltWebViewHolder(
    var lastNavigationSerial: Long,
    val bridge: TabCallbackBridge
)

private class VoltMediaBridge(
    private val mainHandler: Handler,
    private val holder: VoltWebViewHolder
) {
    @JavascriptInterface
    fun onDomMediaFound(url: String?, mimeType: String?) {
        val cleanUrl = url?.trim() ?: return
        if (!cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true)) return
        if (AdBlockEngine.isAdOrTracker(cleanUrl, holder.bridge.settings.customAdBlockHosts)) return
        val detected = AdBlockEngine.detectSniffedMedia(
            url = cleanUrl,
            mimeType = mimeType,
            contentLength = -1L,
            pageUrl = holder.bridge.tabUrl,
            pageTitle = holder.bridge.tabUrl,
            headers = buildMap {
                put("Referer", holder.bridge.tabUrl)
                if (!holder.bridge.tabIncognito) {
                    runCatching { CookieManager.getInstance().getCookie(cleanUrl) }.getOrNull()?.let { c ->
                        if (c.isNotBlank()) put("Cookie", c)
                    }
                }
            }
        ) ?: SniffedMedia(
            url = cleanUrl,
            fileName = SegmentedDownloadEngine.inferFileName(cleanUrl, null, mimeType ?: "video/mp4"),
            mimeType = mimeType ?: "video/mp4",
            sizeBytes = -1L,
            pageTitle = holder.bridge.tabUrl,
            pageUrl = holder.bridge.tabUrl,
            headers = mapOf("Referer" to holder.bridge.tabUrl),
            kind = if (cleanUrl.contains(".m3u8", true)) MediaKind.HLS else MediaKind.VIDEO
        )
        mainHandler.post {
            holder.bridge.onMediaDetected(detected)
        }
    }
}

private fun captureWebViewThumbnail(webView: WebView?): Bitmap? {
    if (webView == null || webView.width <= 0 || webView.height <= 0) return null
    return runCatching {
        val targetW = 360
        val targetH = ((webView.height.toFloat() / webView.width.toFloat()) * targetW)
            .toInt()
            .coerceIn(180, 420)
        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
        val canvas = Canvas(bmp)
        val scale = targetW.toFloat() / webView.width.toFloat()
        canvas.scale(scale, scale)
        canvas.translate(-webView.scrollX.toFloat(), -webView.scrollY.toFloat())
        webView.draw(canvas)
        bmp
    }.getOrNull()
}

/**
 * Full Firefox-class Browser inside VoltDM:
 * - Multi-engine Awesomebar + Live OpenSearch Suggestions + "This time, search with:" bar
 * - Firefox Visual Tab Tray Grid (Private / Normal / Bookmarks / History + live thumbnails)
 * - Ad & Tracker Blocker (Off / Standard / Aggressive + per-site whitelist)
 * - Smart Popup Blocker (Auto-blocks ad popups; asks Allow once / Always for movie & download links)
 * - Encrypted DNS-over-HTTPS (DoH) via Cloudflare/Google/Quad9/AdGuard/ControlD/Custom
 * - Find in Page, Desktop UA, Dark Web CSS, HTTPS-First + HTTP fallback, and 1DM+ Media Sniffer
 */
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
    history: List<BrowserHistoryEntry> = emptyList(),
    retainedWebViews: MutableMap<String, WebView>? = null,
    retainedThumbnails: MutableMap<String, Bitmap>? = null,
    httpClient: OkHttpClient? = null,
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
    onOpenMagnetUrl: (String) -> Unit,
    onUpdateSettings: (((AppSettings) -> AppSettings) -> Unit)? = null,
    onOpenTabWithUrl: ((url: String, incognito: Boolean) -> Unit)? = null,
    onCloseAllTabs: ((incognitoOnly: Boolean) -> Unit)? = null,
    onRecordHistory: ((title: String, url: String) -> Unit)? = null,
    onClearHistory: (() -> Unit)? = null
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val activeTab = tabs.getOrNull(activeTabIndex) ?: tabs.first()
    val defaultEngine = remember(settings.defaultSearchEngine) {
        SearchEngine.fromKey(settings.defaultSearchEngine)
    }
    var sessionEngine by remember(settings.defaultSearchEngine) {
        mutableStateOf(defaultEngine)
    }

    var isSearchEditing by remember(activeTab.id) { mutableStateOf(false) }
    var searchField by remember(activeTab.id) { mutableStateOf(TextFieldValue("")) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var enginePickerOpen by remember { mutableStateOf(false) }
    var clipboardUrlCandidate by remember { mutableStateOf<String?>(null) }

    var showTabTray by remember { mutableStateOf(false) }
    var initialTraySection by remember { mutableStateOf(TabTraySection.NORMAL) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var showSnifferSheet by remember { mutableStateOf(false) }
    var overflowOpen by remember { mutableStateOf(false) }
    var snifferKindFilter by remember { mutableStateOf<MediaKind?>(null) }

    // Find in Page state
    var findInPageOpen by remember(activeTab.id) { mutableStateOf(false) }
    var findQuery by remember(activeTab.id) { mutableStateOf("") }
    var findActiveIdx by remember(activeTab.id) { mutableIntStateOf(0) }
    var findTotalMatches by remember(activeTab.id) { mutableIntStateOf(0) }

    // Smart popup prompt queue & long-press context sheet
    var pendingPopup by remember { mutableStateOf<PendingPopupRequest?>(null) }
    var longPressTarget by remember { mutableStateOf<LongPressTarget?>(null) }

    val ownWebViews = retainedWebViews == null
    val webViews = retainedWebViews ?: remember { mutableMapOf() }
    val thumbnails = retainedThumbnails ?: remember { mutableMapOf() }
    val currentWebView = webViews[activeTab.id]
    val searchFocusRequester = remember { FocusRequester() }
    val suggestionClient = remember(httpClient) { httpClient ?: OkHttpClient() }

    val quickLinks = remember {
        listOf(
            "Google" to "https://www.google.com",
            "Brave" to "https://search.brave.com",
            "DuckDuckGo" to "https://duckduckgo.com",
            "YouTube" to "https://www.youtube.com",
            "Wikipedia" to "https://en.wikipedia.org",
            "Internet Archive" to "https://archive.org",
            "GitHub" to "https://github.com"
        )
    }

    val adLevel = AdBlockLevel.fromKey(settings.adBlockLevel)
    val dohMode = DohMode.fromKey(settings.dohMode)
    val dohProvider = DohProvider.fromKey(settings.dohProvider)
    val httpsMode = HttpsMode.fromKey(settings.httpsMode)

    fun selectDefaultEngine(engine: SearchEngine) {
        sessionEngine = engine
        onUpdateSettings?.invoke { it.copy(defaultSearchEngine = engine.name) }
    }

    fun resolveForHttpsMode(raw: String, engine: SearchEngine): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("about:voltdm", true)) return "about:voltdm"
        if (trimmed.startsWith("magnet:", true)) return trimmed
        if (trimmed.startsWith("http://", true)) {
            val host = trimmed.removePrefix("http://").removePrefix("HTTP://").substringBefore('/').substringBefore(':')
            val isLocal = host.equals("localhost", true) || host == "127.0.0.1" || host == "10.0.2.2"
            return if (isLocal || httpsMode != HttpsMode.STRICT) trimmed else "https://" + trimmed.substring(7)
        }
        return SearchSuggestionEngine.resolveInput(trimmed, engine)
    }

    fun navigateTo(raw: String, engine: SearchEngine = sessionEngine) {
        val target = resolveForHttpsMode(raw, engine)
        isSearchEditing = false
        findInPageOpen = false
        pendingPopup = null
        longPressTarget = null
        keyboardController?.hide()
        if (target.startsWith("magnet:", ignoreCase = true)) {
            onOpenMagnetUrl(target)
            return
        }
        if (target == "about:voltdm") {
            currentWebView?.stopLoading()
            onUpdateActiveTab {
                it.copy(
                    url = "about:voltdm",
                    title = if (it.isIncognito) "Private Tab" else "Speed Dial",
                    readerModeEnabled = false,
                    isLoading = false,
                    progress = 0,
                    errorMessage = null
                )
            }
        } else {
            onUpdateActiveTab {
                it.copy(
                    url = target,
                    readerModeEnabled = false,
                    isLoading = true,
                    progress = 10,
                    errorMessage = null,
                    navigationSerial = it.navigationSerial + 1L
                )
            }
        }
    }

    fun openUrlInNewTab(url: String, incognito: Boolean) {
        captureWebViewThumbnail(currentWebView)?.let { bmp -> thumbnails[activeTab.id] = bmp }
        if (onOpenTabWithUrl != null) {
            onOpenTabWithUrl(url, incognito)
        } else {
            navigateTo(url)
        }
    }

    fun openTabTray(section: TabTraySection = if (activeTab.isIncognito) TabTraySection.PRIVATE else TabTraySection.NORMAL) {
        if (activeTab.url != "about:voltdm") {
            captureWebViewThumbnail(currentWebView)?.let { bmp -> thumbnails[activeTab.id] = bmp }
        }
        initialTraySection = section
        showTabTray = true
    }

    fun openSearchEditor(prefill: String? = null) {
        val initialText = prefill ?: if (activeTab.url == "about:voltdm") "" else activeTab.url
        searchField = TextFieldValue(
            text = initialText,
            selection = TextRange(0, initialText.length)
        )
        sessionEngine = defaultEngine
        isSearchEditing = true
        val cm = context.getSystemService(ClipboardManager::class.java)
        val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
        clipboardUrlCandidate = BatchAndGrabber.extractLinksFromText(clipText).firstOrNull()
    }

    LaunchedEffect(isSearchEditing) {
        if (isSearchEditing) {
            delay(40)
            runCatching { searchFocusRequester.requestFocus() }
        } else {
            suggestions = emptyList()
        }
    }

    LaunchedEffect(isSearchEditing, searchField.text, sessionEngine, settings.searchSuggestionsEnabled, activeTab.isIncognito) {
        if (!isSearchEditing || !settings.searchSuggestionsEnabled || activeTab.isIncognito) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        val query = searchField.text.trim()
        if (query.length < 2 || SearchSuggestionEngine.looksLikeUrl(query)) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(220)
        suggestions = SearchSuggestionEngine.fetchSuggestions(suggestionClient, sessionEngine, query)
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

    BackHandler(enabled = showTabTray || findInPageOpen || isSearchEditing || currentWebView?.canGoBack() == true) {
        when {
            showTabTray -> showTabTray = false
            findInPageOpen -> {
                findInPageOpen = false
                findQuery = ""
                currentWebView?.clearMatches()
            }
            isSearchEditing -> {
                isSearchEditing = false
                keyboardController?.hide()
            }
            else -> currentWebView?.goBack()
        }
    }

    if (ownWebViews) {
        DisposableEffect(Unit) {
            onDispose {
                webViews.values.forEach { wv -> runCatching { wv.destroy() } }
                webViews.clear()
            }
        }
    }

    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.sm
    val isCurrentBookmarked = bookmarks.any { it.url == activeTab.url }

    Box(modifier = Modifier.fillMaxSize().background(t.bgCanvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (refreshTaskId != null) {
                Surface(color = t.warningContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = horizontalGutter, vertical = sp.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Refreshing expired link", style = MaterialTheme.typography.labelLarge, color = t.statusWarning)
                            Text(
                                "Start playback or tap the link, then pick the newly captured stream.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = t.textPrimary
                            )
                        }
                        IconButton(onClick = onCancelRefreshMode, modifier = Modifier.size(sp.touchTarget)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel link refresh", tint = t.textPrimary)
                        }
                    }
                }
            }

            // Top Firefox-Style Address & Shield Bar
            Surface(color = t.bgCanvas, modifier = Modifier.fillMaxWidth()) {
                Column {
                    if (isSearchEditing) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = sp.xs, vertical = sp.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.xxs)
                        ) {
                            IconButton(
                                onClick = {
                                    isSearchEditing = false
                                    keyboardController?.hide()
                                },
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close search", tint = t.textPrimary)
                            }

                            Box {
                                Surface(
                                    color = t.bgElevated,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = sp.touchTarget, minHeight = sp.touchTarget)
                                        .clip(MaterialTheme.shapes.small)
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = "Select search engine, currently ${sessionEngine.label}"
                                        }
                                        .clickable { enginePickerOpen = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = sp.sm),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            sessionEngine.badge,
                                            style = VoltNumericStyles.codeLabel,
                                            color = t.accentPrimary
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = enginePickerOpen,
                                    onDismissRequest = { enginePickerOpen = false }
                                ) {
                                    SearchEngine.entries.forEach { engine ->
                                        DropdownMenuItem(
                                            text = { Text("${engine.badge} · ${engine.label}") },
                                            leadingIcon = {
                                                if (engine == sessionEngine) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = t.accentPrimary)
                                                } else {
                                                    Icon(Icons.Rounded.Search, contentDescription = null)
                                                }
                                            },
                                            onClick = {
                                                enginePickerOpen = false
                                                selectDefaultEngine(engine)
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = searchField,
                                onValueChange = { searchField = it },
                                placeholder = { Text("Search ${sessionEngine.label} or enter URL") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Search
                                ),
                                keyboardActions = KeyboardActions(
                                    onSearch = { navigateTo(searchField.text, sessionEngine) }
                                ),
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (searchField.text.isNotEmpty()) {
                                            IconButton(
                                                onClick = { searchField = TextFieldValue("") },
                                                modifier = Modifier.size(sp.touchTarget)
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Clear search input", tint = t.textSecondary)
                                            }
                                        }
                                        IconButton(
                                            onClick = { navigateTo(searchField.text, sessionEngine) },
                                            modifier = Modifier.size(sp.touchTarget)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Search or open URL", tint = t.accentPrimary)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(searchFocusRequester)
                            )
                        }
                    } else {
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
                                Icon(Icons.Rounded.Home, contentDescription = "Speed dial home", tint = t.textPrimary)
                            }

                            Surface(
                                color = t.bgSurface,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(sp.hairline, t.borderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = sp.touchTarget)
                                    .clip(MaterialTheme.shapes.small)
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = "Search ${defaultEngine.label} or enter address"
                                    }
                                    .clickable { openSearchEditor() }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = sp.xxs, end = sp.xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(sp.xxs)
                                ) {
                                    // Interactive Tracking Protection / Shield button
                                    IconButton(
                                        onClick = { showShieldSheet = true },
                                        modifier = Modifier.size(sp.touchTarget)
                                    ) {
                                        if (activeTab.url == "about:voltdm") {
                                            Surface(color = t.bgElevated, shape = MaterialTheme.shapes.extraSmall) {
                                                Text(
                                                    text = defaultEngine.badge,
                                                    style = VoltNumericStyles.codeLabel,
                                                    color = t.accentPrimary,
                                                    modifier = Modifier.padding(horizontal = sp.xs, vertical = sp.xxs)
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = when {
                                                    activeTab.isIncognito -> Icons.Rounded.VisibilityOff
                                                    activeTab.url.startsWith("https://", true) -> Icons.Rounded.Shield
                                                    else -> Icons.Rounded.Public
                                                },
                                                contentDescription = "Site tracking protection and DoH controls",
                                                tint = when {
                                                    activeTab.isIncognito -> t.statusWarning
                                                    adLevel == AdBlockLevel.OFF -> t.textSecondary
                                                    activeTab.url.startsWith("https://", true) -> t.statusComplete
                                                    else -> t.statusWarning
                                                },
                                                modifier = Modifier.size(sp.iconSm)
                                            )
                                        }
                                    }

                                    val barLabel = if (activeTab.url == "about:voltdm") {
                                        "Search ${defaultEngine.label} or paste URL"
                                    } else {
                                        SearchSuggestionEngine.displayHostOrUrl(activeTab.url)
                                    }
                                    Text(
                                        text = barLabel,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (activeTab.url == "about:voltdm") t.textSecondary else t.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (activeTab.url != "about:voltdm") {
                                        IconButton(
                                            onClick = {
                                                if (activeTab.isLoading) {
                                                    currentWebView?.stopLoading()
                                                    onUpdateActiveTab { it.copy(isLoading = false, progress = 0) }
                                                } else {
                                                    onUpdateActiveTab { it.copy(errorMessage = null, isLoading = true, progress = 10) }
                                                    currentWebView?.reload()
                                                }
                                            },
                                            modifier = Modifier.size(sp.touchTarget)
                                        ) {
                                            Icon(
                                                imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                                contentDescription = if (activeTab.isLoading) "Stop loading" else "Reload page",
                                                tint = t.textSecondary,
                                                modifier = Modifier.size(sp.iconSm)
                                            )
                                        }
                                    }
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { overflowOpen = true },
                                    modifier = Modifier.size(sp.touchTarget)
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Browser menu", tint = t.textPrimary)
                                }
                                DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("New tab") },
                                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                        onClick = {
                                            overflowOpen = false
                                            captureWebViewThumbnail(currentWebView)?.let { thumbnails[activeTab.id] = it }
                                            onAddTab(false)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("New private tab") },
                                        leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null) },
                                        onClick = {
                                            overflowOpen = false
                                            captureWebViewThumbnail(currentWebView)?.let { thumbnails[activeTab.id] = it }
                                            onAddTab(true)
                                        }
                                    )
                                    if (activeTab.url != "about:voltdm") {
                                        DropdownMenuItem(
                                            text = { Text("Find in page") },
                                            leadingIcon = { Icon(Icons.Rounded.FindInPage, contentDescription = null) },
                                            onClick = {
                                                overflowOpen = false
                                                findInPageOpen = true
                                                currentWebView?.setFindListener { activeOrdinal, count, _ ->
                                                    findActiveIdx = if (count > 0) activeOrdinal + 1 else 0
                                                    findTotalMatches = count
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (activeTab.readerModeEnabled) "Exit reader mode" else "Reader mode") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null) },
                                            onClick = {
                                                overflowOpen = false
                                                val nextReader = !activeTab.readerModeEnabled
                                                onUpdateActiveTab { it.copy(readerModeEnabled = nextReader) }
                                                if (nextReader) {
                                                    currentWebView?.evaluateJavascript(
                                                        AdBlockEngine.readerModeJs(!settings.useLightTheme),
                                                        null
                                                    )
                                                } else {
                                                    currentWebView?.reload()
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Share page URL") },
                                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                            onClick = {
                                                overflowOpen = false
                                                val send = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, activeTab.url)
                                                    putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                                                }
                                                runCatching { context.startActivity(Intent.createChooser(send, "Share URL")) }
                                            }
                                        )
                                    }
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
                                        text = { Text("AdBlock (${adLevel.label}) & DoH DNS") },
                                        leadingIcon = { Icon(Icons.Rounded.Dns, contentDescription = null) },
                                        onClick = {
                                            overflowOpen = false
                                            showShieldSheet = true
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
                                            openTabTray(TabTraySection.BOOKMARKS)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("History (${history.size})") },
                                        leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                        onClick = {
                                            overflowOpen = false
                                            openTabTray(TabTraySection.HISTORY)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Firefox-style Find-in-Page Bar
                    if (findInPageOpen && activeTab.url != "about:voltdm") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(t.bgElevated)
                                .padding(horizontal = sp.sm, vertical = sp.xxs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            OutlinedTextField(
                                value = findQuery,
                                onValueChange = { q ->
                                    findQuery = q
                                    if (q.isEmpty()) {
                                        currentWebView?.clearMatches()
                                        findActiveIdx = 0
                                        findTotalMatches = 0
                                    } else {
                                        currentWebView?.findAllAsync(q)
                                    }
                                },
                                placeholder = { Text("Find in page") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$findActiveIdx/$findTotalMatches",
                                style = VoltNumericStyles.inlineMetric,
                                color = t.textSecondary
                            )
                            IconButton(
                                onClick = { currentWebView?.findNext(false) },
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match")
                            }
                            IconButton(
                                onClick = { currentWebView?.findNext(true) },
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match")
                            }
                            IconButton(
                                onClick = {
                                    findInPageOpen = false
                                    findQuery = ""
                                    currentWebView?.clearMatches()
                                },
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close find in page")
                            }
                        }
                    }

                    if (activeTab.isLoading && activeTab.progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { activeTab.progress / 100f },
                            modifier = Modifier.fillMaxWidth().height(sp.progressThin),
                            color = t.statusDownloading,
                            trackColor = t.statusDownloadingTrack
                        )
                    }
                    HorizontalDivider(thickness = sp.hairline, color = t.borderSubtle)
                }
            }

            // Main Viewport: Awesomebar OR Speed Dial Home OR Live WebView
            Box(modifier = Modifier.weight(1f)) {
                if (isSearchEditing) {
                    AwesomebarSearchOverlay(
                        query = searchField.text,
                        activeEngine = sessionEngine,
                        defaultEngine = defaultEngine,
                        isIncognito = activeTab.isIncognito,
                        suggestionsEnabled = settings.searchSuggestionsEnabled,
                        suggestions = suggestions,
                        bookmarks = bookmarks,
                        quickLinks = quickLinks,
                        clipboardCandidate = clipboardUrlCandidate,
                        horizontalGutter = horizontalGutter,
                        onSelectEngine = { engine ->
                            if (searchField.text.isNotBlank()) {
                                navigateTo(searchField.text, engine)
                            } else {
                                selectDefaultEngine(engine)
                            }
                        },
                        onSetDefaultEngine = { engine -> selectDefaultEngine(engine) },
                        onFillQuery = { text ->
                            searchField = TextFieldValue(text = text, selection = TextRange(text.length))
                        },
                        onNavigate = { target, engine -> navigateTo(target, engine) }
                    )
                } else if (activeTab.url == "about:voltdm") {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = horizontalGutter, vertical = sp.md),
                        verticalArrangement = Arrangement.spacedBy(sp.md)
                    ) {
                        // Privacy & DoH status card
                        Surface(
                            color = t.bgSurface,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(sp.hairline, t.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { showShieldSheet = true }
                        ) {
                            Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                                    ) {
                                        Icon(
                                            imageVector = if (activeTab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = if (activeTab.isIncognito) t.statusWarning else t.statusComplete
                                        )
                                        Text(
                                            if (activeTab.isIncognito) "Incognito Privacy Tab" else "Volt Privacy Browser",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = t.textPrimary
                                        )
                                    }
                                    Text("Configure", style = MaterialTheme.typography.labelLarge, color = t.accentPrimary)
                                }
                                val dnsLabel = if (dohMode == DohMode.OFF) "ISP DNS" else "${dohProvider.label} (${dohMode.label})"
                                Text(
                                    "AdBlock: ${adLevel.label} (${activeTab.blockedAdsCount} blocked) • DoH: $dnsLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = t.textSecondary
                                )
                            }
                        }

                        // Firefox-Style Search Hero + Engine Selector Strip
                        Surface(
                            color = t.bgSurface,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(sp.hairline, t.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Search Engine", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                                    Text(
                                        defaultEngine.label,
                                        style = VoltNumericStyles.inlineMetric,
                                        color = t.accentPrimary
                                    )
                                }

                                Surface(
                                    color = t.bgElevated,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = sp.touchTarget)
                                        .clip(MaterialTheme.shapes.small)
                                        .semantics { role = Role.Button }
                                        .clickable { openSearchEditor("") }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = sp.sm, vertical = sp.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(sp.sm)
                                    ) {
                                        Surface(color = t.bgSurface, shape = MaterialTheme.shapes.extraSmall) {
                                            Text(
                                                defaultEngine.badge,
                                                style = VoltNumericStyles.codeLabel,
                                                color = t.accentPrimary,
                                                modifier = Modifier.padding(horizontal = sp.xs, vertical = sp.xxs)
                                            )
                                        }
                                        Text(
                                            "Search ${defaultEngine.label} or enter web address",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = t.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Rounded.Search, contentDescription = null, tint = t.accentPrimary)
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(sp.xs)
                                ) {
                                    SearchEngine.entries.forEach { engine ->
                                        MonochromeFilterPill(
                                            label = "${engine.badge} · ${engine.label}",
                                            selected = engine == defaultEngine,
                                            onClick = { selectDefaultEngine(engine) }
                                        )
                                    }
                                }
                            }
                        }

                        Text("Quick Links", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)

                        val cols = if (isExpandedWidth) 3 else 2
                        Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                            quickLinks.chunked(cols).forEach { rowItems ->
                                Row(horizontalArrangement = Arrangement.spacedBy(sp.xs), modifier = Modifier.fillMaxWidth()) {
                                    rowItems.forEach { (title, link) ->
                                        Surface(
                                            color = t.bgSurface,
                                            shape = MaterialTheme.shapes.medium,
                                            border = BorderStroke(sp.hairline, t.borderSubtle),
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = sp.huge)
                                                .clip(MaterialTheme.shapes.medium)
                                                .semantics { role = Role.Button }
                                                .clickable { navigateTo(link) }
                                        ) {
                                            Box(modifier = Modifier.padding(sp.md), contentAlignment = Alignment.CenterStart) {
                                                Text(title, style = MaterialTheme.typography.titleMedium, color = t.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (bookmarks.isNotEmpty()) {
                            Text("Bookmarks", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                            bookmarks.forEach { bm ->
                                Surface(
                                    color = t.bgSurface,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(sp.hairline, t.borderSubtle),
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
                                        Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = t.textPrimary)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bm.title, style = MaterialTheme.typography.titleMedium, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(bm.url, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { onRemoveBookmark(bm.url) }, modifier = Modifier.size(sp.touchTarget)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove bookmark ${bm.title}", tint = t.textSecondary)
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
                        refreshTaskId = refreshTaskId,
                        webViews = webViews,
                        onUpdateTab = onUpdateActiveTab,
                        onNavigateInTab = { url -> navigateTo(url) },
                        onOpenPopupInNewTab = { url -> openUrlInNewTab(url, activeTab.isIncognito) },
                        onRequestPopupPermission = { req -> pendingPopup = req },
                        onLongPressLink = { target -> longPressTarget = target },
                        onRecordHistory = { title, url ->
                            if (!activeTab.isIncognito) {
                                onRecordHistory?.invoke(title, url)
                            }
                        },
                        onMediaDetected = onMediaDetected,
                        onOpenMagnetUrl = onOpenMagnetUrl,
                        onDirectDownload = { url, ua, contentDisposition, mime, size ->
                            val cookie = if (activeTab.isIncognito) "" else {
                                runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull().orEmpty()
                            }
                            val hdrs = buildMap {
                                if (cookie.isNotBlank()) put("Cookie", cookie)
                                if (ua.isNotBlank()) put("User-Agent", ua)
                                put("Referer", activeTab.url)
                            }
                            val sniffed = SniffedMedia(
                                url = url,
                                fileName = SegmentedDownloadEngine.inferFileName(url, contentDisposition, mime),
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

                    val err = activeTab.errorMessage
                    if (err != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(t.bgCanvas)
                                .padding(horizontal = horizontalGutter, vertical = sp.xl),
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
                                    verticalArrangement = Arrangement.spacedBy(sp.sm)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                                    ) {
                                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = t.statusError)
                                        Text("Page failed to load", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                                    }
                                    Text(err, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                                    Text(activeTab.url, style = VoltNumericStyles.inlineMetric, color = t.textTertiary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(sp.xs), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = { navigateTo(activeTab.url) },
                                            colors = ButtonDefaults.buttonColors(containerColor = t.accentPrimary, contentColor = t.accentOnPrimary),
                                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.touchTarget)
                                        ) {
                                            Text("Retry")
                                        }
                                        OutlinedButton(
                                            onClick = { showShieldSheet = true },
                                            border = BorderStroke(sp.hairline, t.borderSubtle),
                                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = sp.touchTarget)
                                        ) {
                                            Text("DNS / DoH", color = t.textPrimary)
                                        }
                                    }
                                    if (activeTab.url.startsWith("https://", true) && httpsMode != HttpsMode.STRICT) {
                                        OutlinedButton(
                                            onClick = { navigateTo("http://" + activeTab.url.substring(8)) },
                                            border = BorderStroke(sp.hairline, t.borderSubtle),
                                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                                        ) {
                                            Text("Try HTTP fallback", color = t.textPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating accent-primary badge pill when streams/media are captured
                if (!isSearchEditing && sniffedMedia.isNotEmpty()) {
                    ExtendedFloatingActionButton(
                        onClick = { showSnifferSheet = true },
                        containerColor = t.accentPrimary,
                        contentColor = t.accentOnPrimary,
                        shape = VoltExtraShapes.pill,
                        icon = { Icon(Icons.Rounded.Radar, contentDescription = null) },
                        text = { Text("${sniffedMedia.size} Media Detected", maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                start = sp.md,
                                end = sp.md,
                                bottom = if (pendingPopup != null) 88.dp else sp.md
                            )
                    )
                }

                // Smart Popup Blocker Permission Banner ("Only allow when required for movie/video downloads")
                pendingPopup?.let { req ->
                    Surface(
                        color = t.bgElevated,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(sp.hairline, t.accentPrimary),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = sp.sm, vertical = sp.xs)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = sp.sm, vertical = sp.xs),
                            verticalArrangement = Arrangement.spacedBy(sp.xxs)
                        ) {
                            Text(
                                text = "Popup blocked from ${req.sourceHost}",
                                style = MaterialTheme.typography.labelLarge,
                                color = t.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = req.targetUrl,
                                style = VoltNumericStyles.inlineMetric,
                                color = t.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = {
                                    onUpdateActiveTab { it.copy(blockedPopupsCount = it.blockedPopupsCount + 1) }
                                    pendingPopup = null
                                }) {
                                    Text("Block", color = t.textSecondary)
                                }
                                TextButton(onClick = {
                                    val url = req.targetUrl
                                    pendingPopup = null
                                    openUrlInNewTab(url, activeTab.isIncognito)
                                }) {
                                    Text("Allow once", color = t.accentPrimary)
                                }
                                Button(
                                    onClick = {
                                        val host = req.sourceHost
                                        val url = req.targetUrl
                                        onUpdateSettings?.invoke { s ->
                                            s.copy(popupAllowedHosts = s.popupAllowedHosts + host)
                                        }
                                        pendingPopup = null
                                        openUrlInNewTab(url, activeTab.isIncognito)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = t.accentPrimary,
                                        contentColor = t.accentOnPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = sp.sm, vertical = sp.xxs),
                                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                ) {
                                    Text("Always allow")
                                }
                            }
                        }
                    }
                }
            }

            // Thumb-Friendly Bottom Browser Toolbar
            Surface(color = t.bgCanvas, modifier = Modifier.fillMaxWidth()) {
                Column {
                    HorizontalDivider(thickness = sp.hairline, color = t.borderSubtle)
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
                                tint = if (activeTab.canGoBack) t.textPrimary else t.textTertiary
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
                                tint = if (activeTab.canGoForward) t.textPrimary else t.textTertiary
                            )
                        }

                        Surface(
                            color = t.bgElevated,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(sp.hairline, t.borderSubtle),
                            modifier = Modifier
                                .defaultMinSize(minWidth = sp.touchTarget, minHeight = sp.touchTarget)
                                .clip(MaterialTheme.shapes.small)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "Open tab switcher, ${tabs.size} tabs open"
                                }
                                .clickable { openTabTray() }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = sp.sm)) {
                                Text("${tabs.size}", style = VoltNumericStyles.statCounter, color = t.textPrimary)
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
                                tint = if (isCurrentBookmarked) t.accentPrimary else t.textSecondary
                            )
                        }

                        Surface(
                            color = if (sniffedMedia.isNotEmpty()) t.accentPrimary else t.bgElevated,
                            shape = VoltExtraShapes.pill,
                            border = if (sniffedMedia.isNotEmpty()) null else BorderStroke(sp.hairline, t.borderSubtle),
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
                                    tint = if (sniffedMedia.isNotEmpty()) t.accentOnPrimary else t.textPrimary,
                                    modifier = Modifier.size(sp.iconMd)
                                )
                                Text(
                                    text = if (sniffedMedia.isNotEmpty()) "Media (${sniffedMedia.size})" else "Sniffer",
                                    style = VoltNumericStyles.inlineMetric,
                                    color = if (sniffedMedia.isNotEmpty()) t.accentOnPrimary else t.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-Screen Firefox Visual Tab Tray Overlay
        if (showTabTray) {
            FirefoxTabTrayOverlay(
                tabs = tabs,
                activeTabIndex = activeTabIndex,
                thumbnails = thumbnails,
                bookmarks = bookmarks,
                history = history,
                isExpandedWidth = isExpandedWidth,
                initialSection = initialTraySection,
                onDismiss = { showTabTray = false },
                onSelectTab = onSelectTab,
                onAddTab = onAddTab,
                onCloseTab = { idx ->
                    tabs.getOrNull(idx)?.id?.let { id -> thumbnails.remove(id) }
                    onCloseTab(idx)
                },
                onCloseAllTabs = { incOnly ->
                    tabs.filter { it.isIncognito == incOnly }.forEach { thumbnails.remove(it.id) }
                    if (onCloseAllTabs != null) {
                        onCloseAllTabs(incOnly)
                    } else {
                        tabs.indices.reversed().forEach { idx ->
                            if (tabs[idx].isIncognito == incOnly) onCloseTab(idx)
                        }
                    }
                },
                onOpenUrlInTab = { url, inc -> openUrlInNewTab(url, inc) },
                onRemoveBookmark = onRemoveBookmark,
                onClearHistory = { onClearHistory?.invoke() },
                onOpenShieldSettings = {
                    showTabTray = false
                    showShieldSheet = true
                }
            )
        }
    }

    if (showShieldSheet) {
        TrackingProtectionAndDnsSheet(
            activeTab = activeTab,
            settings = settings,
            onDismiss = { showShieldSheet = false },
            onUpdateSettings = { transform -> onUpdateSettings?.invoke(transform) },
            onClearSiteData = {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                currentWebView?.clearCache(true)
                currentWebView?.reload()
                showShieldSheet = false
            },
            onReloadPage = { currentWebView?.reload() },
            onShredAllData = {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                runCatching { WebStorage.getInstance().deleteAllData() }
                webViews.values.forEach { wv ->
                    runCatching {
                        wv.clearCache(true)
                        wv.clearHistory()
                    }
                }
                onClearHistory?.invoke()
                showShieldSheet = false
                navigateTo("about:voltdm")
            }
        )
    }

    if (showSnifferSheet) {
        val filteredSniffed = remember(sniffedMedia, snifferKindFilter) {
            if (snifferKindFilter == null) sniffedMedia else sniffedMedia.filter { it.kind == snifferKindFilter }
        }
        ModalBottomSheet(
            onDismissRequest = { showSnifferSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = t.bgElevated,
            contentColor = t.textPrimary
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
                            color = t.textPrimary
                        )
                        Text(
                            if (adLevel != AdBlockLevel.OFF) "${activeTab.blockedAdsCount} trackers filtered on active tab" else "Tracker filter paused",
                            style = MaterialTheme.typography.bodyMedium,
                            color = t.textSecondary
                        )
                    }
                    if (sniffedMedia.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onClearSniffed(); showSnifferSheet = false },
                            border = BorderStroke(sp.hairline, t.borderSubtle),
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        ) {
                            Text("Clear", color = t.textPrimary)
                        }
                    }
                }

                if (sniffedMedia.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        MonochromeFilterPill(
                            label = "All (${sniffedMedia.size})",
                            selected = snifferKindFilter == null,
                            onClick = { snifferKindFilter = null }
                        )
                        listOf(MediaKind.VIDEO, MediaKind.HLS, MediaKind.AUDIO, MediaKind.DOCUMENT, MediaKind.ARCHIVE).forEach { k ->
                            val cnt = sniffedMedia.count { it.kind == k }
                            if (cnt > 0) {
                                MonochromeFilterPill(
                                    label = "${k.badge} ($cnt)",
                                    selected = snifferKindFilter == k,
                                    onClick = { snifferKindFilter = k }
                                )
                            }
                        }
                    }
                }

                if (filteredSniffed.isEmpty()) {
                    Surface(
                        color = t.bgSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(sp.hairline, t.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No media streams detected yet. Play a video or open a downloadable file inside the browser.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = t.textSecondary,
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
                                color = t.bgSurface,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(sp.hairline, t.borderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(sp.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(sp.sm)
                                ) {
                                    Surface(color = t.bgElevated, shape = MaterialTheme.shapes.extraSmall) {
                                        Text(
                                            item.kind.badge,
                                            style = VoltNumericStyles.codeLabel,
                                            color = t.textPrimary,
                                            modifier = Modifier.padding(horizontal = sp.xs, vertical = sp.xxs)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.fileName, style = MaterialTheme.typography.titleMedium, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val meta = if (item.sizeBytes > 0L) Formatters.bytes(item.sizeBytes) else item.mimeType ?: item.url.take(44)
                                        Text(meta, style = VoltNumericStyles.inlineMetric, color = t.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Button(
                                        onClick = {
                                            showSnifferSheet = false
                                            if (refreshTaskId != null) onApplyRefreshedLink(item) else onDownloadMedia(item)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = t.accentPrimary,
                                            contentColor = t.accentOnPrimary
                                        ),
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

    val activeLongPress = longPressTarget
    if (activeLongPress != null) {
        ModalBottomSheet(
            onDismissRequest = { longPressTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = t.bgElevated,
            contentColor = t.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = sp.md)
                    .padding(bottom = sp.xl),
                verticalArrangement = Arrangement.spacedBy(sp.xs)
            ) {
                Surface(
                    color = t.bgSurface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(sp.hairline, t.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
                        Text(
                            text = if (activeLongPress.isImage) "Image / Media Link" else "Link Actions",
                            style = MaterialTheme.typography.labelLarge,
                            color = t.accentPrimary
                        )
                        Text(
                            text = activeLongPress.url,
                            style = MaterialTheme.typography.bodyMedium,
                            color = t.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                BrowserContextActionRow(
                    label = "Download with VoltDM",
                    icon = Icons.Rounded.Download,
                    accent = true,
                    onClick = {
                        val u = activeLongPress.url
                        longPressTarget = null
                        val cookie = if (activeTab.isIncognito) "" else {
                            runCatching { CookieManager.getInstance().getCookie(u) }.getOrNull().orEmpty()
                        }
                        val hdrs = buildMap {
                            if (cookie.isNotBlank()) put("Cookie", cookie)
                            put("User-Agent", if (activeTab.isDesktopUa) DESKTOP_UA else SegmentedDownloadEngine.DEFAULT_UA)
                            put("Referer", activeTab.url)
                        }
                        val media = SniffedMedia(
                            url = u,
                            fileName = SegmentedDownloadEngine.inferFileName(u, null, if (activeLongPress.isImage) "image/jpeg" else null),
                            mimeType = if (activeLongPress.isImage) "image/*" else null,
                            sizeBytes = -1L,
                            pageTitle = activeTab.title,
                            pageUrl = activeTab.url,
                            headers = hdrs,
                            kind = BatchAndGrabber.classifyUrlKind(u, if (activeLongPress.isImage) "image/*" else null)
                        )
                        if (refreshTaskId != null) onApplyRefreshedLink(media) else onDownloadMedia(media)
                    }
                )
                BrowserContextActionRow(
                    label = "Open in new tab",
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = {
                        val u = activeLongPress.url
                        longPressTarget = null
                        openUrlInNewTab(u, activeTab.isIncognito)
                    }
                )
                BrowserContextActionRow(
                    label = "Open in private tab",
                    icon = Icons.Rounded.VisibilityOff,
                    onClick = {
                        val u = activeLongPress.url
                        longPressTarget = null
                        openUrlInNewTab(u, true)
                    }
                )
                BrowserContextActionRow(
                    label = "Copy link URL",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        val u = activeLongPress.url
                        longPressTarget = null
                        clipboardManager.setText(AnnotatedString(u))
                    }
                )
                BrowserContextActionRow(
                    label = "Share link",
                    icon = Icons.Rounded.Share,
                    onClick = {
                        val u = activeLongPress.url
                        longPressTarget = null
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, u)
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "Share link")) }
                    }
                )
            }
        }
    }
}

@Composable
private fun BrowserContextActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = t.bgSurface,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(sp.hairline, t.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = sp.touchTarget)
            .clip(MaterialTheme.shapes.small)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = sp.md, vertical = sp.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accent) t.accentPrimary else t.textPrimary,
                modifier = Modifier.size(sp.iconSm)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (accent) t.accentPrimary else t.textPrimary
            )
        }
    }
}

@Composable
private fun AwesomebarSearchOverlay(
    query: String,
    activeEngine: SearchEngine,
    defaultEngine: SearchEngine,
    isIncognito: Boolean,
    suggestionsEnabled: Boolean,
    suggestions: List<String>,
    bookmarks: List<BrowserBookmark>,
    quickLinks: List<Pair<String, String>>,
    clipboardCandidate: String?,
    horizontalGutter: androidx.compose.ui.unit.Dp,
    onSelectEngine: (SearchEngine) -> Unit,
    onSetDefaultEngine: (SearchEngine) -> Unit,
    onFillQuery: (String) -> Unit,
    onNavigate: (String, SearchEngine) -> Unit
) {
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val trimmed = query.trim()

    val matchingBookmarks = remember(trimmed, bookmarks) {
        if (trimmed.isEmpty()) bookmarks.take(4)
        else bookmarks.filter {
            it.title.contains(trimmed, ignoreCase = true) || it.url.contains(trimmed, ignoreCase = true)
        }.take(4)
    }

    val matchingShortcuts = remember(trimmed, quickLinks) {
        if (trimmed.isEmpty()) quickLinks
        else quickLinks.filter { (name, link) ->
            name.contains(trimmed, ignoreCase = true) || link.contains(trimmed, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(t.bgCanvas)) {
        // Signature Firefox Android strip: "This time, search with:"
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(t.bgSurface)
                .padding(horizontal = horizontalGutter, vertical = sp.xs),
            verticalArrangement = Arrangement.spacedBy(sp.xxs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (trimmed.isNotEmpty()) "This time, search with:" else "Default search engine (${defaultEngine.label})",
                    style = MaterialTheme.typography.labelLarge,
                    color = t.textSecondary
                )
                if (activeEngine != defaultEngine) {
                    Text(
                        text = "Make ${activeEngine.label} default",
                        style = MaterialTheme.typography.labelLarge,
                        color = t.accentPrimary,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onSetDefaultEngine(activeEngine) }
                            .padding(horizontal = sp.xs, vertical = sp.xxs)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(sp.xs)
            ) {
                SearchEngine.entries.forEach { engine ->
                    MonochromeFilterPill(
                        label = "${engine.badge} · ${engine.label}",
                        selected = engine == activeEngine,
                        onClick = { onSelectEngine(engine) }
                    )
                }
            }
        }
        HorizontalDivider(thickness = sp.hairline, color = t.borderSubtle)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = horizontalGutter, vertical = sp.sm),
            verticalArrangement = Arrangement.spacedBy(sp.xs)
        ) {
            if (!clipboardCandidate.isNullOrBlank() && trimmed.isEmpty()) {
                item(key = "clip_candidate") {
                    Surface(
                        color = t.bgSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(sp.hairline, t.accentPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onNavigate(clipboardCandidate, activeEngine) }
                    ) {
                        Row(
                            modifier = Modifier.padding(sp.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = t.accentPrimary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Link copied in clipboard", style = MaterialTheme.typography.labelLarge, color = t.accentPrimary)
                                Text(clipboardCandidate, style = MaterialTheme.typography.bodyMedium, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text("Go", style = MaterialTheme.typography.labelLarge, color = t.accentPrimary)
                        }
                    }
                }
            }

            if (trimmed.isNotEmpty() && SearchSuggestionEngine.looksLikeUrl(trimmed)) {
                val resolved = SearchSuggestionEngine.resolveInput(trimmed, activeEngine)
                item(key = "direct_url") {
                    Surface(
                        color = t.bgSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(sp.hairline, t.accentPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = sp.touchTarget)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onNavigate(resolved, activeEngine) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = sp.md, vertical = sp.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = t.accentPrimary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Open address", style = MaterialTheme.typography.labelLarge, color = t.accentPrimary)
                                Text(resolved, style = MaterialTheme.typography.bodyLarge, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (trimmed.isNotEmpty()) {
                item(key = "primary_search") {
                    Surface(
                        color = t.bgSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(sp.hairline, t.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = sp.touchTarget)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onNavigate(trimmed, activeEngine) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = sp.md, vertical = sp.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            Surface(color = t.bgElevated, shape = MaterialTheme.shapes.extraSmall) {
                                Text(
                                    activeEngine.badge,
                                    style = VoltNumericStyles.codeLabel,
                                    color = t.accentPrimary,
                                    modifier = Modifier.padding(horizontal = sp.xs, vertical = sp.xxs)
                                )
                            }
                            Text(
                                text = "Search ${activeEngine.label} for \"$trimmed\"",
                                style = MaterialTheme.typography.bodyLarge,
                                color = t.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (suggestions.isNotEmpty()) {
                items(suggestions, key = { "sug_$it" }) { suggestion ->
                    Surface(
                        color = t.bgSurface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(sp.hairline, t.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = sp.touchTarget)
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onNavigate(suggestion, activeEngine) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = sp.md, end = sp.xxs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = t.textSecondary, modifier = Modifier.size(sp.iconSm))
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodyLarge,
                                color = t.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onFillQuery("$suggestion ") },
                                modifier = Modifier.size(sp.touchTarget)
                            ) {
                                Icon(Icons.Rounded.NorthWest, contentDescription = "Refine query $suggestion", tint = t.textSecondary, modifier = Modifier.size(sp.iconSm))
                            }
                        }
                    }
                }
            } else if (trimmed.length >= 2 && isIncognito && suggestionsEnabled) {
                item(key = "incognito_note") {
                    Text(
                        "Search suggestions paused in Private Tab for privacy.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.textTertiary,
                        modifier = Modifier.padding(vertical = sp.xxs)
                    )
                }
            }

            if (matchingBookmarks.isNotEmpty()) {
                item(key = "hdr_bookmarks") {
                    Text("Bookmarks", style = MaterialTheme.typography.labelLarge, color = t.textSecondary, modifier = Modifier.padding(top = sp.xs))
                }
                items(matchingBookmarks, key = { "bm_${it.id}" }) { bm ->
                    Surface(
                        color = t.bgSurface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(sp.hairline, t.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = sp.touchTarget)
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onNavigate(bm.url, activeEngine) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = sp.md, vertical = sp.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = t.accentPrimary, modifier = Modifier.size(sp.iconSm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.title, style = MaterialTheme.typography.bodyLarge, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bm.url, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (matchingShortcuts.isNotEmpty()) {
                item(key = "hdr_quick") {
                    Text("Shortcuts", style = MaterialTheme.typography.labelLarge, color = t.textSecondary, modifier = Modifier.padding(top = sp.xs))
                }
                items(matchingShortcuts, key = { "sc_${it.second}" }) { (title, link) ->
                    Surface(
                        color = t.bgSurface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(sp.hairline, t.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = sp.touchTarget)
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onNavigate(link, activeEngine) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = sp.md, vertical = sp.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = t.textSecondary, modifier = Modifier.size(sp.iconSm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.bodyLarge, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(link, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    refreshTaskId: String?,
    webViews: MutableMap<String, WebView>,
    onUpdateTab: ((BrowserTab) -> BrowserTab) -> Unit,
    onNavigateInTab: (String) -> Unit,
    onOpenPopupInNewTab: (String) -> Unit,
    onRequestPopupPermission: (PendingPopupRequest) -> Unit,
    onLongPressLink: (LongPressTarget) -> Unit,
    onRecordHistory: (title: String, url: String) -> Unit,
    onMediaDetected: (SniffedMedia) -> Unit,
    onOpenMagnetUrl: (String) -> Unit,
    onDirectDownload: (url: String, ua: String, contentDisposition: String?, mime: String?, size: Long) -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val latestMetaRef = remember(tab.id) { AtomicReference(tab.url to tab.title) }
    latestMetaRef.set(tab.url to tab.title)

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val existing = webViews[tab.id]
            if (existing != null) {
                existing
            } else {
                val bridge = TabCallbackBridge(
                    settings = settings,
                    refreshTaskId = refreshTaskId,
                    tabUrl = tab.url,
                    tabIncognito = tab.isIncognito,
                    readerModeEnabled = tab.readerModeEnabled,
                    onUpdateTab = onUpdateTab,
                    onNavigateInTab = onNavigateInTab,
                    onOpenPopupInNewTab = onOpenPopupInNewTab,
                    onRequestPopupPermission = onRequestPopupPermission,
                    onLongPressLink = onLongPressLink,
                    onRecordHistory = onRecordHistory,
                    onMediaDetected = onMediaDetected,
                    onOpenMagnetUrl = onOpenMagnetUrl,
                    onDirectDownload = onDirectDownload
                )
                val holder = VoltWebViewHolder(tab.navigationSerial, bridge)
                WebView(ctx).apply {
                    tag = holder
                    val initialHttpsMode = HttpsMode.fromKey(settings.httpsMode)
                    val initialCookieMode = CookieBlockMode.fromKey(settings.cookieBlockMode)
                    val initialScriptBlocked = settings.blockScriptsEnabled ||
                        AdBlockEngine.isHostWhitelisted(tab.url, settings.scriptBlockedHosts)
                    with(this.settings) {
                        javaScriptEnabled = !initialScriptBlocked
                        domStorageEnabled = !tab.isIncognito && initialCookieMode != CookieBlockMode.BLOCK_ALL
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        builtInZoomControls = true
                        displayZoomControls = false
                        allowFileAccess = false
                        allowContentAccess = false
                        mediaPlaybackRequiresUserGesture = settings.blockAutoplayEnabled
                        setSupportMultipleWindows(true)
                        mixedContentMode = if (initialHttpsMode == HttpsMode.STRICT) {
                            WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        } else {
                            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        }
                        userAgentString = if (tab.isDesktopUa) DESKTOP_UA else SegmentedDownloadEngine.DEFAULT_UA
                    }
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(initialCookieMode != CookieBlockMode.BLOCK_ALL)
                    cm.setAcceptThirdPartyCookies(
                        this,
                        initialCookieMode == CookieBlockMode.ALLOW_ALL && !tab.isIncognito
                    )

                    addJavascriptInterface(VoltMediaBridge(mainHandler, holder), "VoltMediaBridge")

                    setOnLongClickListener { wv ->
                        val hit = (wv as? WebView)?.hitTestResult
                        val urlExtra = hit?.extra?.trim().orEmpty()
                        val validType = hit?.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                            hit?.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE ||
                            hit?.type == WebView.HitTestResult.IMAGE_TYPE
                        if (validType && (urlExtra.startsWith("http://", true) || urlExtra.startsWith("https://", true))) {
                            holder.bridge.onLongPressLink(
                                LongPressTarget(
                                    url = urlExtra,
                                    isImage = hit?.type == WebView.HitTestResult.IMAGE_TYPE
                                )
                            )
                            true
                        } else {
                            false
                        }
                    }

                    setDownloadListener { dlUrl, ua, contentDisposition, mime, contentLength ->
                        holder.bridge.onDirectDownload(dlUrl, ua, contentDisposition, mime, contentLength)
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            holder.bridge.onUpdateTab {
                                it.copy(
                                    progress = newProgress,
                                    isLoading = newProgress in 1..99
                                )
                            }
                        }

                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            if (!title.isNullOrBlank()) {
                                latestMetaRef.set(latestMetaRef.get().first to title)
                                holder.bridge.onUpdateTab { it.copy(title = title) }
                            }
                        }

                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?
                        ): Boolean {
                            val popupMode = PopupBlockMode.fromKey(holder.bridge.settings.popupBlockMode)
                            val sourceUrl = holder.bridge.tabUrl
                            val sourceHost = AdBlockEngine.extractHost(sourceUrl) ?: "site"
                            val siteWhitelisted = AdBlockEngine.isHostWhitelisted(
                                sourceUrl,
                                holder.bridge.settings.popupAllowedHosts
                            )

                            if (!isUserGesture && popupMode != PopupBlockMode.ALLOW_ALL && !siteWhitelisted) {
                                holder.bridge.onUpdateTab { it.copy(blockedPopupsCount = it.blockedPopupsCount + 1) }
                                return false
                            }

                            val hit = runCatching { view?.hitTestResult }.getOrNull()
                            val tappedAnchorUrl = if (
                                hit?.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                                hit?.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                            ) hit.extra else null

                            val msg = resultMsg ?: return false
                            val transport = msg.obj as? WebView.WebViewTransport ?: return false
                            val hostContext = view?.context ?: return false

                            var handled = false
                            fun routePopupUrl(target: String, tempWv: WebView?) {
                                if (handled || target.equals("about:blank", true)) return
                                handled = true
                                val isAd = AdBlockEngine.isKnownAdPopupUrl(target)
                                val nowMode = PopupBlockMode.fromKey(holder.bridge.settings.popupBlockMode)
                                val allowedNow = AdBlockEngine.isHostWhitelisted(
                                    holder.bridge.tabUrl,
                                    holder.bridge.settings.popupAllowedHosts
                                )
                                val isAnchorMismatchHijack = tappedAnchorUrl != null &&
                                    !AdBlockEngine.isSameOrSubdomain(tappedAnchorUrl, target)
                                val isDirectMovieOrSiteLink =
                                    AdBlockEngine.isKnownDownloadHost(target) ||
                                    AdBlockEngine.isSameOrSubdomain(sourceUrl, target) ||
                                    (tappedAnchorUrl != null && AdBlockEngine.isSameOrSubdomain(tappedAnchorUrl, target))

                                when {
                                    isAd && nowMode != PopupBlockMode.ALLOW_ALL && !allowedNow -> {
                                        holder.bridge.onUpdateTab { it.copy(blockedPopupsCount = it.blockedPopupsCount + 1) }
                                    }
                                    isAnchorMismatchHijack && nowMode != PopupBlockMode.ALLOW_ALL && !allowedNow -> {
                                        holder.bridge.onUpdateTab { it.copy(blockedPopupsCount = it.blockedPopupsCount + 1) }
                                    }
                                    nowMode == PopupBlockMode.ALLOW_ALL || allowedNow || isDirectMovieOrSiteLink -> {
                                        holder.bridge.onOpenPopupInNewTab(target)
                                    }
                                    nowMode == PopupBlockMode.STRICT -> {
                                        holder.bridge.onUpdateTab { it.copy(blockedPopupsCount = it.blockedPopupsCount + 1) }
                                    }
                                    else -> {
                                        holder.bridge.onRequestPopupPermission(
                                            PendingPopupRequest(sourceHost = sourceHost, targetUrl = target)
                                        )
                                    }
                                }
                                mainHandler.post { runCatching { tempWv?.destroy() } }
                            }

                            val transportWebView = WebView(hostContext).apply {
                                this.settings.javaScriptEnabled = true
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean {
                                        val target = request?.url?.toString()
                                        if (!target.isNullOrBlank()) {
                                            mainHandler.post { routePopupUrl(target, v) }
                                        }
                                        return true
                                    }

                                    override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                                        if (!url.isNullOrBlank() && !url.equals("about:blank", true)) {
                                            mainHandler.post { routePopupUrl(url, v) }
                                        }
                                    }
                                }
                            }
                            mainHandler.postDelayed({
                                if (!handled) runCatching { transportWebView.destroy() }
                            }, 8000L)
                            transport.webView = transportWebView
                            msg.sendToTarget()
                            return true
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val reqUrl = request?.url?.toString() ?: return true
                            if (reqUrl.startsWith("magnet:", ignoreCase = true)) {
                                mainHandler.post { holder.bridge.onOpenMagnetUrl(reqUrl) }
                                return true
                            }
                            if (reqUrl.startsWith("intent://", ignoreCase = true)) {
                                SearchSuggestionEngine.extractIntentFallbackUrl(reqUrl)?.let { fallback ->
                                    if (!AdBlockEngine.isKnownAdPopupUrl(fallback)) {
                                        mainHandler.post { holder.bridge.onNavigateInTab(fallback) }
                                    } else {
                                        mainHandler.post {
                                            holder.bridge.onUpdateTab { it.copy(blockedPopupsCount = it.blockedPopupsCount + 1) }
                                        }
                                    }
                                }
                                return true
                            }
                            val curAdLevel = AdBlockLevel.fromKey(holder.bridge.settings.adBlockLevel)
                            if (AdBlockEngine.isAdOrTracker(
                                    url = reqUrl,
                                    pageUrl = holder.bridge.tabUrl,
                                    level = curAdLevel,
                                    allowedHosts = holder.bridge.settings.adBlockAllowedHosts,
                                    customHosts = holder.bridge.settings.customAdBlockHosts
                                )
                            ) {
                                mainHandler.post {
                                    holder.bridge.onUpdateTab { it.copy(blockedAdsCount = it.blockedAdsCount + 1) }
                                }
                                return true
                            }
                            if (reqUrl.equals("about:blank", ignoreCase = true)) return false
                            if (reqUrl.startsWith("https://", ignoreCase = true)) return false
                            if (reqUrl.startsWith("http://", ignoreCase = true)) {
                                val hMode = HttpsMode.fromKey(holder.bridge.settings.httpsMode)
                                val isLocal = reqUrl.contains("localhost") || reqUrl.contains("127.0.0.1") || reqUrl.contains("10.0.2.2")
                                if (isLocal || hMode != HttpsMode.STRICT) {
                                    return false
                                }
                                val upgraded = "https://" + reqUrl.substring(7)
                                view?.loadUrl(upgraded)
                                return true
                            }
                            return true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            if (!url.isNullOrBlank()) {
                                latestMetaRef.set(url to latestMetaRef.get().second)
                                holder.bridge.tabUrl = url
                                holder.bridge.readerModeEnabled = false
                                holder.bridge.onUpdateTab {
                                    it.copy(
                                        url = url,
                                        readerModeEnabled = false,
                                        isLoading = true,
                                        errorMessage = null,
                                        canGoBack = view?.canGoBack() ?: false,
                                        canGoForward = view?.canGoForward() ?: false
                                    )
                                }
                                if (holder.bridge.settings.fingerprintProtectionEnabled) {
                                    view?.evaluateJavascript(AdBlockEngine.FINGERPRINT_GUARD_JS, null)
                                }
                                val activeAdLevel = AdBlockLevel.fromKey(holder.bridge.settings.adBlockLevel)
                                val whitelisted = AdBlockEngine.isHostWhitelisted(
                                    url,
                                    holder.bridge.settings.adBlockAllowedHosts
                                )
                                if (activeAdLevel != AdBlockLevel.OFF && !whitelisted) {
                                    view?.evaluateJavascript(AdBlockEngine.POPUP_OVERLAY_GUARD_JS, null)
                                }
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            val finalUrl = url ?: holder.bridge.tabUrl
                            if (holder.bridge.settings.fingerprintProtectionEnabled) {
                                view?.evaluateJavascript(AdBlockEngine.FINGERPRINT_GUARD_JS, null)
                            }
                            if (holder.bridge.settings.cookieConsentBlockEnabled) {
                                view?.evaluateJavascript(AdBlockEngine.ANNOYANCE_GUARD_JS, null)
                            }
                            val activeAdLevel = AdBlockLevel.fromKey(holder.bridge.settings.adBlockLevel)
                            val whitelisted = AdBlockEngine.isHostWhitelisted(
                                finalUrl,
                                holder.bridge.settings.adBlockAllowedHosts
                            )
                            if (!whitelisted && activeAdLevel != AdBlockLevel.OFF) {
                                view?.evaluateJavascript(AdBlockEngine.POPUP_OVERLAY_GUARD_JS, null)
                                when (activeAdLevel) {
                                    AdBlockLevel.STANDARD -> view?.evaluateJavascript(AdBlockEngine.COSMETIC_AD_HIDE_JS, null)
                                    AdBlockLevel.AGGRESSIVE -> view?.evaluateJavascript(AdBlockEngine.AGGRESSIVE_COSMETIC_HIDE_JS, null)
                                    AdBlockLevel.OFF -> Unit
                                }
                            }
                            if (holder.bridge.settings.darkWebCssEnabled) {
                                view?.evaluateJavascript(AdBlockEngine.DARK_WEB_CSS_JS, null)
                            }
                            if (holder.bridge.readerModeEnabled) {
                                view?.evaluateJavascript(
                                    AdBlockEngine.readerModeJs(!holder.bridge.settings.useLightTheme),
                                    null
                                )
                            }
                            view?.evaluateJavascript(AdBlockEngine.DOM_VIDEO_SNIFFER_JS, null)
                            val titleNow = view?.title ?: latestMetaRef.get().second
                            if (!holder.bridge.tabIncognito && finalUrl.startsWith("http", ignoreCase = true)) {
                                holder.bridge.onRecordHistory(titleNow, finalUrl)
                            }
                            holder.bridge.onUpdateTab {
                                it.copy(
                                    url = finalUrl,
                                    isLoading = false,
                                    progress = 100,
                                    canGoBack = view?.canGoBack() ?: false,
                                    canGoForward = view?.canGoForward() ?: false
                                )
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                val desc = error?.description?.toString()?.ifBlank { "Unable to reach page" }
                                    ?: "Unable to reach page"
                                holder.bridge.onUpdateTab {
                                    it.copy(
                                        isLoading = false,
                                        progress = 0,
                                        errorMessage = desc
                                    )
                                }
                            }
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString() ?: return null
                            val curAdLevel = AdBlockLevel.fromKey(holder.bridge.settings.adBlockLevel)
                            val (pageUrlNow, pageTitleNow) = latestMetaRef.get()
                            if (AdBlockEngine.isAdOrTracker(
                                    url = reqUrl,
                                    pageUrl = pageUrlNow,
                                    level = curAdLevel,
                                    allowedHosts = holder.bridge.settings.adBlockAllowedHosts,
                                    customHosts = holder.bridge.settings.customAdBlockHosts
                                )
                            ) {
                                mainHandler.post {
                                    holder.bridge.onUpdateTab { it.copy(blockedAdsCount = it.blockedAdsCount + 1) }
                                }
                                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                            }
                            val accept = request.requestHeaders?.get("Accept")
                            val prelim = AdBlockEngine.detectSniffedMedia(
                                url = reqUrl,
                                mimeType = accept,
                                contentLength = -1L,
                                pageUrl = pageUrlNow,
                                pageTitle = pageTitleNow,
                                headers = emptyMap()
                            )
                            if (prelim != null) {
                                val reqHeaders = LinkedHashMap<String, String>()
                                request.requestHeaders?.forEach { (k, v) -> reqHeaders[k] = v }
                                if (!tab.isIncognito) {
                                    runCatching { CookieManager.getInstance().getCookie(reqUrl) }.getOrNull()?.let { c ->
                                        if (c.isNotBlank()) reqHeaders["Cookie"] = c
                                    }
                                }
                                mainHandler.post {
                                    holder.bridge.onMediaDetected(prelim.copy(headers = reqHeaders))
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }
                    }

                    if (tab.url.startsWith("http", ignoreCase = true)) {
                        loadUrl(tab.url)
                    }
                }.also { webViews[tab.id] = it }
            }
        },
        update = { wv ->
            val holder = wv.tag as? VoltWebViewHolder
            if (holder != null) {
                holder.bridge.settings = settings
                holder.bridge.refreshTaskId = refreshTaskId
                holder.bridge.tabUrl = tab.url
                holder.bridge.tabIncognito = tab.isIncognito
                holder.bridge.readerModeEnabled = tab.readerModeEnabled
                holder.bridge.onUpdateTab = onUpdateTab
                holder.bridge.onNavigateInTab = onNavigateInTab
                holder.bridge.onOpenPopupInNewTab = onOpenPopupInNewTab
                holder.bridge.onRequestPopupPermission = onRequestPopupPermission
                holder.bridge.onLongPressLink = onLongPressLink
                holder.bridge.onRecordHistory = onRecordHistory
                holder.bridge.onMediaDetected = onMediaDetected
                holder.bridge.onOpenMagnetUrl = onOpenMagnetUrl
                holder.bridge.onDirectDownload = onDirectDownload

                val curHttpsMode = HttpsMode.fromKey(settings.httpsMode)
                val targetMixed = if (curHttpsMode == HttpsMode.STRICT) {
                    WebSettings.MIXED_CONTENT_NEVER_ALLOW
                } else {
                    WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                }
                if (wv.settings.mixedContentMode != targetMixed) {
                    wv.settings.mixedContentMode = targetMixed
                }
                val curScriptBlocked = settings.blockScriptsEnabled ||
                    AdBlockEngine.isHostWhitelisted(tab.url, settings.scriptBlockedHosts)
                if (wv.settings.javaScriptEnabled != !curScriptBlocked) {
                    wv.settings.javaScriptEnabled = !curScriptBlocked
                }
                if (wv.settings.mediaPlaybackRequiresUserGesture != settings.blockAutoplayEnabled) {
                    wv.settings.mediaPlaybackRequiresUserGesture = settings.blockAutoplayEnabled
                }
                val curCookieMode = CookieBlockMode.fromKey(settings.cookieBlockMode)
                val targetDomStorage = !tab.isIncognito && curCookieMode != CookieBlockMode.BLOCK_ALL
                if (wv.settings.domStorageEnabled != targetDomStorage) {
                    wv.settings.domStorageEnabled = targetDomStorage
                }
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(curCookieMode != CookieBlockMode.BLOCK_ALL)
                cm.setAcceptThirdPartyCookies(wv, curCookieMode == CookieBlockMode.ALLOW_ALL && !tab.isIncognito)

                if (tab.url.startsWith("http", ignoreCase = true) && holder.lastNavigationSerial != tab.navigationSerial) {
                    holder.lastNavigationSerial = tab.navigationSerial
                    wv.loadUrl(tab.url)
                }
            }
        }
    )
}
