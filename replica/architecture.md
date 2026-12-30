# Architecture: VoltDM (Clean-Room Native Android 1DM+ Rebuild)

## Stack

| layer | choice | why |
| --- | --- | --- |
| platform | Native Android (Kotlin 2.0 + Jetpack Compose + Material 3) | Tiny APK (~8-14 MB vs 152 MB WebView/Rust bloat), 60/120fps native scrolling, zero gesture/back bugs |
| async & engine | Kotlin Coroutines + OkHttp 4.12 + RandomAccessFile / FileChannel | True 32-connection range splitting, dynamic chunk work-stealing, connection pooling, HTTP/2 & HTTP/1.1 |
| persistence | SQLite (SQLiteOpenHelper / JSON state atomic snapshots) | Zero-bloat, fast ACID queue/segment checkpointing so pause/resume survives force-stop |
| browser | Native Android WebView + custom AdBlock/Tracker Filter + MediaSniffer | Intercepts XHR/media requests (`shouldInterceptRequest`), popup block, Incognito, Desktop UA, Cookie/Referer capture |
| background | ForegroundService (`dataSync`) strictly scoped to active downloads | Runs ONLY when transfers are active (zero sticky idle notification when idle) |
| navigation | Jetpack Compose Navigation + `BackHandler` | True Android predictive back & tab stack preservation |

## Data Model

1. `DownloadTask`: `id`, `url`, `refererUrl`, `fileName`, `saveDir`, `totalBytes`, `downloadedBytes`, `speedBps`, `status` (`QUEUED`, `PROBING`, `ACTIVE`, `PAUSED`, `SCHEDULED`, `COMPLETED`, `FAILED`), `threads` (`1..32`), `speedLimitKbps`, `category`, `isHls`, `isVault`, `headersJson` (`Cookie`, `User-Agent`, `Authorization`), `chunks: List<ChunkState>`, `errorMessage`, `supportsRange`, `eTag`.
2. `ChunkState`: `index`, `startByte`, `endByte`, `downloadedByte`, `status` (`IDLE`, `ACTIVE`, `DONE`, `ERROR`), `speedBps`.
3. `SniffedMedia`: `id`, `url`, `fileName`, `mimeType`, `sizeBytes`, `pageTitle`, `pageUrl`, `headers`, `kind` (`VIDEO`, `HLS`, `DASH`, `AUDIO`, `IMAGE`, `ARCHIVE`, `DOCUMENT`, `APK`).
4. `ScheduleConfig`: `enabled`, `startHour`, `startMinute`, `endHour`, `endMinute`, `wifiOnly`, `maxConcurrent`, `globalSpeedLimitKbps`.

## Key Hard Engineering Parts

- **Adaptive 32-Connection Segmented Engine + Dynamic Work Stealing**:
  - Phase 1: HEAD/Range `bytes=0-0` probe to detect `Accept-Ranges: bytes`, `Content-Length`, `ETag`, `Content-Disposition` filename.
  - Phase 2: Pre-allocate target file (or temp `.vpart` in Vault/Downloads) and split byte range into initial `N` chunks (`N` up to 32, min chunk 256 KB so tiny files don't waste sockets).
  - Phase 3: Work-stealing scheduler — when a worker finishes early while another trailing worker still has > 512 KB left, split the trailing worker's remaining un-downloaded range in half cleanly using atomic `AtomicLong` end-bounds so all 32 sockets stay saturated to 100%!
  - Phase 4: Adaptive host throttle guard — if a CDN returns HTTP `429` or `503` on burst connections, automatically back off worker concurrency (`32 -> 16 -> 8 -> 4`) with `Retry-After` sleep instead of crashing the whole download!
- **HLS (`.m3u8`) Multi-Thread Downloader**:
  - Parses Master Playlists (picks highest bandwidth or user-selected resolution) & Media Playlists (even AES-128 key URI/IV notice & relative segment URLs), downloads `.ts`/`.m4s` segments concurrently across worker pool (`maxThreads` connections!), and concatenates cleanly into a playable `.ts` / `.mp4`!
- **Expired Link Recovery**:
  - Stores `pageUrl` + `referer` alongside each download. When a CDN token expires (HTTP 401/403/410), user taps **Refresh Link** -> Browser opens the source page -> Sniffer captures the fresh signed URL -> Engine swaps the task's URL & headers and **resumes from exact saved `downloadedBytes`** without re-downloading completed chunks!

## Build order

1. Contrast verification (`contrast.py` on `tokens.json`)
2. Gradle wrapper & Android Compose project scaffold (`dev.voltdm.app`, minSdk 26, targetSdk 35)
3. 32-Connection Segmented + Work-Stealing + HLS Engine + Foreground Service + Unit Tests
4. Ad-Blocking Privacy Browser + Media Sniffer + Torrent/Magnet Metadata Parser
5. Batch / Website Grabber / Scheduler / Speed Limiter / Private `.nomedia` PIN Vault
6. Polish Carbon Obsidian + Volt Cyan UI + Build APK + Run Verification Tests
