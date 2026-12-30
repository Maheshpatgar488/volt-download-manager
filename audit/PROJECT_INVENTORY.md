# VoltDM — Phase 0 Project Inventory

**Package:** `dev.voltdm.app`  
**Build Toolchain:** AGP `8.6.1`, Kotlin `2.0.21`, Jetpack Compose BOM `2024.12.01`, Material 3, Java 17, `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`  
**Total Baseline Lines:** ~6,997 lines across Kotlin, XML, Gradle, and Tests.

## 1. Architecture & Source Map

| Layer | File | Purpose & Current State |
|---|---|---|
| Application | `VoltApplication.kt` (15L) | Holds singleton `DownloadController(this)` without heavy DI framework |
| Activity & Nav | `MainActivity.kt` (571L) | Single-activity Compose root (`enableEdgeToEdge()`, `singleInstance`, `taskAffinity=""`, `filterTouchesWhenObscured = true`, `FLAG_SECURE` when Vault unlocked). Adaptive `NavigationBar` (<600dp) / `NavigationRail` (>=600dp) with 4 tabs (`Downloads`, `Browser`, `Tools`, `Vault`) |
| Domain Models | `model/Models.kt` (195L) | `DownloadTask`, `ChunkState`, `DownloadStatus`, `DownloadCategory`, `MediaKind`, `HlsVariant`, `SniffedMedia`, `BrowserTab`, `GrabbedLink`, `TorrentPreview`, `AppSettings` |
| Controller | `engine/DownloadController.kt` (740L) | Queue dispatch (`maxConcurrentDownloads`), 1..32 segment probing, HLS orchestration, Wi-Fi `ConnectivityManager.NetworkCallback`, 15s scheduler loop, Vault PIN lock state, `MediaStore` public export, `FileProvider` share/open |
| Segmented Engine | `engine/SegmentedDownloadEngine.kt` (537L) | OkHttp 128-conn dispatcher, HEAD + `Range: bytes=0-0` probe, lock-free `FileChannel` positional writes (`RandomAccessFile`), trailing chunk work-stealing (`MIN_STEAL_REMAINING = 512KB`), 429/503 `Retry-After` backoff |
| HLS Downloader | `engine/HlsDownloader.kt` (235L) | Master/variant `.m3u8` parser, `#EXT-X-MAP` init segment, `#EXT-X-KEY` `AES-128` decryption, parallel segment semaphore |
| Batch & Grabber | `engine/BatchAndGrabber.kt` (121L) | Wildcard expansion (`[001..024]`, `[a..f]`), text URL extraction, HTML attribute/inline link scraper |
| Torrent Parser | `engine/TorrentParser.kt` (168L) | Pure-Kotlin Bencode decoder + `.torrent` SHA-1 `info_hash` slicer + `magnet:?` parser + BEP-19 WebSeed extractor (no BitTorrent P2P tracker/DHT engine) |
| AdBlock & Sniffer | `engine/AdBlockEngine.kt` (166L) | Host/path tracker blocker, cosmetic JS hiding, dark-web CSS filter, URL/MIME media sniffer |
| Rate Limiter | `engine/SpeedLimiter.kt` (43L) | Shared & per-task thread-safe token bucket throttler |
| Persistence | `engine/TaskStore.kt` (209L) | Atomic JSON (`voltdm_tasks.json`) + `SharedPreferences` (`voltdm_prefs`) with salted SHA-256 Vault PIN (`MessageDigest.isEqual`) & legacy PIN migration |
| Foreground Service | `service/VoltDownloadService.kt` (157L) | `FOREGROUND_SERVICE_DATA_SYNC` active only during active/probing transfers; auto-stops on pause/completion |
| Utilities | `util/Formatters.kt` (39L) | Byte sizing, bps speed, ETA, minute-of-day formatting |

## 2. Existing Screens & Components (Current State vs Target Redesign)

| Current UI File | Current Capabilities | Gaps vs Design Spec & Mobile Craft Rules |
|---|---|---|
| `ui/theme/Theme.kt` (148L) | Custom `VoltPalette` (`DarkVoltPalette`, `LightVoltPalette`) via `CompositionLocal` + thin `MaterialTheme` override | Uses neon `#00B4FF` / `#090B0F` instead of Deep Navy `#0B1020` / `#6EA8FE` (`VoltDM_UI_Design_Package`); lacks full M3 tonal hierarchy (`surfaceContainerLowest..Highest`), centralized `Spacing.kt`, `Shape.kt`, tabular numeral styles (`tnum`), and `Color(0xFF...)` cleanup |
| `MainActivity.kt` (571L) | 4-tab layout (`Downloads`, `Browser`, `Tools`, `Vault`) | Missing 5-tab architecture from design spec (`Dashboard`, `Downloads`, `Browser`, `Vault`, `Settings`) and dedicated full-screen `Download Details` route; double-back toast on root exits cleanly; predictive back works on modal sheets |
| `DownloadsScreen.kt` (400L) | Search, `StatusFilter` (merges Active/Paused/Failed!), `DownloadCategory` chips, Pause All / Speed Cap pill, `+` FAB | Missing Hero Dashboard (moved to dedicated Tab 1), missing standalone `Paused` and `Failed` filters with counts, missing Sort (`Newest/Name/Size/Speed`), missing Multi-select bulk actions, inline card borders everywhere (`1.dp` bordered card slop) |
| `SegmentComponents.kt` (817L) | `SegmentedThreadBar`, `DownloadTaskCard`, `TaskInspectorSheet` (bottom sheet), `NewDownloadSheet` | Uses `rememberInfiniteTransition` pulsing shimmer; `TaskInspectorSheet` is a cramped modal sheet instead of full-screen `Download Details` route with live throughput sparkline + per-thread `Thread #1..N` rows + File Information spec card; lots of inline `.dp` and `1.dp` borders |
| `BrowserScreen.kt` (697L) | Multi-tab row, omnibox, secondary bar, `about:voltdm` Speed Dial, WebView + Sniffer FAB + `ModalBottomSheet` | Top area stacks 3 separate horizontal bars (tabs + omnibox + secondary toolbar) wasting vertical viewport; lacks dedicated Bookmarks & bottom browser toolbar (`Back / Forward / Tabs Badge / Bookmarks / New Tab`); WebView calls `onUpdateTab`/`onMediaDetected` directly from background `shouldInterceptRequest` thread; lacks `allowFileAccess=false`/`allowContentAccess=false` & URL scheme allowlist (`shouldOverrideUrlLoading`); global `CookieManager.setAcceptCookie(false)` affects all tabs when one incognito tab opens |
| `ToolsScreen.kt` (619L) | Batch/Wildcard, Site Grabber, Torrent/Magnet inspector, Scheduler & Speed | Buried under `Tools` tab; Batch/Grabber/Torrent/Scheduler should be cleanly accessible from Dashboard Quick Actions & organized sheets without cluttering primary nav |
| `VaultAndSettingsScreen.kt` (368L) | Combined `Vault` + `Settings` switcher + PIN keypad + Settings sliders/switches | Combines two distinct top-level tabs (`Vault` and `Settings`); **critical security/honesty gap:** stores Vault files unencrypted in `filesDir/vault/.nomedia` despite PIN lock |

## 3. Permissions & Manifest Audit

Declared in `app/src/main/AndroidManifest.xml`:
- `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`
- `POST_NOTIFICATIONS`, `WAKE_LOCK`
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`
- `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion="28"`)

Hardening flags verified present:
- `android:allowBackup="false"`
- `android:usesCleartextTraffic="false"`
- `android:networkSecurityConfig="@xml/network_security_config"` (allows cleartext only for `localhost`, `127.0.0.1`, `10.0.2.2`)
- `android:enableOnBackInvokedCallback="true"`
- `MainActivity`: `launchMode="singleInstance"`, `taskAffinity=""`, `exported="true"` (Intent filters: `MAIN`, `VIEW magnet:`, `VIEW https/*.torrent`, `SEND text/plain`, `SEND_MULTIPLE text/plain`)
- `VoltDownloadService`: `exported="false"`, `foregroundServiceType="dataSync"`
- `FileProvider`: `exported="false"`, `grantUriPermissions="true"`

## 4. Test Coverage Summary (Baseline)

- Unit/Engine tests: 5 tests in `VoltEngineTest.kt` (segmented HTTP, HLS, Batch/Grabber, Torrent/Magnet, SpeedLimiter)
- Robolectric UI tests: 6 tests in `VoltMultiDeviceUiTest.kt` (width breakpoints 320/411/840, Light/Dark, fontScale 1.5, PIN security, NewDownloadSheet/InspectorSheet basic checks)
- Missing tests at baseline: fontScale `2.0`, Vault AES-GCM file encryption/decryption, per-task Cancel/Retry transitions, Dashboard sparkline & `StatFs` storage readout, Downloads Paused/Failed/Sort/Multi-select, WebView scheme validation.
