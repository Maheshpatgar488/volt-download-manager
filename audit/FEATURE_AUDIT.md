# VoltDM — Phase 1 Complete Feature Audit

Every capability below was verified directly against Kotlin source files in `app/src/main/java/dev/voltdm/app/`.

## 1. Multi-Connection Download Engine
- **Files:** `SegmentedDownloadEngine.kt`, `DownloadController.kt`, `SpeedLimiter.kt`, `VoltDownloadService.kt`
- **Current Behavior:** Probes via `HEAD` + fallback `Range: bytes=0-0`. Splits ranges above `MIN_SPLIT_BYTES` (`256 KB`) across `1..32` workers, writes via `RandomAccessFile.channel.write(bb, pos)`, steals trailing half of active chunk (`>= 512 KB`), respects token-bucket `SpeedLimiter` + `429`/`503` backoff, persists state to `voltdm_tasks.json` every `1.5s`.
- **Bugs / Gaps Found:**
  1. **No speed history buffer:** `DownloadTask` stores only instantaneous `speedBps`, preventing genuine historical speed graphs on Dashboard or Download Details (`VoltDM_UI_Design_Package` Pages 2 & 4).
  2. **No individual Cancel / Retry buttons on task row:** `DownloadsScreen` cards only expose toggle Pause/Resume or Open; canceling requires opening Inspector modal.
  3. **Collapsed filter states:** `StatusFilter.ACTIVE` mixes `ACTIVE`, `PROBING`, `PAUSED`, and `FAILED` tasks together, so users cannot filter Paused or Failed transfers separately.
  4. **No Sort or Multi-Select:** List is locked to insertion order (`Newest` effectively) with single-item control only.
- **Expected & Required Fix:** Add real `speedHistory: List<Int>` (KB/s ring buffer in `DownloadController` + aggregate dashboard throughput history), add dedicated `All / Active / Paused / Completed / Failed` filter chips with live counts, Sort (`Newest / Name / Size / Speed`), Multi-Select bulk pause/resume/cancel, and direct card Retry/Cancel/Resume actions.

## 2. Built-in Privacy Browser
- **Files:** `ui/screens/BrowserScreen.kt`, `engine/DownloadController.kt`
- **Current Behavior:** Multi-tab Compose + `AndroidView(WebView)` container supporting incognito toggle, Desktop/Mobile UA toggle, ad/tracker counting, dark-web CSS injection, `about:voltdm` Speed Dial shortcuts, and direct download handoff (`setDownloadListener`).
- **Bugs / Gaps Found:**
  1. **Background thread state mutation:** `WebViewClient.shouldInterceptRequest` invokes `onUpdateTab` and `onMediaDetected` from Chromium's IO thread while reading `tab.url`/`tab.title` captured during composition. Should read atomic tab snapshot / dispatch safely.
  2. **Missing `allowFileAccess = false` & `allowContentAccess = false`:** `WebSettings` should explicitly lock file/content URL access off (`setAllowFileAccess(false)`, `setAllowContentAccess(false)`).
  3. **Missing `shouldOverrideUrlLoading` validation:** Does not explicitly restrict WebView navigation to `http://` and `https://` or safely hand off `magnet:` URIs without letting WebView crash or open arbitrary `file://`/`content://`/`intent://` targets.
  4. **Global CookieManager conflict:** `if (tab.isIncognito) CookieManager.getInstance().setAcceptCookie(false)` mutates process-wide `CookieManager` singleton, breaking logins in concurrent normal tabs. Fix by gating per-tab third-party cookies / `domStorageEnabled` and avoiding disabling cookies globally across normal tabs, OR tracking incognito isolation honestly.
  5. **Stacked 3-tier top chrome & missing Bookmarks:** Takes ~160dp height before showing web content; lacks bottom browser bar (`Back / Forward / Tabs Badge / Bookmarks / New Tab`) per Design PDF Page 5.
- **Required Fix:** Explicitly harden `WebSettings`, add `shouldOverrideUrlLoading` scheme guard, add `AtomicReference` / main-thread safe updates from `shouldInterceptRequest`, add persistent Bookmarks in `TaskStore`, and redesign to clean Omnibox + thin progress + bottom browser bar + anchored Media Sniffer bar/sheet.

## 3. Media Sniffer
- **Files:** `engine/AdBlockEngine.kt`, `ui/screens/BrowserScreen.kt`
- **Current Behavior:** Intercepts WebView resource requests and filters out ad hosts before matching `.mp4`, `.m3u8`, `.mp3`, `.zip`, `.apk`, `.pdf`, MIME types, populating `DownloadController.sniffedMedia` (capped at 40 entries).
- **Bugs / Gaps Found:**
  1. Only surfaces as a floating dark/accent pill in bottom-end that opens `ModalBottomSheet`; `contentLength` from `shouldInterceptRequest` is `-1L` (since request headers don't know server Content-Length yet). UI must NOT fabricate file sizes/bitrates/resolutions when `-1L` — display actual MIME/host/extension badge honestly, and optionally probe on tap or render known metadata cleanly.
- **Required Fix:** Keep honest metadata display (only format/MIME/host/size when actually known), integrate bottom sniffer sheet cleanly with format filter pills (`All / Video / HLS / Audio / Files`) and primary download action.

## 4. HLS (`.m3u8`) Downloader
- **Files:** `engine/HlsDownloader.kt`, `ui/components/SegmentComponents.kt` (`NewDownloadSheet`)
- **Current Behavior:** Parses master playlists into `HlsVariant` list sorted by bandwidth, decrypts `AES-128` `#EXT-X-KEY` segments (`Cipher.getInstance("AES/CBC/PKCS5Padding")`), downloads `#EXT-X-MAP` init segment, and runs concurrent segments up to `threads` via `Semaphore`.
- **Bugs / Gaps Found:**
  1. HLS tasks have `supportsRange = false` and no byte `chunks`, showing only `hlsDoneSegments / hlsTotalSegments` (good, real data!). If an encrypted stream uses unsupported `SAMPLE-AES` DRM (Widevine/FairPlay) instead of `AES-128` or `NONE`, `parseM3u8` silently ignores `#EXT-X-KEY` and downloads unreadable ciphertext! Must detect `SAMPLE-AES` / `KEYFORMAT` DRM and fail with a clear unsupported-DRM message!
  2. Segment download retries inside `HlsDownloader` are per-attempt without pause resume persistence of partial segment index (re-downloads playlist segments from 0 on resume — document accurately and improve or show clear warning).
- **Required Fix:** Fail fast with descriptive error on unsupported `SAMPLE-AES` / DRM-protected playlists; keep variant selection integrated cleanly inside Add Download / Sniffer flow.

## 5. Expired Link Refresh
- **Files:** `DownloadController.kt` (`startRefreshExpiredLink`, `completeRefreshExpiredLink`), `BrowserScreen.kt`, `Models.kt` (`isExpiredAuthError`)
- **Current Behavior:** Tasks failing with HTTP `401`, `403`, or `410` show a `Refresh Link` button that sets `_refreshTaskId`, opens the stored `pageUrl`/`refererUrl` in Browser tab, captures fresh cookies/headers/URL via Sniffer, and updates the existing `DownloadTask` URL + headers in-place while preserving `downloadedBytes` & `chunks` progress for `.vpart` resume.
- **Status:** Works logically; ensure it remains 1-tap accessible on Failed/Expired download cards and Details screen.

## 6. Batch URL Downloader & Site Grabber
- **Files:** `engine/BatchAndGrabber.kt`, `ui/screens/ToolsScreen.kt`, `DownloadController.kt`
- **Current Behavior:** Expands `[001..024]` numeric (with step & zero-padding) and `[a..z]` alpha ranges, extracts HTTP/HTTPS/magnet links from raw text or `.txt` files via SAF picker, scrapes links/media from webpage HTML.
- **Bugs / Gaps Found:**
  1. `addBatchDownloads` currently loops and adds duplicate URLs even if the exact URL is already active/queued in `_tasks` (no duplicate check!).
  2. Does not return count of skipped duplicates/invalid URLs to UI feedback.
- **Required Fix:** Deduplicate against existing active/queued tasks & within batch, validate URL schemes (`http`/`https`), and surface batch summary (`Added X, skipped Y duplicates/invalid`) cleanly. Also promote Batch & Grabber directly via Dashboard Quick Actions / Add URL tabs.

## 7. Torrent / Magnet Inspector
- **Files:** `engine/TorrentParser.kt`, `DownloadController.kt`, `ui/screens/ToolsScreen.kt`
- **Current Behavior:** Decodes `.torrent` Bencode metadata cleanly in pure Kotlin (`info` dict SHA-1 hash, multi-file tree, trackers, BEP-19 `url-list` HTTP WebSeeds) and parses `magnet:?` URIs.
  - **Honest Engine Boundary:** If the torrent/magnet has an HTTP WebSeed (`ws=` / `as=` / `url-list`), VoltDM accelerates it over HTTP via `SegmentedDownloadEngine`. If there is NO HTTP WebSeed, VoltDM does **not** run a libtorrent DHT/uTP BitTorrent peer swarm; instead it saves the parsed `.magnet` + metadata summary file cleanly and allows exporting/copying the magnet URI.
- **Required Fix:** Keep this exact honest scope cleanly labeled in the redesigned Torrent Inspector (`WebSeed HTTP Accelerated` vs `Metadata + Magnet Saved (No P2P Swarm)` — zero fake peer counts!).

## 8. Private Vault
- **Files:** `DownloadController.kt`, `TaskStore.kt`, `ui/screens/VaultAndSettingsScreen.kt`, `MainActivity.kt`
- **Current Behavior:** Sets `FLAG_SECURE` when unlocked Vault UI is visible, protects unlock with salted SHA-256 PIN (`SecureRandom` 16B salt + `MessageDigest.isEqual`), isolates vault files into `filesDir/vault/.nomedia`.
- **Critical Gap Found:** Files saved to Vault are stored in **plaintext** inside `filesDir/vault/`! If UI copy/banners say "Encrypted Storage" (`VoltDM_UI_Design_Package` Page 6), plaintext `.nomedia` storage would misrepresent security! Furthermore, `openCompletedFile` / `shareCompletedFile` should never silently expose plaintext vault files outside without explicit user action, and Vault should auto-lock when PIN is configured and backgrounded.
- **Required Fix (Phase 10–11):** Implement real **`VaultCrypto.kt`** using Android Keystore (`KeyGenParameterSpec` + `AES/GCM/NoPadding`, 256-bit key, random 12-byte IV prepended to `.vlt` encrypted file at rest, wiping plaintext `.vpart`/source after sealing!), decrypting cleanly on-demand to ephemeral `cacheDir` (excluded from backups, wiped on lock/background/destroy) when user taps Open/Share! Move `VaultScreen` into its own dedicated bottom tab (Tab 4).

## 9. Download Scheduler
- **Files:** `DownloadController.kt` (`startSchedulerLoop`, `isWithinScheduleWindow`), `ToolsScreen.kt`
- **Current Behavior:** Background loop runs every 15s checking `AppSettings.scheduleEnabled` + `scheduleStartMinute..scheduleEndMinute`. When inside window, converts `DownloadStatus.SCHEDULED` tasks into `QUEUED`.
- **Bugs / Gaps Found:**
  1. Empty `else` branch at `DownloadController.kt:155-157`! When outside the schedule window, tasks that started from schedule are NOT auto-paused if user wanted strict off-peak windowing, AND users cannot schedule an individual task directly from UI dialogs without flipping the global switch cleanly.
  2. When scheduling a task (`Add Download -> Schedule`), there is no per-task "Run at Window" toggle clearly labeled alongside current window time.
- **Required Fix:** Support optional per-task scheduled timestamp (`scheduledAtMillis: Long?`) in addition to the overnight window, clean toggle to schedule any queued download, and optional pause-outside-window option cleanly surfaced in Scheduler sheet.

## 10. Wi-Fi-Only Guard
- **Files:** `DownloadController.kt` (`checkWifiConnected`, `registerNetworkMonitor`)
- **Current Behavior:** Uses `ConnectivityManager.registerDefaultNetworkCallback` checking `TRANSPORT_WIFI` or `TRANSPORT_ETHERNET`. Auto-pauses active `wifiOnly` tasks when Wi-Fi drops and re-dispatches `QUEUED` `wifiOnly` tasks when Wi-Fi returns.
- **Bugs / Gaps Found:** Works well overall, but lacks an explicit `lostNetwork` override in `NetworkCallback` (`onLost` doesn't update `_isWifiConnected` / pause `wifiOnly` tasks immediately when Wi-Fi disconnects completely without switching to cellular!).
- **Required Fix:** Add `override fun onLost(network: Network)` updating `_isWifiConnected.value = checkWifiConnected()` and pausing active `wifiOnly` tasks when `!_isWifiConnected.value`.

## 11. Honest Device Storage & Settings Separation
- **Gaps Found:**
  - App has no `StatFs` storage query (`availableBytes` / `totalBytes` on `context.filesDir`) for Dashboard storage indicator (`VoltDM_UI_Design_Package` Page 2).
  - Settings currently live in a toggle pane inside `VaultAndSettingsScreen.kt` instead of Tab 5 (`Settings`).
- **Required Fix:** Add `StorageStats` (`freeBytes`, `totalBytes`, `voltUsedBytes`) in `DownloadController` using `android.os.StatFs`, and separate `VaultScreen` (Tab 4) and `SettingsScreen` (Tab 5).
