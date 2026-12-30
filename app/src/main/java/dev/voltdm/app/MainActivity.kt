package dev.voltdm.app

import android.Manifest
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import dev.voltdm.app.engine.BatchAndGrabber
import dev.voltdm.app.engine.DownloadController
import dev.voltdm.app.engine.TorrentParser
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.model.SniffedMedia
import dev.voltdm.app.ui.components.NewDownloadSheet
import dev.voltdm.app.ui.components.TaskInspectorSheet
import dev.voltdm.app.ui.screens.BrowserScreen
import dev.voltdm.app.ui.screens.DownloadsScreen
import dev.voltdm.app.ui.screens.ToolsScreen
import dev.voltdm.app.ui.screens.VaultAndSettingsScreen
import dev.voltdm.app.ui.theme.LocalVoltPalette
import dev.voltdm.app.ui.theme.VoltTheme
import kotlinx.coroutines.launch

private enum class VoltTab(val label: String) {
    DOWNLOADS("Downloads"),
    BROWSER("Browser"),
    TOOLS("Tools"),
    VAULT("Vault")
}

class MainActivity : ComponentActivity() {

    private lateinit var controller: DownloadController

    private val notifLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* non-blocking */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        controller = (application as VoltApplication).controller
        requestNotificationPermissionIfNeeded()
        handleIncomingIntent(intent)

        setContent {
            val settings by controller.settings.collectAsState()
            VoltTheme(useLightTheme = settings.useLightTheme) {
                VoltRootScreen(controller = controller)
            }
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
private fun VoltRootScreen(controller: DownloadController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val tasks by controller.tasks.collectAsState()
    val settings by controller.settings.collectAsState()
    val tabs by controller.tabs.collectAsState()
    val activeTabIdx by controller.activeTabIndex.collectAsState()
    val sniffed by controller.sniffedMedia.collectAsState()
    val refreshTaskId by controller.refreshTaskId.collectAsState()
    val browserNavReq by controller.browserNavigateRequest.collectAsState()
    val incomingUrl by controller.incomingUrl.collectAsState()
    val isWifi by controller.isWifiConnected.collectAsState()
    val vaultUnlocked by controller.vaultUnlocked.collectAsState()

    var currentTab by remember { mutableStateOf(VoltTab.DOWNLOADS) }
    var newDownloadInitial by remember { mutableStateOf<Triple<String, String, Map<String, String>>?>(null) }
    var inspectedTaskId by remember { mutableStateOf<String?>(null) }
    var clipboardUrl by remember { mutableStateOf<String?>(null) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    // Clipboard link sniffer on launch / tab focus
    LaunchedEffect(settings.clipboardMonitorEnabled) {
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

    // Handle external Share / View / Magnet intents
    LaunchedEffect(incomingUrl) {
        val inc = incomingUrl ?: return@LaunchedEffect
        if (inc.startsWith("magnet:", true)) {
            TorrentParser.parseMagnet(inc)?.let { tp ->
                controller.enqueueTorrentPreview(tp, settings.defaultThreads, false)
                scope.launch { snackbarHostState.showSnackbar("Magnet queued: ${tp.name}") }
            }
        } else {
            currentTab = VoltTab.DOWNLOADS
            newDownloadInitial = Triple(inc, "", emptyMap())
        }
        controller.clearIncomingUrl()
    }

    // Clean Android Back Gesture + Hardware Back navigation (never unexpectedly quits!)
    val inspectedTask = remember(tasks, inspectedTaskId) {
        inspectedTaskId?.let { id -> tasks.firstOrNull { it.id == id } }
    }

    BackHandler(enabled = true) {
        when {
            inspectedTask != null -> inspectedTaskId = null
            newDownloadInitial != null -> newDownloadInitial = null
            currentTab != VoltTab.DOWNLOADS -> currentTab = VoltTab.DOWNLOADS
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2000L) {
                    (context as? ComponentActivity)?.moveTaskToBack(true)
                } else {
                    lastBackPressMs = now
                    Toast.makeText(context, "Swipe/press back again to minimize VoltDM", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val p = LocalVoltPalette.current

    fun openCompleted(task: DownloadTask) {
        val intent = controller.openCompletedFile(task)
        if (intent == null) {
            scope.launch { snackbarHostState.showSnackbar("File missing or unavailable") }
            return
        }
        runCatching { context.startActivity(intent) }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("No app found to open ${task.fileName}") }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = p.bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = p.surface,
                contentColor = p.text
            ) {
                VoltTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    val icon = when (tab) {
                        VoltTab.DOWNLOADS -> Icons.Rounded.Bolt
                        VoltTab.BROWSER -> Icons.Rounded.Public
                        VoltTab.TOOLS -> Icons.Rounded.Build
                        VoltTab.VAULT -> Icons.Rounded.Lock
                    }
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = p.onAccent,
                            selectedTextColor = p.accentText,
                            indicatorColor = p.accent,
                            unselectedIconColor = p.textMuted,
                            unselectedTextColor = p.textMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (currentTab) {
                VoltTab.DOWNLOADS -> DownloadsScreen(
                    tasks = tasks,
                    settings = settings,
                    isWifi = isWifi,
                    clipboardCandidateUrl = clipboardUrl,
                    onDismissClipboard = { clipboardUrl = null },
                    onAddClipboardUrl = { url ->
                        clipboardUrl = null
                        if (url.startsWith("magnet:", true)) {
                            TorrentParser.parseMagnet(url)?.let { tp ->
                                controller.enqueueTorrentPreview(tp, settings.defaultThreads, false)
                                scope.launch { snackbarHostState.showSnackbar("Added Magnet: ${tp.name}") }
                            }
                        } else {
                            newDownloadInitial = Triple(url, "", emptyMap())
                        }
                    },
                    onOpenAddUrl = { newDownloadInitial = Triple("", "", emptyMap()) },
                    onOpenBrowser = { currentTab = VoltTab.BROWSER },
                    onTogglePauseAll = {
                        val anyActive = tasks.any { !it.isVault && (it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.PROBING) }
                        if (anyActive) controller.pauseAll() else controller.resumeAll()
                    },
                    onCycleGlobalLimit = {
                        val steps = listOf(0, 512, 2048, 10240)
                        val nextIdx = (steps.indexOf(settings.globalSpeedLimitKbps) + 1) % steps.size
                        controller.updateSettings { it.copy(globalSpeedLimitKbps = steps[nextIdx]) }
                    },
                    onToggleTask = { t ->
                        if (t.status == DownloadStatus.ACTIVE || t.status == DownloadStatus.PROBING || t.status == DownloadStatus.QUEUED) {
                            controller.pauseTask(t.id)
                        } else {
                            controller.resumeTask(t.id)
                        }
                    },
                    onInspectTask = { t -> inspectedTaskId = t.id },
                    onOpenCompletedFile = ::openCompleted,
                    onRefreshExpiredLink = { t ->
                        controller.startRefreshExpiredLink(t.id)
                        currentTab = VoltTab.BROWSER
                    }
                )

                VoltTab.BROWSER -> BrowserScreen(
                    tabs = tabs,
                    activeTabIndex = activeTabIdx,
                    settings = settings,
                    sniffedMedia = sniffed,
                    refreshTaskId = refreshTaskId,
                    navigateRequest = browserNavReq,
                    onConsumeNavigateRequest = { controller.clearBrowserNavigateRequest() },
                    onSelectTab = { controller.selectTab(it) },
                    onAddTab = { inc -> controller.addTab(inc) },
                    onCloseTab = { controller.closeTab(it) },
                    onUpdateActiveTab = { controller.updateActiveTab(it) },
                    onMediaDetected = { media -> controller.pushSniffedMedia(media) },
                    onDownloadMedia = { media: SniffedMedia ->
                        newDownloadInitial = Triple(media.url, media.fileName, media.headers)
                    },
                    onApplyRefreshedLink = { media ->
                        controller.completeRefreshExpiredLink(media.url, media.headers)
                        currentTab = VoltTab.DOWNLOADS
                        scope.launch { snackbarHostState.showSnackbar("Refreshed link & resuming download!") }
                    },
                    onCancelRefreshMode = { controller.cancelRefreshExpiredLink() },
                    onClearSniffed = { controller.clearSniffedMedia() },
                    onToggleDarkWebCss = {
                        controller.updateSettings { it.copy(darkWebCssEnabled = !it.darkWebCssEnabled) }
                    }
                )

                VoltTab.TOOLS -> ToolsScreen(
                    client = controller.engine.client,
                    settings = settings,
                    onEnqueueBatch = { urls, thr, vault ->
                        controller.addBatchDownloads(urls, thr, settings.wifiOnlyDefault, vault)
                    },
                    onInspectTorrentPreview = { tp, thr, vault ->
                        controller.enqueueTorrentPreview(tp, thr, vault)
                    },
                    onUpdateSettings = { controller.updateSettings(it) },
                    onExportAllLinks = { controller.exportAllLinksText() },
                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                )

                VoltTab.VAULT -> VaultAndSettingsScreen(
                    tasks = tasks,
                    settings = settings,
                    vaultUnlocked = vaultUnlocked,
                    onUnlockVault = { pin -> controller.unlockVault(pin) },
                    onLockVault = { controller.lockVault() },
                    onSetVaultPin = { pin -> controller.setVaultPin(pin) },
                    onUpdateSettings = { controller.updateSettings(it) },
                    onToggleTask = { t ->
                        if (t.status == DownloadStatus.ACTIVE || t.status == DownloadStatus.PROBING) {
                            controller.pauseTask(t.id)
                        } else {
                            controller.resumeTask(t.id)
                        }
                    },
                    onInspectTask = { t -> inspectedTaskId = t.id },
                    onOpenCompletedFile = ::openCompleted,
                    onRefreshExpiredLink = { t ->
                        controller.startRefreshExpiredLink(t.id)
                        currentTab = VoltTab.BROWSER
                    },
                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                )
            }
        }
    }

    // New Download Bottom Sheet
    newDownloadInitial?.let { (url, fileName, headers) ->
        NewDownloadSheet(
            initialUrl = url,
            initialFileName = fileName,
            initialHeaders = headers,
            pageUrl = tabs.getOrNull(activeTabIdx)?.url,
            defaultThreads = settings.defaultThreads,
            defaultWifiOnly = settings.wifiOnlyDefault,
            onProbe = { u, hdr -> controller.probeUrl(u, hdr) },
            onInspectHls = { u, hdr -> controller.inspectHlsVariants(u, hdr) },
            onConfirm = { finalUrl, finalName, thr, total, rangeOk, mime, isHls, vault, wifiOnly, cap, sched ->
                controller.addDownload(
                    url = finalUrl,
                    fileName = finalName,
                    threads = thr,
                    totalBytes = total,
                    supportsRange = rangeOk,
                    mimeType = mime,
                    isHls = isHls,
                    isVault = vault,
                    wifiOnly = wifiOnly,
                    speedLimitKbps = cap,
                    startImmediately = !sched,
                    scheduled = sched,
                    pageUrl = tabs.getOrNull(activeTabIdx)?.url,
                    headers = headers
                )
                newDownloadInitial = null
                if (!vault) currentTab = VoltTab.DOWNLOADS
            },
            onDismiss = { newDownloadInitial = null }
        )
    }

    // Task Telemetry Inspector Sheet
    inspectedTask?.let { task ->
        TaskInspectorSheet(
            task = task,
            onPauseResume = {
                if (task.status == DownloadStatus.ACTIVE || task.status == DownloadStatus.PROBING) {
                    controller.pauseTask(task.id)
                } else {
                    controller.resumeTask(task.id)
                }
            },
            onUpdateThreads = { thr -> controller.updateTaskThreads(task.id, thr) },
            onSetSpeedLimit = { kbps -> controller.setTaskSpeedLimit(task.id, kbps) },
            onRefreshExpiredLink = {
                inspectedTaskId = null
                controller.startRefreshExpiredLink(task.id)
                currentTab = VoltTab.BROWSER
            },
            onOpenFile = { openCompleted(task) },
            onShareFile = {
                controller.shareCompletedFile(task)?.let { intent ->
                    runCatching { context.startActivity(intent) }
                }
            },
            onDelete = { deleteFile ->
                inspectedTaskId = null
                controller.deleteTask(task.id, deleteFile)
            },
            onDismiss = { inspectedTaskId = null }
        )
    }
}
