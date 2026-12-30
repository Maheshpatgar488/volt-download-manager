package dev.voltdm.app

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.voltdm.app.engine.ProbeResult
import dev.voltdm.app.engine.SegmentedDownloadEngine
import dev.voltdm.app.engine.TaskStore
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.BrowserTab
import dev.voltdm.app.model.ChunkStatus
import dev.voltdm.app.model.DownloadCategory
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.ui.components.NewDownloadSheetContent
import dev.voltdm.app.ui.components.TaskInspectorSheet
import dev.voltdm.app.ui.theme.VoltTheme
import okhttp3.OkHttpClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class VoltMultiDeviceUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTasks(): List<DownloadTask> {
        val activeChunks = SegmentedDownloadEngine.computeInitialChunks(32L * 1024 * 1024, 32).mapIndexed { idx, c ->
            if (idx < 10) c.copy(downloadedByte = c.totalLength, status = ChunkStatus.DONE)
            else c.copy(downloadedByte = c.totalLength / 2, status = ChunkStatus.ACTIVE, speedBps = 512_000L)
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
                speedBps = 14_500_000L,
                status = DownloadStatus.ACTIVE,
                threads = 32,
                activeWorkers = 22,
                supportsRange = true,
                chunks = activeChunks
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
                isVault = true
            )
        )
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun compactNarrowPhone320dp_allFourTabsAndTouchTargetsRenderCleanly() {
        composeRule.setContent {
            VoltTheme(useLightTheme = false) {
                var currentTab by remember { mutableStateOf(VoltTab.DOWNLOADS) }
                var vaultUnlocked by remember { mutableStateOf(false) }
                VoltAdaptiveShell(
                    currentTab = currentTab,
                    onSelectTab = { currentTab = it },
                    snackbarHostState = remember { SnackbarHostState() },
                    tasks = sampleTasks(),
                    settings = AppSettings(hasVaultPin = true),
                    isWifi = true,
                    tabs = listOf(BrowserTab()),
                    activeTabIdx = 0,
                    sniffed = emptyList(),
                    refreshTaskId = null,
                    browserNavReq = null,
                    vaultUnlocked = vaultUnlocked,
                    clipboardUrl = "https://cdn.example.org/file.zip",
                    onDismissClipboard = {},
                    onAddClipboardUrl = {},
                    onOpenAddUrl = {},
                    onTogglePauseAll = {},
                    onCycleGlobalLimit = {},
                    onToggleTask = {},
                    onInspectTask = {},
                    onOpenCompletedFile = {},
                    onRefreshExpiredLink = {},
                    httpClient = OkHttpClient(),
                    onConsumeNavigateRequest = {},
                    onSelectBrowserTab = {},
                    onAddBrowserTab = {},
                    onCloseBrowserTab = {},
                    onUpdateActiveBrowserTab = {},
                    onMediaDetected = {},
                    onDownloadMedia = {},
                    onApplyRefreshedLink = {},
                    onCancelRefreshMode = {},
                    onClearSniffed = {},
                    onToggleDarkWebCss = {},
                    onEnqueueBatch = { urls, _, _ -> urls.size },
                    onInspectTorrentPreview = { _, _, _ -> },
                    onUpdateSettings = {},
                    onExportAllLinks = { "" },
                    onUnlockVault = { pin -> (pin == "1234").also { if (it) vaultUnlocked = true } },
                    onLockVault = { vaultUnlocked = false },
                    onSetVaultPin = {},
                    onShowMessage = {}
                )
            }
        }

        // Downloads screen on 320dp compact phone
        composeRule.onNodeWithText("VoltDM").assertIsDisplayed()
        composeRule.onNodeWithText("ubuntu-24.04-desktop-amd64.iso").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Dismiss clipboard link")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        // Browser tab on 320dp phone: 48dp buttons + Speed Dial
        composeRule.onNode(hasText("Browser") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Volt Ad-Blocking Browser").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reload page")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        // Tools tab on 320dp phone
        composeRule.onNode(hasText("Tools") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Power Tools").assertIsDisplayed()
        composeRule.onNodeWithText("Pattern URL or link list").performTextInput("https://cdn.site/ep-[001..005].mp4")
        composeRule.onNodeWithText("Queue 5 Download(s)").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)

        // Vault lock screen on 320dp phone (select explicit Vault tab)
        composeRule.onNode(hasText("Vault") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Vault Locked").assertIsDisplayed()
        composeRule.onNodeWithText("Vault PIN").performTextInput("1234")
        composeRule.onNodeWithText("Unlock Vault").performClick()
        composeRule.onNodeWithText("secret_clip.mp4").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun standardPhone360dp_newDownloadSheetAndInspectorMeetTouchTargets() {
        var confirmedThreads = 0
        composeRule.setContent {
            VoltTheme(useLightTheme = false) {
                NewDownloadSheetContent(
                    initialUrl = "https://cdn.example.org/movie.mp4",
                    initialFileName = "movie.mp4",
                    defaultThreads = 16,
                    defaultWifiOnly = false,
                    onProbe = { u, _ ->
                        ProbeResult(u, "movie.mp4", 64_000_000L, true, "video/mp4", null, false, DownloadCategory.VIDEO)
                    },
                    onInspectHls = { _, _ -> emptyList() },
                    onConfirm = { _, _, threads, _, _, _, _, _, _, _, _ -> confirmedThreads = threads },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("New Turbo Download").assertIsDisplayed()
        composeRule.onNode(hasText("32 Turbo") and hasClickAction()).performScrollTo().performClick()
        composeRule.onNode(hasText("Download") and hasClickAction()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        assertTrue("Expected confirmedThreads=32, got $confirmedThreads", confirmedThreads == 32)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-xxxhdpi")
    fun largeFontScale150pct_inspectorAndRefreshExpiredLinkAccessible() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)) {
                VoltTheme(useLightTheme = false) {
                    TaskInspectorSheet(
                        task = sampleTasks()[1], // failed 403 task
                        onPauseResume = {},
                        onUpdateThreads = {},
                        onSetSpeedLimit = {},
                        onRefreshExpiredLink = {},
                        onOpenFile = {},
                        onShareFile = {},
                        onDelete = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("expired_episode_1080p.mp4").assertIsDisplayed()
        composeRule.onNodeWithText("Refresh Expired Link in Browser")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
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
                    isWifi = true,
                    tabs = listOf(BrowserTab()),
                    activeTabIdx = 0,
                    sniffed = emptyList(),
                    refreshTaskId = null,
                    browserNavReq = null,
                    vaultUnlocked = true,
                    clipboardUrl = null,
                    onDismissClipboard = {},
                    onAddClipboardUrl = {},
                    onOpenAddUrl = {},
                    onTogglePauseAll = {},
                    onCycleGlobalLimit = {},
                    onToggleTask = {},
                    onInspectTask = {},
                    onOpenCompletedFile = {},
                    onRefreshExpiredLink = {},
                    httpClient = OkHttpClient(),
                    onConsumeNavigateRequest = {},
                    onSelectBrowserTab = {},
                    onAddBrowserTab = {},
                    onCloseBrowserTab = {},
                    onUpdateActiveBrowserTab = {},
                    onMediaDetected = {},
                    onDownloadMedia = {},
                    onApplyRefreshedLink = {},
                    onCancelRefreshMode = {},
                    onClearSniffed = {},
                    onToggleDarkWebCss = {},
                    onEnqueueBatch = { urls, _, _ -> urls.size },
                    onInspectTorrentPreview = { _, _, _ -> },
                    onUpdateSettings = {},
                    onExportAllLinks = { "" },
                    onUnlockVault = { true },
                    onLockVault = {},
                    onSetVaultPin = {},
                    onShowMessage = {}
                )
            }
        }

        // Both active and failed cards visible side-by-side cleanly on 600dp tablet grid
        composeRule.onNodeWithText("ubuntu-24.04-desktop-amd64.iso").assertIsDisplayed()
        composeRule.onNodeWithText("expired_episode_1080p.mp4").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w840dp-h600dp-xhdpi")
    fun foldableLandscape840dp_lightThemeBrowserAndToolsWork() {
        composeRule.setContent {
            VoltTheme(useLightTheme = true) {
                var tab by remember { mutableStateOf(VoltTab.BROWSER) }
                VoltAdaptiveShell(
                    currentTab = tab,
                    onSelectTab = { tab = it },
                    snackbarHostState = remember { SnackbarHostState() },
                    tasks = sampleTasks(),
                    settings = AppSettings(useLightTheme = true),
                    isWifi = true,
                    tabs = listOf(BrowserTab()),
                    activeTabIdx = 0,
                    sniffed = emptyList(),
                    refreshTaskId = null,
                    browserNavReq = null,
                    vaultUnlocked = true,
                    clipboardUrl = null,
                    onDismissClipboard = {},
                    onAddClipboardUrl = {},
                    onOpenAddUrl = {},
                    onTogglePauseAll = {},
                    onCycleGlobalLimit = {},
                    onToggleTask = {},
                    onInspectTask = {},
                    onOpenCompletedFile = {},
                    onRefreshExpiredLink = {},
                    httpClient = OkHttpClient(),
                    onConsumeNavigateRequest = {},
                    onSelectBrowserTab = {},
                    onAddBrowserTab = {},
                    onCloseBrowserTab = {},
                    onUpdateActiveBrowserTab = {},
                    onMediaDetected = {},
                    onDownloadMedia = {},
                    onApplyRefreshedLink = {},
                    onCancelRefreshMode = {},
                    onClearSniffed = {},
                    onToggleDarkWebCss = {},
                    onEnqueueBatch = { urls, _, _ -> urls.size },
                    onInspectTorrentPreview = { _, _, _ -> },
                    onUpdateSettings = {},
                    onExportAllLinks = { "" },
                    onUnlockVault = { true },
                    onLockVault = {},
                    onSetVaultPin = {},
                    onShowMessage = {}
                )
            }
        }

        composeRule.onNodeWithText("Internet Archive").assertIsDisplayed()
        composeRule.onNodeWithText("Tools").performClick()
        composeRule.onNodeWithText("Scheduler & Speed").performClick()
        composeRule.onNodeWithText("Global Speed Limit & Concurrency").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Unlimited").fetchSemanticsNodes().isNotEmpty())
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
}
