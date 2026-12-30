package dev.voltdm.app.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.voltdm.app.engine.AdBlockEngine
import dev.voltdm.app.engine.SegmentedDownloadEngine
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.BrowserTab
import dev.voltdm.app.model.SniffedMedia
import dev.voltdm.app.ui.theme.LocalVoltPalette
import dev.voltdm.app.util.Formatters
import java.io.ByteArrayInputStream
import java.net.URLEncoder

private val DESKTOP_UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowserScreen(
    tabs: List<BrowserTab>,
    activeTabIndex: Int,
    settings: AppSettings,
    sniffedMedia: List<SniffedMedia>,
    refreshTaskId: String?,
    navigateRequest: String?,
    isExpandedWidth: Boolean = false,
    onConsumeNavigateRequest: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onAddTab: (incognito: Boolean) -> Unit,
    onCloseTab: (Int) -> Unit,
    onUpdateActiveTab: ((BrowserTab) -> BrowserTab) -> Unit,
    onMediaDetected: (SniffedMedia) -> Unit,
    onDownloadMedia: (SniffedMedia) -> Unit,
    onApplyRefreshedLink: (SniffedMedia) -> Unit,
    onCancelRefreshMode: () -> Unit,
    onClearSniffed: () -> Unit,
    onToggleDarkWebCss: () -> Unit
) {
    val p = LocalVoltPalette.current
    val activeTab = tabs.getOrNull(activeTabIndex) ?: tabs.first()
    var addressInput by remember(activeTab.id, activeTab.url) {
        mutableStateOf(if (activeTab.url == "about:voltdm") "" else activeTab.url)
    }
    var showSnifferSheet by remember { mutableStateOf(false) }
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

    BackHandler(enabled = currentWebView?.canGoBack() == true) {
        currentWebView?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webViews.values.forEach { wv -> runCatching { wv.destroy() } }
            webViews.clear()
        }
    }

    val horizontalMargin = if (isExpandedWidth) 24.dp else 12.dp

    Box(modifier = Modifier.fillMaxSize().background(p.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (refreshTaskId != null) {
                Surface(
                    color = p.warning.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Refreshing expired link", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = p.warning)
                            Text("Play or start the download on this page, then tap the captured stream.", style = MaterialTheme.typography.labelSmall, color = p.text)
                        }
                        IconButton(onClick = onCancelRefreshMode, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel expired link refresh", tint = p.text)
                        }
                    }
                }
            }

            // Tab Strip with full 48dp accessible controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = horizontalMargin, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val selected = idx == activeTabIndex
                    Surface(
                        color = if (selected) p.surfaceElevated else p.bg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, if (selected) p.accent else p.border, RoundedCornerShape(10.dp))
                            .clickable { onSelectTab(idx) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (tab.isIncognito) {
                                Icon(Icons.Rounded.VisibilityOff, contentDescription = "Private tab", tint = p.warning, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                tab.title.ifBlank { "Tab ${idx + 1}" },
                                style = MaterialTheme.typography.labelMedium,
                                color = p.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(84.dp)
                            )
                            IconButton(onClick = { onCloseTab(idx) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close tab ${idx + 1}", tint = p.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                IconButton(onClick = { onAddTab(false) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "New browser tab", tint = p.accentText)
                }
                IconButton(onClick = { onAddTab(true) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = "New incognito tab", tint = p.warning)
                }
            }

            // Full-width Omnibox row (never crushed on 320dp screens)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.surface)
                    .padding(horizontal = horizontalMargin, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    placeholder = { Text("Search or paste URL...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
                    leadingIcon = {
                        Icon(
                            imageVector = if (activeTab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Lock,
                            contentDescription = if (activeTab.isIncognito) "Incognito active" else "HTTPS protected",
                            tint = if (activeTab.isIncognito) p.warning else p.success,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.borderInput,
                        focusedTextColor = p.text,
                        unfocusedTextColor = p.text
                    )
                )

                IconButton(onClick = { currentWebView?.reload() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reload page", tint = p.text)
                }
            }

            // Secondary Browser Toolbar with 48dp touch targets & smooth scrolling
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = horizontalMargin, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = { currentWebView?.goBack() },
                    enabled = activeTab.canGoBack,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Browser Back", tint = if (activeTab.canGoBack) p.text else p.borderInput)
                }

                IconButton(
                    onClick = { currentWebView?.goForward() },
                    enabled = activeTab.canGoForward,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Browser Forward", tint = if (activeTab.canGoForward) p.text else p.borderInput)
                }

                Surface(
                    color = p.surfaceElevated,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "${activeTab.blockedAdsCount} ads or trackers blocked"
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = if (settings.adBlockEnabled) p.success else p.textMuted, modifier = Modifier.size(16.dp))
                        Text("${activeTab.blockedAdsCount} blocked", style = MaterialTheme.typography.labelSmall, color = p.text)
                    }
                }

                IconButton(
                    onClick = {
                        val nextDesktop = !activeTab.isDesktopUa
                        onUpdateActiveTab { it.copy(isDesktopUa = nextDesktop) }
                        currentWebView?.settings?.userAgentString =
                            if (nextDesktop) DESKTOP_UA else SegmentedDownloadEngine.DEFAULT_UA
                        currentWebView?.reload()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (activeTab.isDesktopUa) Icons.Rounded.Computer else Icons.Rounded.PhoneAndroid,
                        contentDescription = if (activeTab.isDesktopUa) "Switch to mobile user agent" else "Switch to desktop user agent",
                        tint = if (activeTab.isDesktopUa) p.accentText else p.textMuted
                    )
                }

                IconButton(onClick = onToggleDarkWebCss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.DarkMode, contentDescription = "Toggle Dark Web CSS filter", tint = if (settings.darkWebCssEnabled) p.accentText else p.textMuted)
                }
            }

            if (activeTab.isLoading && activeTab.progress in 1..99) {
                LinearProgressIndicator(
                    progress = { activeTab.progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = p.accent,
                    trackColor = p.surface
                )
            }

            if (activeTab.url == "about:voltdm") {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (isExpandedWidth) 24.dp else 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        color = p.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, p.border, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = p.success)
                                Text(
                                    if (activeTab.isIncognito) "Incognito Privacy Browser" else "Volt Ad-Blocking Browser",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = p.text
                                )
                            }
                            Text(
                                "Blocks ad networks, popups & trackers automatically. Any video, audio, HLS (.m3u8) stream or downloadable file triggers the live Media Sniffer.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.textMuted
                            )
                        }
                    }

                    Text("Speed Dial", style = MaterialTheme.typography.labelMedium, color = p.textMuted)

                    val shortcuts = listOf(
                        "Internet Archive" to "https://archive.org",
                        "DuckDuckGo" to "https://duckduckgo.com",
                        "Pexels Videos" to "https://www.pexels.com/videos/",
                        "Wikimedia Commons" to "https://commons.wikimedia.org",
                        "GitHub Releases" to "https://github.com",
                        "Sample Test Files" to "https://ash-speed.hetzner.com/"
                    )
                    val cols = if (isExpandedWidth) 3 else 2
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        shortcuts.chunked(cols).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                rowItems.forEach { (title, link) ->
                                    Surface(
                                        color = p.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 60.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.dp, p.border, RoundedCornerShape(12.dp))
                                            .semantics { role = Role.Button }
                                            .clickable { navigateTo(link) }
                                    ) {
                                        Box(modifier = Modifier.padding(14.dp), contentAlignment = Alignment.CenterStart) {
                                            Text(title, style = MaterialTheme.typography.titleMedium, color = p.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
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
                            kind = dev.voltdm.app.engine.BatchAndGrabber.classifyUrlKind(url, mime)
                        )
                        if (refreshTaskId != null) onApplyRefreshedLink(sniffed) else onDownloadMedia(sniffed)
                    }
                )
            }
        }

        if (sniffedMedia.isNotEmpty()) {
            Surface(
                color = p.accent,
                contentColor = p.onAccent,
                shape = RoundedCornerShape(999.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .semantics { role = Role.Button }
                    .clickable { showSnifferSheet = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        "${sniffedMedia.size} media captured",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (showSnifferSheet) {
            ModalBottomSheet(
                onDismissRequest = { showSnifferSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = p.surface,
                contentColor = p.text
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (refreshTaskId != null) "Pick Fresh Link to Resume" else "Captured Media (${sniffedMedia.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = { onClearSniffed(); showSnifferSheet = false },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Clear")
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sniffedMedia, key = { it.id }) { item ->
                            Surface(
                                color = p.surfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, p.border, RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(color = p.bg, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            item.kind.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = p.accentText,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.fileName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val sizeText = if (item.sizeBytes > 0) Formatters.bytes(item.sizeBytes) else item.url.take(48)
                                        Text(sizeText, style = MaterialTheme.typography.labelSmall, color = p.textMuted, maxLines = 1)
                                    }
                                    Button(
                                        onClick = {
                                            showSnifferSheet = false
                                            if (refreshTaskId != null) onApplyRefreshedLink(item) else onDownloadMedia(item)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(if (refreshTaskId != null) "Resume" else "32x", fontWeight = FontWeight.Bold)
                                    }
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
    onDirectDownload: (url: String, ua: String, mime: String?, size: Long) -> Unit
) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            webViews.getOrPut(tab.id) {
                WebView(ctx).apply {
                    with(this.settings) {
                        javaScriptEnabled = true
                        domStorageEnabled = !tab.isIncognito
                        mediaPlaybackRequiresUserGesture = false
                        setSupportMultipleWindows(true)
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        userAgentString = if (tab.isDesktopUa) DESKTOP_UA else SegmentedDownloadEngine.DEFAULT_UA
                    }
                    if (tab.isIncognito) {
                        CookieManager.getInstance().setAcceptCookie(false)
                    } else {
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                    }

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
                                onUpdateTab { it.copy(blockedAdsCount = it.blockedAdsCount + 1) }
                                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                            }
                            val reqHeaders = LinkedHashMap<String, String>()
                            request.requestHeaders?.forEach { (k, v) -> reqHeaders[k] = v }
                            runCatching { CookieManager.getInstance().getCookie(reqUrl) }.getOrNull()?.let { c ->
                                if (c.isNotBlank()) reqHeaders["Cookie"] = c
                            }
                            val accept = request.requestHeaders?.get("Accept")
                            AdBlockEngine.detectSniffedMedia(
                                url = reqUrl,
                                mimeType = accept,
                                contentLength = -1L,
                                pageUrl = tab.url,
                                pageTitle = tab.title,
                                headers = reqHeaders
                            )?.let { media ->
                                onMediaDetected(media)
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
