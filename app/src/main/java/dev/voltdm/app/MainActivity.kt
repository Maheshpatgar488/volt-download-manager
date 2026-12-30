package dev.voltdm.app

import android.Manifest
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.voltdm.app.engine.BatchAndGrabber
import dev.voltdm.app.engine.DownloadController
import dev.voltdm.app.engine.ProbeResult
import dev.voltdm.app.engine.TorrentParser
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.BatchEnqueueResult
import dev.voltdm.app.model.BrowserBookmark
import dev.voltdm.app.model.BrowserTab
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.model.HlsVariant
import dev.voltdm.app.model.SniffedMedia
import dev.voltdm.app.model.StorageStats
import dev.voltdm.app.model.TorrentPreview
import dev.voltdm.app.ui.components.NewDownloadSheet
import dev.voltdm.app.ui.components.PowerToolKind
import dev.voltdm.app.ui.components.PowerToolSheet
import dev.voltdm.app.ui.screens.BrowserScreen
import dev.voltdm.app.ui.screens.DashboardScreen
import dev.voltdm.app.ui.screens.DownloadDetailsScreen
import dev.voltdm.app.ui.screens.DownloadsFilter
import dev.voltdm.app.ui.screens.DownloadsScreen
import dev.voltdm.app.ui.screens.SettingsScreen
import dev.voltdm.app.ui.screens.VaultScreen
import dev.voltdm.app.ui.theme.VoltTheme
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File

enum class VoltTab(val label: String) {
    DASHBOARD("Dashboard"),
    DOWNLOADS("Downloads"),
    BROWSER("Browser"),
    VAULT("Vault"),
    SETTINGS("Settings")
}

private data class NewDownloadLaunch(
    val url: String = "",
    val fileName: String = "",
    val headers: Map<String, String> = emptyMap(),
    val isVault: Boolean = false
)

class MainActivity : ComponentActivity() {

    private lateinit var controller: DownloadController
    private var clipboardPulse by mutableStateOf(0)

    private val notifLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* non-blocking */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        super.onCreate(savedInstanceState)
        window.decorView.filterTouchesWhenObscured = true
        controller = (application as VoltApplication).controller
        requestNotificationPermissionIfNeeded()
        handleIncomingIntent(intent)

        setContent {
            val settings by controller.settings.collectAsState()
            LaunchedEffect(settings.useLightTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (settings.useLightTheme) {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    }
                )
            }
            VoltTheme(useLightTheme = settings.useLightTheme) {
                VoltRootScreen(
                    controller = controller,
                    clipboardPulse = clipboardPulse,
                    onVaultPrivacyScreen = { secure ->
                        if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        controller.refreshStorageStats()
        clipboardPulse++
    }

    override fun onStop() {
        super.onStop()
        val s = controller.settings.value
        if (s.vaultAutoLockOnBackground && s.hasVaultPin) {
            controller.lockVault()
        } else {
            controller.wipeVaultPreviewCache()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val candidate = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_SEND_MULTIPLE -> intent.getStringArrayListExtra(Intent.EXTRA_TEXT)?.firstOrNull()
            else -> null
        } ?: return

        val extracted = BatchAndGrabber.extractLinksFromText(candidate).firstOrNull() ?: candidate.trim()
        if (extracted.startsWith("http", true) || extracted.startsWith("magnet:", true)) {
            controller.consumeIncomingUrl(extracted)
        }
    }
}

@Composable
private fun VoltRootScreen(
    controller: DownloadController,
    clipboardPulse: Int,
    onVaultPrivacyScreen: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val tasks by controller.tasks.collectAsState()
    val settings by controller.settings.collectAsState()
    val storageStats by controller.storageStats.collectAsState()
    val dashboardSpeedHistory by controller.dashboardSpeedHistory.collectAsState()
    val tabs by controller.tabs.collectAsState()
    val activeTabIdx by controller.activeTabIndex.collectAsState()
    val bookmarks by controller.bookmarks.collectAsState()
    val sniffed by controller.sniffedMedia.collectAsState()
    val refreshTaskId by controller.refreshTaskId.collectAsState()
    val browserNavReq by controller.browserNavigateRequest.collectAsState()
    val incomingUrl by controller.incomingUrl.collectAsState()
    val isWifi by controller.isWifiConnected.collectAsState()
    val vaultUnlocked by controller.vaultUnlocked.collectAsState()

    var currentTab by rememberSaveable { mutableStateOf(VoltTab.DASHBOARD) }
    var downloadsFilterPreset by remember { mutableStateOf(DownloadsFilter.ALL) }
    var downloadsSearchPreset by remember { mutableStateOf(false) }
    var openBrowserSniffer by remember { mutableStateOf(false) }
    var activeToolSheet by remember { mutableStateOf<PowerToolKind?>(null) }
    var newDownloadLaunch by remember { mutableStateOf<NewDownloadLaunch?>(null) }
    var inspectedTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var clipboardUrl by remember { mutableStateOf<String?>(null) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(currentTab, vaultUnlocked) {
        onVaultPrivacyScreen(currentTab == VoltTab.VAULT && vaultUnlocked)
        onDispose { onVaultPrivacyScreen(false) }
    }

    LaunchedEffect(settings.clipboardMonitorEnabled, clipboardPulse) {
        if (!settings.clipboardMonitorEnabled) {
            clipboardUrl = null
            return@LaunchedEffect
        }
        val cm = context.getSystemService(ClipboardManager::class.java)
        val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
        val found = BatchAndGrabber.extractLinksFromText(text).firstOrNull()
        if (found != null && tasks.none { it.url == found }) {
            clipboardUrl = found
        }
    }

    LaunchedEffect(incomingUrl) {
        val inc = incomingUrl ?: return@LaunchedEffect
        if (inc.startsWith("magnet:", true)) {
            TorrentParser.parseMagnet(inc)?.let { tp ->
                controller.enqueueTorrentPreview(tp, settings.defaultThreads, false)
                scope.launch { snackbarHostState.showSnackbar("Magnet queued: ${tp.name}") }
            }
        } else {
            currentTab = VoltTab.DOWNLOADS
            newDownloadLaunch = NewDownloadLaunch(url = inc)
        }
        controller.clearIncomingUrl()
    }

    val inspectedTask = remember(tasks, inspectedTaskId) {
        inspectedTaskId?.let { id -> tasks.firstOrNull { it.id == id } }
    }

    BackHandler(enabled = true) {
        when {
            inspectedTask != null -> inspectedTaskId = null
            newDownloadLaunch != null -> newDownloadLaunch = null
            activeToolSheet != null -> activeToolSheet = null
            currentTab != VoltTab.DASHBOARD -> currentTab = VoltTab.DASHBOARD
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2000L) {
                    (context as? ComponentActivity)?.moveTaskToBack(true)
                } else {
                    lastBackPressMs = now
                    Toast.makeText(context, "Swipe or press back again to minimize VoltDM", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun openCompleted(task: DownloadTask) {
        val intent = controller.openCompletedFile(task)
        if (intent == null) {
            scope.launch { snackbarHostState.showSnackbar("File missing or unavailable") }
            return
        }
        runCatching { context.startActivity(intent) }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("No app installed to open ${task.fileName}") }
        }
    }

    if (inspectedTask != null) {
        DownloadDetailsScreen(
            task = inspectedTask,
            onBack = { inspectedTaskId = null },
            onTogglePauseResume = {
                if (inspectedTask.status == DownloadStatus.ACTIVE || inspectedTask.status == DownloadStatus.PROBING) {
                    controller.pauseTask(inspectedTask.id)
                } else {
                    controller.resumeTask(inspectedTask.id)
                }
            },
            onCycleTaskSpeedLimit = { nextKbps ->
                controller.setTaskSpeedLimit(inspectedTask.id, nextKbps)
                val msg = if (nextKbps > 0) "Task limit: $nextKbps KB/s" else "Task limit removed"
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onUpdateThreads = { thr -> controller.updateTaskThreads(inspectedTask.id, thr) },
            onDeleteTask = { deleteFile ->
                inspectedTaskId = null
                controller.deleteTask(inspectedTask.id, deleteFile)
            },
            onOpenFile = { openCompleted(inspectedTask) },
            onShareFile = {
                controller.shareCompletedFile(inspectedTask)?.let { intent ->
                    runCatching { context.startActivity(intent) }
                }
            },
            onRefreshExpiredLink = {
                inspectedTaskId = null
                controller.startRefreshExpiredLink(inspectedTask.id)
                currentTab = VoltTab.BROWSER
            }
        )
    } else {
        VoltAdaptiveShell(
            currentTab = currentTab,
            onSelectTab = { currentTab = it },
            snackbarHostState = snackbarHostState,
            tasks = tasks,
            settings = settings,
            storageStats = storageStats,
            speedHistory = dashboardSpeedHistory,
            isWifi = isWifi,
            tabs = tabs,
            activeTabIdx = activeTabIdx,
            bookmarks = bookmarks,
            sniffed = sniffed,
            refreshTaskId = refreshTaskId,
            browserNavReq = browserNavReq,
            openBrowserSniffer = openBrowserSniffer,
            downloadsFilterPreset = downloadsFilterPreset,
            downloadsSearchPreset = downloadsSearchPreset,
            vaultUnlocked = vaultUnlocked,
            clipboardUrl = clipboardUrl,
            onDismissClipboard = { clipboardUrl = null },
            onAddClipboardUrl = { url ->
                clipboardUrl = null
                if (url.startsWith("magnet:", true)) {
                    TorrentParser.parseMagnet(url)?.let { tp ->
                        controller.enqueueTorrentPreview(tp, settings.defaultThreads, false)
                        scope.launch { snackbarHostState.showSnackbar("Added Magnet: ${tp.name}") }
                    }
                } else {
                    newDownloadLaunch = NewDownloadLaunch(url = url)
                }
            },
            onOpenAddUrl = { isVault, prefill ->
                newDownloadLaunch = NewDownloadLaunch(url = prefill, isVault = isVault)
            },
            onOpenBrowser = { sniffer ->
                openBrowserSniffer = sniffer
                currentTab = VoltTab.BROWSER
            },
            onOpenDownloadsFiltered = { onlyActive, openSearch ->
                downloadsFilterPreset = if (onlyActive) DownloadsFilter.ACTIVE else DownloadsFilter.ALL
                downloadsSearchPreset = openSearch
                currentTab = VoltTab.DOWNLOADS
            },
            onOpenTool = { kind -> activeToolSheet = kind },
            onTogglePauseAll = {
                val anyActive = tasks.any { !it.isVault && (it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.PROBING) }
                if (anyActive) controller.pauseAll() else controller.resumeAll()
            },
            onToggleTask = { t ->
                if (t.status == DownloadStatus.ACTIVE || t.status == DownloadStatus.PROBING || t.status == DownloadStatus.QUEUED) {
                    controller.pauseTask(t.id)
                } else {
                    controller.resumeTask(t.id)
                }
            },
            onDeleteTask = { t, delFile -> controller.deleteTask(t.id, delFile) },
            onPauseBatch = { ids -> controller.pauseTasks(ids) },
            onResumeBatch = { ids -> controller.resumeTasks(ids) },
            onDeleteBatch = { ids, del -> controller.deleteTasks(ids, del) },
            onInspectTask = { t -> inspectedTaskId = t.id },
            onOpenCompletedFile = ::openCompleted,
            onRefreshExpiredLink = { t ->
                controller.startRefreshExpiredLink(t.id)
                currentTab = VoltTab.BROWSER
            },
            httpClient = controller.engine.client,
            onConsumeNavigateRequest = { controller.clearBrowserNavigateRequest() },
            onConsumeOpenSniffer = { openBrowserSniffer = false },
            onSelectBrowserTab = { controller.selectTab(it) },
            onAddBrowserTab = { inc -> controller.addTab(inc) },
            onCloseBrowserTab = { controller.closeTab(it) },
            onUpdateActiveBrowserTab = { controller.updateActiveTab(it) },
            onToggleBookmark = { title, url ->
                if (bookmarks.any { it.url == url }) controller.removeBookmark(url)
                else controller.addBookmark(title, url)
            },
            onRemoveBookmark = { controller.removeBookmark(it) },
            onMediaDetected = { media -> controller.pushSniffedMedia(media) },
            onDownloadMedia = { media ->
                newDownloadLaunch = NewDownloadLaunch(url = media.url, fileName = media.fileName, headers = media.headers)
            },
            onApplyRefreshedLink = { media ->
                controller.completeRefreshExpiredLink(media.url, media.headers)
                currentTab = VoltTab.DOWNLOADS
                scope.launch { snackbarHostState.showSnackbar("Link refreshed — resuming transfer") }
            },
            onCancelRefreshMode = { controller.cancelRefreshExpiredLink() },
            onClearSniffed = { controller.clearSniffedMedia() },
            onToggleDarkWebCss = { controller.updateSettings { it.copy(darkWebCssEnabled = !it.darkWebCssEnabled) } },
            onOpenMagnetFromBrowser = { activeToolSheet = PowerToolKind.TORRENT },
            onImportVaultFile = { file, name, mime -> controller.importFileToVault(file, name, mime) },
            onUpdateSettings = { controller.updateSettings(it) },
            onExportAllLinks = { controller.exportAllLinksText() },
            onUnlockVault = { pin -> controller.unlockVault(pin) },
            onLockVault = { controller.lockVault() },
            onSetVaultPin = { pin -> controller.setVaultPin(pin) },
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
        )
    }

    newDownloadLaunch?.let { req ->
        NewDownloadSheet(
            initialUrl = req.url,
            initialFileName = req.fileName,
            initialHeaders = req.headers,
            defaultThreads = settings.defaultThreads,
            defaultWifiOnly = settings.wifiOnlyDefault,
            defaultIsVault = req.isVault,
            onDismiss = { newDownloadLaunch = null },
            onProbe = { u, hdr -> controller.probeUrl(u, hdr) },
            onInspectHls = { u, hdr -> controller.inspectHlsVariants(u, hdr) },
            onStart = { finalUrl, finalName, thr, probe, _, vault, wifiOnly, sched ->
                controller.addDownload(
                    url = finalUrl,
                    fileName = finalName,
                    threads = thr,
                    totalBytes = probe?.totalBytes ?: -1L,
                    supportsRange = probe?.supportsRange ?: false,
                    mimeType = probe?.mimeType,
                    isHls = probe?.isHls ?: finalName.endsWith(".m3u8", true),
                    isVault = vault,
                    wifiOnly = wifiOnly,
                    startImmediately = !sched,
                    scheduled = sched,
                    pageUrl = tabs.getOrNull(activeTabIdx)?.url,
                    headers = req.headers
                )
                newDownloadLaunch = null
                currentTab = if (vault) VoltTab.VAULT else VoltTab.DOWNLOADS
            }
        )
    }

    activeToolSheet?.let { tool ->
        PowerToolSheet(
            kind = tool,
            client = controller.engine.client,
            settings = settings,
            onDismiss = { activeToolSheet = null },
            onEnqueueBatch = { urls, thr, vault -> controller.addBatchDownloadsDetailed(urls, thr, settings.wifiOnlyDefault, vault) },
            onEnqueueTorrentPreview = { tp, thr, vault -> controller.enqueueTorrentPreview(tp, thr, vault) },
            onUpdateSettings = { controller.updateSettings(it) },
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
        )
    }
}

@Composable
fun VoltAdaptiveShell(
    currentTab: VoltTab,
    onSelectTab: (VoltTab) -> Unit,
    snackbarHostState: SnackbarHostState,
    tasks: List<DownloadTask>,
    settings: AppSettings,
    storageStats: StorageStats,
    speedHistory: List<Long>,
    isWifi: Boolean,
    tabs: List<BrowserTab>,
    activeTabIdx: Int,
    bookmarks: List<BrowserBookmark>,
    sniffed: List<SniffedMedia>,
    refreshTaskId: String?,
    browserNavReq: String?,
    openBrowserSniffer: Boolean = false,
    downloadsFilterPreset: DownloadsFilter = DownloadsFilter.ALL,
    downloadsSearchPreset: Boolean = false,
    vaultUnlocked: Boolean,
    clipboardUrl: String?,
    onDismissClipboard: () -> Unit,
    onAddClipboardUrl: (String) -> Unit,
    onOpenAddUrl: (isVault: Boolean, prefillUrl: String) -> Unit,
    onOpenBrowser: (openSniffer: Boolean) -> Unit,
    onOpenDownloadsFiltered: (onlyActive: Boolean, openSearch: Boolean) -> Unit,
    onOpenTool: (PowerToolKind) -> Unit,
    onTogglePauseAll: () -> Unit,
    onToggleTask: (DownloadTask) -> Unit,
    onDeleteTask: (DownloadTask, deleteFile: Boolean) -> Unit,
    onPauseBatch: (Set<String>) -> Unit,
    onResumeBatch: (Set<String>) -> Unit,
    onDeleteBatch: (Set<String>, deleteFiles: Boolean) -> Unit,
    onInspectTask: (DownloadTask) -> Unit,
    onOpenCompletedFile: (DownloadTask) -> Unit,
    onRefreshExpiredLink: (DownloadTask) -> Unit,
    httpClient: OkHttpClient,
    onConsumeNavigateRequest: () -> Unit,
    onConsumeOpenSniffer: () -> Unit,
    onSelectBrowserTab: (Int) -> Unit,
    onAddBrowserTab: (Boolean) -> Unit,
    onCloseBrowserTab: (Int) -> Unit,
    onUpdateActiveBrowserTab: ((BrowserTab) -> BrowserTab) -> Unit,
    onToggleBookmark: (String, String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onMediaDetected: (SniffedMedia) -> Unit,
    onDownloadMedia: (SniffedMedia) -> Unit,
    onApplyRefreshedLink: (SniffedMedia) -> Unit,
    onCancelRefreshMode: () -> Unit,
    onClearSniffed: () -> Unit,
    onToggleDarkWebCss: () -> Unit,
    onOpenMagnetFromBrowser: (String) -> Unit,
    onImportVaultFile: (File, String, String?) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onExportAllLinks: () -> String,
    onUnlockVault: (String) -> Boolean,
    onLockVault: () -> Unit,
    onSetVaultPin: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(cs.background)) {
        val showRail = maxWidth >= 600.dp
        val isExpandedWidth = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = cs.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!showRail) {
                    NavigationBar(containerColor = cs.surfaceContainerLow, contentColor = cs.onSurface) {
                        VoltTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = { Icon(tabIcon(tab, selected), contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = cs.onPrimaryContainer,
                                    selectedTextColor = cs.primary,
                                    indicatorColor = cs.primaryContainer,
                                    unselectedIconColor = cs.onSurfaceVariant,
                                    unselectedTextColor = cs.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showRail) {
                    NavigationRail(
                        containerColor = cs.surfaceContainerLow,
                        contentColor = cs.onSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        VoltTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = { Icon(tabIcon(tab, selected), contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = cs.onPrimaryContainer,
                                    selectedTextColor = cs.primary,
                                    indicatorColor = cs.primaryContainer,
                                    unselectedIconColor = cs.onSurfaceVariant,
                                    unselectedTextColor = cs.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        VoltTab.DASHBOARD -> DashboardScreen(
                            tasks = tasks,
                            settings = settings,
                            storageStats = storageStats,
                            speedHistory = speedHistory,
                            sniffedCount = sniffed.size,
                            isWifi = isWifi,
                            isExpandedWidth = isExpandedWidth,
                            clipboardCandidateUrl = clipboardUrl,
                            onDismissClipboard = onDismissClipboard,
                            onAddClipboardUrl = onAddClipboardUrl,
                            onOpenAddUrl = { onOpenAddUrl(false, "") },
                            onOpenHlsAdd = { onOpenAddUrl(false, "") },
                            onOpenBrowser = onOpenBrowser,
                            onOpenVault = { onSelectTab(VoltTab.VAULT) },
                            onOpenTool = onOpenTool,
                            onOpenDownloadsFiltered = { onlyActive -> onOpenDownloadsFiltered(onlyActive, false) },
                            onOpenSearchDownloads = { onOpenDownloadsFiltered(false, true) },
                            onToggleTask = onToggleTask,
                            onCancelTask = { t -> onDeleteTask(t, true) },
                            onInspectTask = onInspectTask,
                            onOpenCompletedFile = onOpenCompletedFile,
                            onRefreshExpiredLink = onRefreshExpiredLink
                        )

                        VoltTab.DOWNLOADS -> DownloadsScreen(
                            tasks = tasks,
                            settings = settings,
                            initialFilter = downloadsFilterPreset,
                            initialSearchOpen = downloadsSearchPreset,
                            isExpandedWidth = isExpandedWidth,
                            onOpenAddUrl = { onOpenAddUrl(false, "") },
                            onTogglePauseAll = onTogglePauseAll,
                            onToggleTask = onToggleTask,
                            onDeleteTask = onDeleteTask,
                            onPauseBatch = onPauseBatch,
                            onResumeBatch = onResumeBatch,
                            onDeleteBatch = onDeleteBatch,
                            onInspectTask = onInspectTask,
                            onOpenCompletedFile = onOpenCompletedFile,
                            onRefreshExpiredLink = onRefreshExpiredLink
                        )

                        VoltTab.BROWSER -> BrowserScreen(
                            tabs = tabs,
                            activeTabIndex = activeTabIdx,
                            bookmarks = bookmarks,
                            settings = settings,
                            sniffedMedia = sniffed,
                            refreshTaskId = refreshTaskId,
                            navigateRequest = browserNavReq,
                            initialOpenSniffer = openBrowserSniffer,
                            isExpandedWidth = isExpandedWidth,
                            onConsumeNavigateRequest = onConsumeNavigateRequest,
                            onConsumeOpenSniffer = onConsumeOpenSniffer,
                            onSelectTab = onSelectBrowserTab,
                            onAddTab = onAddBrowserTab,
                            onCloseTab = onCloseBrowserTab,
                            onUpdateActiveTab = onUpdateActiveBrowserTab,
                            onToggleBookmark = onToggleBookmark,
                            onRemoveBookmark = onRemoveBookmark,
                            onMediaDetected = onMediaDetected,
                            onDownloadMedia = onDownloadMedia,
                            onApplyRefreshedLink = onApplyRefreshedLink,
                            onCancelRefreshMode = onCancelRefreshMode,
                            onClearSniffed = onClearSniffed,
                            onToggleDarkWebCss = onToggleDarkWebCss,
                            onOpenMagnetUrl = onOpenMagnetFromBrowser
                        )

                        VoltTab.VAULT -> VaultScreen(
                            tasks = tasks,
                            settings = settings,
                            vaultUnlocked = vaultUnlocked,
                            isExpandedWidth = isExpandedWidth,
                            onUnlockVault = onUnlockVault,
                            onLockVault = onLockVault,
                            onOpenSettingsForPin = { onSelectTab(VoltTab.SETTINGS) },
                            onImportVaultFile = onImportVaultFile,
                            onOpenAddVaultUrl = { onOpenAddUrl(true, "") },
                            onToggleTask = onToggleTask,
                            onDeleteTask = onDeleteTask,
                            onInspectTask = onInspectTask,
                            onOpenCompletedFile = onOpenCompletedFile,
                            onRefreshExpiredLink = onRefreshExpiredLink,
                            onShowMessage = onShowMessage
                        )

                        VoltTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            storageStats = storageStats,
                            isExpandedWidth = isExpandedWidth,
                            onUpdateSettings = onUpdateSettings,
                            onSetVaultPin = onSetVaultPin,
                            onOpenScheduler = { onOpenTool(PowerToolKind.SCHEDULER) },
                            onExportAllLinks = onExportAllLinks,
                            onShowMessage = onShowMessage
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: VoltTab, selected: Boolean) = when (tab) {
    VoltTab.DASHBOARD -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
    VoltTab.DOWNLOADS -> if (selected) Icons.Rounded.Download else Icons.Outlined.Download
    VoltTab.BROWSER -> if (selected) Icons.Rounded.Public else Icons.Outlined.Public
    VoltTab.VAULT -> if (selected) Icons.Rounded.Lock else Icons.Outlined.Lock
    VoltTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
