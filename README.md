# VoltDM — Fast Multi-Connection Download Manager & Ad-Blocking Browser

VoltDM is a clean-room, lightweight native Android application built with Kotlin and Jetpack Compose Material 3. Designed from first principles (`replica-recon` + `replica-design` + Carbon Obsidian telemetry UI), it eliminates legacy 2017 UI clutter, ad overlays, crash loops, and sticky idle notifications while delivering full 32-connection acceleration.

## Core Capabilities

- **Up to 32-Connection Turbo Engine**: Range probing, lock-free `FileChannel` positional writes (`pwrite`), dynamic trailing chunk work-stealing, per-task & global token-bucket speed limiting, and automatic HTTP 429/503 `Retry-After` backoff.
- **Ad-Blocking Privacy Browser & Media Sniffer**: Multi-tab native WebView with Incognito mode, Desktop/Mobile UA toggle, forced dark-web CSS filter, popup blocker, ad/tracker domain interception, and live capture of `.mp4`, `.m3u8` (HLS), `.mp3`, `.zip`, `.apk`, `.pdf` streams with full `Cookie` / `Referer` forwarding.
- **HLS (`.m3u8`) Concurrent Muxer**: Resolves master playlists (1080p/720p/etc.), handles AES-128 encrypted TS segments, and downloads across up to 32 parallel sockets.
- **Expired Link Refresh**: Re-opens the origin page in the built-in browser and swaps fresh CDN tokens/headers in-place without losing already downloaded byte chunks.
- **Power Tools**: Wildcard batch URL expansion (`[001..050]`, `[a..f]`), `.txt` link import/export, webpage link/media grabber, pure-Kotlin `.torrent` & `magnet:` inspector with BEP-19 WebSeed acceleration, overnight scheduler, and Wi-Fi-only guard.
- **Private PIN Vault (`.nomedia`)**: Keeps sensitive downloads hidden from Android gallery apps behind an optional PIN keypad.
- **Battery-Friendly Architecture**: Foreground download service runs strictly while transfers are active and automatically terminates on idle or completion.
