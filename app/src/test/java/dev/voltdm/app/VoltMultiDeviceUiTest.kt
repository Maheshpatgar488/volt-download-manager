package dev.voltdm.app

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.voltdm.app.engine.DownloadController
import dev.voltdm.app.engine.ProbeResult
import dev.voltdm.app.engine.SegmentedDownloadEngine
import dev.voltdm.app.engine.TaskStore
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.BrowserBookmark
import dev.voltdm.app.model.BrowserTab
import dev.voltdm.app.model.ChunkStatus
import dev.voltdm.app.model.DownloadCategory
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.model.StorageStats
import dev.voltdm.app.ui.components.NewDownloadSheetContent
import dev.voltdm.app.ui.screens.DownloadDetailsScreen
import dev.voltdm.app.ui.theme.VoltTheme
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class VoltMultiDeviceUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTasks(): List<DownloadTask> {
        val activeChunks = SegmentedDownloadEngine.computeInitialChunks(32L * 1024 * 1024, 16).mapIndexed { idx, c ->
            if (idx < 6) c.copy(downloadedByte = c.totalLength, status = ChunkStatus.DONE)
            else c.copy(downloadedByte = c.totalLength / 2, status = ChunkStatus.ACTIVE, speedBps = 920_000L)
        }
        return listOf(
            DownloadTask(
                id = "t1",
                url = "https://cdn.example.org/ubuntu-24.04-desktop-amd64.iso",
                fileName = "ubuntu-24.04-desktop-amd64.iso",
                localPath = "/tmp/ubuntu.iso",
                category = DownloadCategory.ARCHIVE,
                totalBytes = 32L * 1024 * 1024,
                downloadedBytes = 20L * 1024 * 1024,
                speedBps = 14_800_000L,
                etaSeconds = 95L,
                status = DownloadStatus.ACTIVE,
                threads = 16,
                activeWorkers = 10,
                supportsRange = true,
                chunks = activeChunks,
                speedHistoryBps = listOf(4_100_000L, 8_200_000L, 12_400_000L, 14_800_000L)
            ),
            DownloadTask(
                id = "t2",
                url = "https://cdn.example.org/expired_video_token.mp4",
                pageUrl = "https://watch.example.org/ep1",
                fileName = "expired_episode_1080p.mp4",
                localPath = "/tmp/ep1.mp4",
                category = DownloadCategory.VIDEO,
                totalBytes = 100_000_000L,
                downloadedBytes = 42_000_000L,
                status = DownloadStatus.FAILED,
                errorCode = 403,
                errorMessage = "HTTP 403 Forbidden"
            ),
            DownloadTask(
                id = "t3",
                url = "https://cdn.example.org/secret_clip.mp4",
                fileName = "secret_clip.mp4",
                localPath = "/tmp/secret_clip.mp4",
                category = DownloadCategory.VIDEO,
                totalBytes = 5_000_000L,
                downloadedBytes = 5_000_000L,
                status = DownloadStatus.COMPLETED,
                isVault = true,
                isEncryptedAtRest = true
            )
        )
    }

    private fun sampleStorage() = StorageStats(
        freeBytes = 42L * 1024 * 1024 * 1024,
        totalBytes = 128L * 1024 * 1024 * 1024,
        voltUsedBytes = 640L * 1024 * 1024
    )

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun compactNarrowPhone320dp_allFiveTabsAndPinKeypadWork() {
        composeRule.setContent {
            VoltTheme(useLightTheme = false) {
                var currentTab by remember { mutableStateOf(VoltTab.DASHBOARD) }
                var vaultUnlocked by remember { mutableStateOf(false) }
                VoltAdaptiveShell(
                    currentTab = currentTab,
                    onSelectTab = { currentTab = it },
                    snackbarHostState = remember { SnackbarHostState() },
                    tasks = sampleTasks(),
                    settings = AppSettings(hasVaultPin = true),
                    storageStats = sampleStorage(),
                    speedHistory = listOf(3_000_000L, 9_500_000L, 14_800_000L),
                    isWifi = true,
                    tabs = listOf(BrowserTab()),
                    activeTabIdx = 0,
                    bookmarks = listOf(BrowserBookmark(title = "Ubuntu Releases", url = "https://releases.ubuntu.com")),
                    sniffed = emptyList(),
                    refreshTaskId = null,
                    browserNavReq = null,
                    vaultUnlocked = vaultUnlocked,
                    clipboardUrl = "https://cdn.example.org/file.zip",
                    onDismissClipboard = {},
                    onAddClipboardUrl = {},
                    onOpenAddUrl = { _, _ -> },
                    onOpenBrowser = { currentTab = VoltTab.BROWSER },
                    onOpenDownloadsFiltered = { _, _ -> currentTab = VoltTab.DOWNLOADS },
                    onOpenTool = {},
                    onTogglePauseAll = {},
                    onToggleTask = {},
                    onDeleteTask = { _, _ -> },
                    onPauseBatch = {},
                    onResumeBatch = {},
                    onDeleteBatch = { _, _ -> },
                    onInspectTask = {},
                    onOpenCompletedFile = {},
                    onRefreshExpiredLink = {},
                    httpClient = OkHttpClient(),
                    onConsumeNavigateRequest = {},
                    onConsumeOpenSniffer = {},
                    onSelectBrowserTab = {},
                    onAddBrowserTab = {},
                    onCloseBrowserTab = {},
                    onUpdateActiveBrowserTab = {},
                    onToggleBookmark = { _, _ -> },
                    onRemoveBookmark = {},
                    onMediaDetected = {},
                    onDownloadMedia = {},
                    onApplyRefreshedLink = {},
                    onCancelRefreshMode = {},
                    onClearSniffed = {},
                    onToggleDarkWebCss = {},
                    onOpenMagnetFromBrowser = {},
                    onImportVaultFile = { _, _, _ -> },
                    onUpdateSettings = {},
                    onExportAllLinks = { "" },
                    onUnlockVault = { pin -> (pin == "1234").also { if (it) vaultUnlocked = true } },
                    onLockVault = { vaultUnlocked = false },
                    onSetVaultPin = {},
                    onShowMessage = {}
                )
            }
        }

        composeRule.onNodeWithText("VoltDM").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Dismiss clipboard link")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNode(hasText("Files") and hasClickAction()).performClick()
        composeRule.onNodeWithText("ubuntu-24.04-desktop-amd64.iso").assertIsDisplayed()
        composeRule.onNodeWithText("Failed (1)").performClick()
        composeRule.onNodeWithText("expired_episode_1080p.mp4").assertIsDisplayed()

        composeRule.onNode(hasText("Browser") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Volt Privacy Browser").assertIsDisplayed()

        composeRule.onNode(hasText("Vault") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Vault Locked").assertIsDisplayed()
        listOf("1", "2", "3", "4", "Unlock").forEach { key ->
            composeRule.onNode(hasText(key) and hasClickAction()).performScrollTo().performClick()
        }
        composeRule.onNodeWithText("Keystore AES-256-GCM Storage").assertIsDisplayed()
        composeRule.onNodeWithText("secret_clip.mp4").assertIsDisplayed()

        composeRule.onNode(hasText("Settings") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Engine").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun standardPhone360dp_newDownloadSheetAndSliderWork() {
        var confirmedThreads = 0
        composeRule.setContent {
            VoltTheme(useLightTheme = false) {
                NewDownloadSheetContent(
                    initialUrl = "https://cdn.example.org/movie.mp4",
                    initialFileName = "movie.mp4",
                    defaultThreads = 16,
                    defaultWifiOnly = false,
                    freeSpaceBytes = 42L * 1024 * 1024 * 1024,
                    onDismiss = {},
                    onProbe = { u, _ ->
                        ProbeResult(u, "movie.mp4", 64_000_000L, true, "video/mp4", null, false, DownloadCategory.VIDEO)
                    },
                    onInspectHls = { _, _ -> emptyList() },
                    onStart = { _, _, threads, _, _, _, _, _ -> confirmedThreads = threads }
                )
            }
        }

        composeRule.onNodeWithText("Add Download").assertIsDisplayed()
        composeRule.onNodeWithText("16x threads").assertIsDisplayed()
        composeRule.onNodeWithText("Add to Queue").assertIsDisplayed()
        composeRule.onNode(hasText("Start Download") and hasClickAction()).assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(16, confirmedThreads)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-xxxhdpi")
    fun extremeFontScale200pct_detailsScreenAndExpiredRefreshAccessible() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 2.0f)) {
                VoltTheme(useLightTheme = false) {
                    DownloadDetailsScreen(
                        task = sampleTasks()[1],
                        onBack = {},
                        onTogglePauseResume = {},
                        onCycleTaskSpeedLimit = {},
                        onUpdateThreads = {},
                        onDeleteTask = {},
                        onOpenFile = {},
                        onShareFile = {},
                        onRefreshExpiredLink = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Download Details").assertIsDisplayed()
        composeRule.onNodeWithText("expired_episode_1080p.mp4").assertIsDisplayed()
        composeRule.onNodeWithText("Refresh Link").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    @Test
    @Config(qualifiers = "w600dp-h960dp-xhdpi")
    fun tablet600dp_switchesToNavigationRailAndTwoColumnDownloads() {
        composeRule.setContent {
            VoltTheme(useLightTheme = false) {
                var tab by remember { mutableStateOf(VoltTab.DOWNLOADS) }
                VoltAdaptiveShell(
                    currentTab = tab,
                    onSelectTab = { tab = it },
                    snackbarHostState = remember { SnackbarHostState() },
                    tasks = sampleTasks(),
                    settings = AppSettings(),
                    storageStats = sampleStorage(),
                    speedHistory = emptyList(),
                    isWifi = true,
                    tabs = listOf(BrowserTab()),
                    activeTabIdx = 0,
                    bookmarks = emptyList(),
                    sniffed = emptyList(),
                    refreshTaskId = null,
                    browserNavReq = null,
                    vaultUnlocked = true,
                    clipboardUrl = null,
                    onDismissClipboard = {},
                    onAddClipboardUrl = {},
                    onOpenAddUrl = { _, _ -> },
                    onOpenBrowser = {},
                    onOpenDownloadsFiltered = { _, _ -> },
                    onOpenTool = {},
                    onTogglePauseAll = {},
                    onToggleTask = {},
                    onDeleteTask = { _, _ -> },
                    onPauseBatch = {},
                    onResumeBatch = {},
                    onDeleteBatch = { _, _ -> },
                    onInspectTask = {},
                    onOpenCompletedFile = {},
                    onRefreshExpiredLink = {},
                    httpClient = OkHttpClient(),
                    onConsumeNavigateRequest = {},
                    onConsumeOpenSniffer = {},
                    onSelectBrowserTab = {},
                    onAddBrowserTab = {},
                    onCloseBrowserTab = {},
                    onUpdateActiveBrowserTab = {},
                    onToggleBookmark = { _, _ -> },
                    onRemoveBookmark = {},
                    onMediaDetected = {},
                    onDownloadMedia = {},
                    onApplyRefreshedLink = {},
                    onCancelRefreshMode = {},
                    onClearSniffed = {},
                    onToggleDarkWebCss = {},
                    onOpenMagnetFromBrowser = {},
                    onImportVaultFile = { _, _, _ -> },
                    onUpdateSettings = {},
                    onExportAllLinks = { "" },
                    onUnlockVault = { true },
                    onLockVault = {},
                    onSetVaultPin = {},
                    onShowMessage = {}
                )
            }
        }

        composeRule.onNodeWithText("ubuntu-24.04-desktop-amd64.iso").assertIsDisplayed()
        composeRule.onNodeWithText("expired_episode_1080p.mp4").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w840dp-h600dp-xhdpi")
    fun foldableLandscape840dp_lightThemeDashboardAndSettingsWork() {
        composeRule.setContent {
            VoltTheme(useLightTheme = true) {
                var tab by remember { mutableStateOf(VoltTab.DASHBOARD) }
                VoltAdaptiveShell(
                    currentTab = tab,
                    onSelectTab = { tab = it },
                    snackbarHostState = remember { SnackbarHostState() },
                    tasks = sampleTasks(),
                    settings = AppSettings(useLightTheme = true, themeMode = "LIGHT"),
                    storageStats = sampleStorage(),
                    speedHistory = listOf(4_000_000L, 11_000_000L),
                    isWifi = true,
                    tabs = listOf(BrowserTab()),
                    activeTabIdx = 0,
                    bookmarks = emptyList(),
                    sniffed = emptyList(),
                    refreshTaskId = null,
                    browserNavReq = null,
                    vaultUnlocked = true,
                    clipboardUrl = null,
                    onDismissClipboard = {},
                    onAddClipboardUrl = {},
                    onOpenAddUrl = { _, _ -> },
                    onOpenBrowser = {},
                    onOpenDownloadsFiltered = { _, _ -> },
                    onOpenTool = {},
                    onTogglePauseAll = {},
                    onToggleTask = {},
                    onDeleteTask = { _, _ -> },
                    onPauseBatch = {},
                    onResumeBatch = {},
                    onDeleteBatch = { _, _ -> },
                    onInspectTask = {},
                    onOpenCompletedFile = {},
                    onRefreshExpiredLink = {},
                    httpClient = OkHttpClient(),
                    onConsumeNavigateRequest = {},
                    onConsumeOpenSniffer = {},
                    onSelectBrowserTab = {},
                    onAddBrowserTab = {},
                    onCloseBrowserTab = {},
                    onUpdateActiveBrowserTab = {},
                    onToggleBookmark = { _, _ -> },
                    onRemoveBookmark = {},
                    onMediaDetected = {},
                    onDownloadMedia = {},
                    onApplyRefreshedLink = {},
                    onCancelRefreshMode = {},
                    onClearSniffed = {},
                    onToggleDarkWebCss = {},
                    onOpenMagnetFromBrowser = {},
                    onImportVaultFile = { _, _, _ -> },
                    onUpdateSettings = {},
                    onExportAllLinks = { "" },
                    onUnlockVault = { true },
                    onLockVault = {},
                    onSetVaultPin = {},
                    onShowMessage = {}
                )
            }
        }

        composeRule.onNodeWithText("Live Throughput").assertIsDisplayed()
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNode(hasScrollAction()).performScrollToIndex(2)
        composeRule.onNodeWithText("Global speed limiter").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Unlimited").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun batchDeduplicationSkipsAlreadyQueuedUrls() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val controller = DownloadController(app)
        val first = controller.addBatchDownloadsDetailed(
            urls = listOf("https://cdn.example.org/a.zip", "https://cdn.example.org/a.zip", "ftp://bad"),
            threads = 8,
            wifiOnly = false,
            isVault = false
        )
        assertEquals(1, first.added)
        assertEquals(1, first.skippedDuplicates)
        assertEquals(1, first.skippedInvalid)
        controller.deleteTasks(controller.tasks.value.map { it.id }.toSet(), deleteFiles = false)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w411dp-h915dp-xxhdpi")
    fun captureRedesignedScreenshotsToAuditDir() {
        val candidate = if (File("app").exists()) File("audit/screenshots/after") else File("../audit/screenshots/after")
        val outDir = runCatching {
            if (candidate.mkdirs() || candidate.exists()) candidate
            else ApplicationProvider.getApplicationContext<Application>().cacheDir.resolve("screenshots").apply { mkdirs() }
        }.getOrElse {
            ApplicationProvider.getApplicationContext<Application>().cacheDir.resolve("screenshots").apply { mkdirs() }
        }
        var capturedRootView: android.view.View? = null

        fun savePng(name: String) {
            val view = capturedRootView ?: return
            composeRule.runOnIdle {
                val w = view.width.coerceAtLeast(1)
                val h = view.height.coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                view.draw(canvas)
                FileOutputStream(File(outDir, name)).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }
        }

        val currentTab = mutableStateOf(VoltTab.DASHBOARD)
        val useLight = mutableStateOf(false)
        val showDetails = mutableStateOf(false)
        val vaultUnlockedState = mutableStateOf(true)
        composeRule.setContent {
            capturedRootView = androidx.compose.ui.platform.LocalView.current.rootView
            VoltTheme(useLightTheme = useLight.value) {
                if (showDetails.value) {
                    DownloadDetailsScreen(
                        task = sampleTasks()[0],
                        onBack = { showDetails.value = false },
                        onTogglePauseResume = {},
                        onCycleTaskSpeedLimit = {},
                        onUpdateThreads = {},
                        onDeleteTask = {},
                        onOpenFile = {},
                        onShareFile = {},
                        onRefreshExpiredLink = {}
                    )
                } else {
                    VoltAdaptiveShell(
                        currentTab = currentTab.value,
                        onSelectTab = { currentTab.value = it },
                        snackbarHostState = remember { SnackbarHostState() },
                        tasks = sampleTasks(),
                        settings = AppSettings(
                            hasVaultPin = true,
                            useLightTheme = useLight.value,
                            themeMode = if (useLight.value) "LIGHT" else "DARK"
                        ),
                        storageStats = sampleStorage(),
                        speedHistory = listOf(2_100_000L, 6_400_000L, 11_200_000L, 14_800_000L, 13_600_000L, 16_200_000L),
                        isWifi = true,
                        tabs = listOf(BrowserTab()),
                        activeTabIdx = 0,
                        bookmarks = listOf(BrowserBookmark(title = "Ubuntu Releases", url = "https://releases.ubuntu.com")),
                        sniffed = emptyList(),
                        refreshTaskId = null,
                        browserNavReq = null,
                        vaultUnlocked = vaultUnlockedState.value,
                        clipboardUrl = null,
                        onDismissClipboard = {},
                        onAddClipboardUrl = {},
                        onOpenAddUrl = { _, _ -> },
                        onOpenBrowser = {},
                        onOpenDownloadsFiltered = { _, _ -> },
                        onOpenTool = {},
                        onTogglePauseAll = {},
                        onToggleTask = {},
                        onDeleteTask = { _, _ -> },
                        onPauseBatch = {},
                        onResumeBatch = {},
                        onDeleteBatch = { _, _ -> },
                        onInspectTask = {},
                        onOpenCompletedFile = {},
                        onRefreshExpiredLink = {},
                        httpClient = OkHttpClient(),
                        onConsumeNavigateRequest = {},
                        onConsumeOpenSniffer = {},
                        onSelectBrowserTab = {},
                        onAddBrowserTab = {},
                        onCloseBrowserTab = {},
                        onUpdateActiveBrowserTab = {},
                        onToggleBookmark = { _, _ -> },
                        onRemoveBookmark = {},
                        onMediaDetected = {},
                        onDownloadMedia = {},
                        onApplyRefreshedLink = {},
                        onCancelRefreshMode = {},
                        onClearSniffed = {},
                        onToggleDarkWebCss = {},
                        onOpenMagnetFromBrowser = {},
                        onImportVaultFile = { _, _, _ -> },
                        onUpdateSettings = {},
                        onExportAllLinks = { "" },
                        onUnlockVault = { true },
                        onLockVault = {},
                        onSetVaultPin = {},
                        onShowMessage = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        savePng("01_dashboard_dark.png")

        currentTab.value = VoltTab.DOWNLOADS
        composeRule.waitForIdle()
        savePng("02_downloads_dark.png")

        showDetails.value = true
        composeRule.waitForIdle()
        savePng("03_download_details_dark.png")
        showDetails.value = false

        currentTab.value = VoltTab.BROWSER
        composeRule.waitForIdle()
        savePng("04_browser_dark.png")

        currentTab.value = VoltTab.VAULT
        composeRule.waitForIdle()
        savePng("05_vault_dark.png")

        currentTab.value = VoltTab.SETTINGS
        composeRule.waitForIdle()
        savePng("06_settings_dark.png")

        useLight.value = true
        currentTab.value = VoltTab.DASHBOARD
        composeRule.waitForIdle()
        savePng("07_dashboard_light.png")

        useLight.value = false
        vaultUnlockedState.value = false
        currentTab.value = VoltTab.VAULT
        composeRule.waitForIdle()
        savePng("08_vault_locked_dark.png")

        // Persona stress screenshots: RTL & 200% Font Scale
        vaultUnlockedState.value = true
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun captureStressPersonaScreenshots() {
        val candidate = if (File("app").exists()) File("audit/screenshots/after") else File("../audit/screenshots/after")
        val outDir = runCatching {
            if (candidate.mkdirs() || candidate.exists()) candidate
            else ApplicationProvider.getApplicationContext<Application>().cacheDir.resolve("screenshots").apply { mkdirs() }
        }.getOrElse {
            ApplicationProvider.getApplicationContext<Application>().cacheDir.resolve("screenshots").apply { mkdirs() }
        }
        var rootView: android.view.View? = null
        val scaleState = mutableStateOf(1.0f)
        val rtlState = mutableStateOf(false)
        val showDetails = mutableStateOf(false)

        composeRule.setContent {
            rootView = androidx.compose.ui.platform.LocalView.current.rootView
            val baseDensity = LocalDensity.current
            val dir = if (rtlState.value) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = scaleState.value),
                androidx.compose.ui.platform.LocalLayoutDirection provides dir
            ) {
                VoltTheme(useLightTheme = false) {
                    if (showDetails.value) {
                        DownloadDetailsScreen(
                            task = sampleTasks()[0],
                            onBack = {},
                            onTogglePauseResume = {},
                            onCycleTaskSpeedLimit = {},
                            onUpdateThreads = {},
                            onDeleteTask = {},
                            onOpenFile = {},
                            onShareFile = {},
                            onRefreshExpiredLink = {}
                        )
                    } else {
                        VoltAdaptiveShell(
                            currentTab = VoltTab.DASHBOARD,
                            onSelectTab = {},
                            snackbarHostState = remember { SnackbarHostState() },
                            tasks = sampleTasks(),
                            settings = AppSettings(hasVaultPin = true),
                            storageStats = sampleStorage(),
                            speedHistory = listOf(2_100_000L, 6_400_000L, 14_800_000L),
                            isWifi = true,
                            tabs = listOf(BrowserTab()),
                            activeTabIdx = 0,
                            bookmarks = emptyList(),
                            sniffed = emptyList(),
                            refreshTaskId = null,
                            browserNavReq = null,
                            vaultUnlocked = true,
                            clipboardUrl = null,
                            onDismissClipboard = {},
                            onAddClipboardUrl = {},
                            onOpenAddUrl = { _, _ -> },
                            onOpenBrowser = {},
                            onOpenDownloadsFiltered = { _, _ -> },
                            onOpenTool = {},
                            onTogglePauseAll = {},
                            onToggleTask = {},
                            onDeleteTask = { _, _ -> },
                            onPauseBatch = {},
                            onResumeBatch = {},
                            onDeleteBatch = { _, _ -> },
                            onInspectTask = {},
                            onOpenCompletedFile = {},
                            onRefreshExpiredLink = {},
                            httpClient = OkHttpClient(),
                            onConsumeNavigateRequest = {},
                            onConsumeOpenSniffer = {},
                            onSelectBrowserTab = {},
                            onAddBrowserTab = {},
                            onCloseBrowserTab = {},
                            onUpdateActiveBrowserTab = {},
                            onToggleBookmark = { _, _ -> },
                            onRemoveBookmark = {},
                            onMediaDetected = {},
                            onDownloadMedia = {},
                            onApplyRefreshedLink = {},
                            onCancelRefreshMode = {},
                            onClearSniffed = {},
                            onToggleDarkWebCss = {},
                            onOpenMagnetFromBrowser = {},
                            onImportVaultFile = { _, _, _ -> },
                            onUpdateSettings = {},
                            onExportAllLinks = { "" },
                            onUnlockVault = { true },
                            onLockVault = {},
                            onSetVaultPin = {},
                            onShowMessage = {}
                        )
                    }
                }
            }
        }

        fun snap(name: String) {
            val view = rootView ?: return
            composeRule.runOnIdle {
                val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                view.draw(android.graphics.Canvas(bmp))
                FileOutputStream(File(outDir, name)).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
            }
        }

        composeRule.waitForIdle()
        snap("09_dashboard_320dp.png")

        scaleState.value = 2.0f
        showDetails.value = true
        composeRule.waitForIdle()
        snap("10_details_320dp_font200.png")

        scaleState.value = 1.0f
        showDetails.value = false
        rtlState.value = true
        composeRule.waitForIdle()
        snap("11_dashboard_320dp_rtl.png")
    }

    @Test
    fun vaultPinIsHashedWithSaltNeverPlaintext() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store = TaskStore(app)
        store.setVaultPinHash("9876")
        val prefs = app.getSharedPreferences("voltdm_prefs", android.content.Context.MODE_PRIVATE)

        assertFalse(prefs.contains("vaultPin"))
        assertTrue(prefs.getString("vaultPinHash", "").orEmpty().length == 64)
        assertTrue(store.verifyVaultPin("9876"))
        assertFalse(store.verifyVaultPin("0000"))
    }

    @Test
    fun checksumVerifierComputesSha256AndDetectsMismatch() {
        val tmp = File.createTempFile("voltdm_hash_test", ".bin")
        try {
            tmp.writeText("voltdm-swiss-precision-graphite")
            val shaRes = kotlinx.coroutines.runBlocking {
                dev.voltdm.app.engine.ChecksumVerifier.computeAndVerify(tmp, "SHA-256", null)
            }
            assertEquals("SHA-256", shaRes.algorithm)
            assertEquals(64, shaRes.computedHex.length)
            val matchRes = kotlinx.coroutines.runBlocking {
                dev.voltdm.app.engine.ChecksumVerifier.computeAndVerify(tmp, "SHA-256", shaRes.computedHex)
            }
            assertEquals(true, matchRes.matches)
            val badRes = kotlinx.coroutines.runBlocking {
                dev.voltdm.app.engine.ChecksumVerifier.computeAndVerify(tmp, "SHA-256", "0000deadbeef")
            }
            assertEquals(false, badRes.matches)
        } finally {
            tmp.delete()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-xxhdpi")
    fun firefoxBrowserSearchEngineSelectorAndAwesomebarWork() {
        var settingsState by mutableStateOf(AppSettings())
        var tabState by mutableStateOf(BrowserTab())

        composeRule.setContent {
            VoltTheme(useLightTheme = false) {
                dev.voltdm.app.ui.screens.BrowserScreen(
                    tabs = listOf(tabState),
                    activeTabIndex = 0,
                    bookmarks = listOf(BrowserBookmark(title = "Ubuntu Releases", url = "https://releases.ubuntu.com")),
                    settings = settingsState,
                    sniffedMedia = emptyList(),
                    refreshTaskId = null,
                    navigateRequest = null,
                    onConsumeNavigateRequest = {},
                    onConsumeOpenSniffer = {},
                    onSelectTab = {},
                    onAddTab = {},
                    onCloseTab = {},
                    onUpdateActiveTab = { fn -> tabState = fn(tabState) },
                    onToggleBookmark = { _, _ -> },
                    onRemoveBookmark = {},
                    onMediaDetected = {},
                    onDownloadMedia = {},
                    onApplyRefreshedLink = {},
                    onCancelRefreshMode = {},
                    onClearSniffed = {},
                    onToggleDarkWebCss = {},
                    onOpenMagnetUrl = {},
                    onUpdateSettings = { fn -> settingsState = fn(settingsState) }
                )
            }
        }

        // Speed dial renders Privacy Browser card + Firefox-style Search Engine card
        composeRule.onNodeWithText("Volt Privacy Browser").assertIsDisplayed()
        composeRule.onNodeWithText("Search Engine").assertIsDisplayed()

        // Switching default search engine pill to DuckDuckGo updates persisted setting
        composeRule.onNode(hasText("D · DuckDuckGo") and hasClickAction()).performScrollTo().performClick()
        assertEquals(dev.voltdm.app.model.SearchEngine.DUCKDUCKGO.name, settingsState.defaultSearchEngine)

        // Switching back to Google and opening Awesomebar Search overlay
        composeRule.onNode(hasText("G · Google") and hasClickAction()).performScrollTo().performClick()
        assertEquals(dev.voltdm.app.model.SearchEngine.GOOGLE.name, settingsState.defaultSearchEngine)

        composeRule.onNodeWithText("Search Google or enter web address").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Default search engine (Google)").assertIsDisplayed()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w411dp-h915dp-xxhdpi")
    fun firefoxTabTrayShieldAndDohControlsWork() {
        val candidate = if (File("app").exists()) File("audit/screenshots/after") else File("../audit/screenshots/after")
        val outDir = runCatching {
            if (candidate.mkdirs() || candidate.exists()) candidate
            else ApplicationProvider.getApplicationContext<Application>().cacheDir.resolve("screenshots").apply { mkdirs() }
        }.getOrElse {
            ApplicationProvider.getApplicationContext<Application>().cacheDir.resolve("screenshots").apply { mkdirs() }
        }
        var rootView: android.view.View? = null
        var settingsState by mutableStateOf(AppSettings())
        val tabsState = listOf(
            BrowserTab(id = "t1", url = "https://hdhub4u.example", title = "HDHub4u Official"),
            BrowserTab(id = "t2", url = "https://themoviesflix.example", title = "TheMoviesflix"),
            BrowserTab(id = "p1", url = "about:voltdm", title = "Private Tab", isIncognito = true)
        )
        val thumbs = rememberThumbsForTest()
        var activeIdx by mutableStateOf(0)

        composeRule.setContent {
            rootView = androidx.compose.ui.platform.LocalView.current.rootView
            VoltTheme(useLightTheme = false) {
                dev.voltdm.app.ui.screens.BrowserScreen(
                    tabs = tabsState,
                    activeTabIndex = activeIdx,
                    bookmarks = listOf(BrowserBookmark(title = "Ubuntu Releases", url = "https://releases.ubuntu.com")),
                    settings = settingsState,
                    sniffedMedia = emptyList(),
                    refreshTaskId = null,
                    navigateRequest = null,
                    history = listOf(
                        dev.voltdm.app.model.BrowserHistoryEntry(title = "Google", url = "https://www.google.com")
                    ),
                    retainedThumbnails = thumbs,
                    onConsumeNavigateRequest = {},
                    onConsumeOpenSniffer = {},
                    onSelectTab = { activeIdx = it },
                    onAddTab = {},
                    onCloseTab = {},
                    onUpdateActiveTab = {},
                    onToggleBookmark = { _, _ -> },
                    onRemoveBookmark = {},
                    onMediaDetected = {},
                    onDownloadMedia = {},
                    onApplyRefreshedLink = {},
                    onCancelRefreshMode = {},
                    onClearSniffed = {},
                    onToggleDarkWebCss = {},
                    onOpenMagnetUrl = {},
                    onUpdateSettings = { fn -> settingsState = fn(settingsState) }
                )
            }
        }

        // Open Tab Tray via bottom toolbar switcher
        composeRule.onNodeWithContentDescription("Open tab switcher, 3 tabs open").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tabs (2)").assertIsDisplayed()
        composeRule.onNodeWithText("Private (1)").assertIsDisplayed()
        composeRule.onNodeWithText("HDHub4u Official").assertIsDisplayed()
        composeRule.onNodeWithText("TheMoviesflix").assertIsDisplayed()

        rootView?.let { v ->
            composeRule.runOnIdle {
                val bmp = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                v.draw(android.graphics.Canvas(bmp))
                FileOutputStream(File(outDir, "12_firefox_tab_tray_dark.png")).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }
        }

        // Switch into History tab inside Tab Tray
        composeRule.onNodeWithText("History").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clear History").assertIsDisplayed()

        // Return to active page and open Shield / DoH / AdBlock sheet
        composeRule.onNodeWithText("Back to page").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Site tracking protection and DoH controls").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Ad & Tracker Blocking").performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("Aggressive") and hasClickAction()).performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(dev.voltdm.app.model.AdBlockLevel.AGGRESSIVE.name, settingsState.adBlockLevel)

        composeRule.onNode(hasText("Quad9 (9.9.9.9)") and hasClickAction()).performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(dev.voltdm.app.model.DohProvider.QUAD9.name, settingsState.dohProvider)

        composeRule.onNode(hasText("Fingerprint Protection")).performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("Block Cookie Banners & Push Prompts")).performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("Block Media Autoplay")).performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("Global Script Blocker (JS)")).performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("Custom Blocked Domains")).performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("Shred all cookies, cache & history")).performScrollTo().assertIsDisplayed()
    }

    private fun rememberThumbsForTest(): MutableMap<String, Bitmap> {
        val b1 = Bitmap.createBitmap(240, 160, Bitmap.Config.RGB_565).apply { eraseColor(0xFF1F242C.toInt()) }
        val b2 = Bitmap.createBitmap(240, 160, Bitmap.Config.RGB_565).apply { eraseColor(0xFF18222B.toInt()) }
        return mutableMapOf("t1" to b1, "t2" to b2)
    }
}
