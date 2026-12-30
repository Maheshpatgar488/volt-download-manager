# Recon map: 1DM+ (Android) -> VoltDM

Scope: High-speed multi-connection download manager (up to 32 segments), integrated ad-block privacy browser with live media sniffer (MP4/M3U8/MPD/audio/docs), batch/website link grabber, torrent/magnet parser, scheduler/queue/speed limiter, and hidden PIN-locked vault.
For: Android power users wanting 1DM+ speed and media capture without 2017 UI, ad spam, crash loops, or sticky idle notifications.
Date: 2026-12-30

## Sources

| # | source | URL | notes |
| --- | --- | --- | --- |
| 1 | Play Store 1DM+ | https://play.google.com/store/apps/details?id=idm.internet.download.manager.plus | Up to 32 multi-part segments ("500% faster"), zero idle background service, ad-free, torrent + browser |
| 2 | Play Store 1DM | https://play.google.com/store/apps/details?id=idm.internet.download.manager&hl=en_IN | Refresh expired links via browser, website grabber, pause/resume error handler, incognito + popup blocker |
| 3 | SourceForge overview | https://sourceforge.net/app/1dm/android/ | HLS (.m3u8) & DASH capture, scheduler, speed presets, SD/custom folder, auth credentials |
| 4 | Reddit r/1DM UI complaints | https://www.reddit.com/r/1DM/comments/1xocvxm/1dms_ui_is_outdated_it_really_needs_a_modern/ | "UI feels stuck in 2017", requests Material Design 3 overhaul, smooth transitions |
| 5 | Reddit r/androidapps notifications | https://www.reddit.com/r/androidapps/comments/1nan221/how_to_get_rid_of_idle_notification_when_using_1dm/ | Persistent idle notification annoyance on launch |
| 6 | Reddit r/androidapps ads & stability | https://www.reddit.com/r/androidapps/comments/1ubb7v3/is_1dm_abandoned_if_so_then_are_there_any/ | Browser crashes on heavy sites; free-tier intrusive overlay ads |

## Core loop

Capture or sniff a file/video/torrent URL -> inspect size, filename, headers & multi-connection capability -> split into up to 32 parallel HTTP range segments with dynamic work-stealing -> monitor live per-thread velocity & resume reliably across network drops -> access cleanly in category folders or PIN-locked Vault.

## Screens

| ID | screen | route / how to reach | purpose | key components | states seen |
| --- | --- | --- | --- | --- | --- |
| S01 | Downloads Hub | Bottom tab `Downloads` | Primary transfer queue & active multi-thread monitor | Top telemetry bar (total speed + turbo status), category filter chips (`All`, `Active`, `Done`, `Video`, `Music`, `Docs`, `APK/Zip`, `Torrent`), Expandable download cards w/ segmented chunk bar, FAB/Quick Add | empty, downloading (animated multi-segment lane bar), paused, error w/ refresh button, completed, searching |
| S02 | New Download Sheet | FAB `+` or Intent / Sniffer tap | Inspect headers, filename, size, category, threads (1-32), speed profile, vault toggle, auth headers | URL + Cookie/Referer collapsible, Thread slider (1/4/8/16/24/32 + Turbo preset), Save destination/category chip, Queue/Start Now CTA | probing, ready, auth-required, invalid URL |
| S03 | Privacy Adblock Browser | Bottom tab `Browser` | Full ad/tracker/popup-blocking mobile browser with live media sniffer | Omnibox + HTTPS badge + Adblock shield counter pill, Multi-tab switcher, Desktop UA / Incognito / Dark-web toggles, Floating Media Sniffer badge ("N streams") -> Bottom sheet picker | home/speed-dial, loading progress, incognito, media-detected sheet |
| S04 | Transfer Inspector & Chunk Telemetry | Tap any download card | Real-time visualization of all 1..32 worker segments, speed sparkline, headers, "Refresh Expired Link" button | 32-cell chunk map, worker table (bytes/speed/status), Refresh Link in Browser CTA, Retry / Copy URL / Share / Open file | active, paused, failed-expired (403/410), completed |
| S05 | Tools & Power Grabber | Bottom tab `Tools` | Batch Pattern `[001..050]`, Website Link Grabber (extract all media/links from any URL), Scheduler & Speed Limiter, Import `.txt` | Mode selector, Pattern preview count, Link table w/ type filter & Select All, Time-window scheduler + Wi-Fi only + Global Kbps cap | idle, grabbing links, batch preview, active schedule |
| S06 | Vault & Settings | Bottom tab `More` (or Vault + Settings) | Hidden `.nomedia` Vault w/ PIN lock + Engine tuning (Max threads 32, User-Agent, Auto-retry, Blocklist rules, Theme) | 4-digit PIN gate, Private file list, Clean grouped settings switches & sliders (48dp touch targets) | locked, unlocked-empty, unlocked-files, settings |

## Flows

```
F01 Turbo Multi-Connection Download
    S01 (Tap +) -> S02 (Paste URL, pick 32 threads, tap Download) -> S01 (Live progress + chunk telemetry) -> S04 (Inspect 32 active sockets)
    happy path clicks: 3
    edge: server rejects Range (falls back cleanly to 1 stream), HTTP 403/410 expired -> Refresh Link launches S03 at referer page

F02 Adblock Browser -> Sniff & Download Video/Stream
    S03 (Browse site w/ ads/popups blocked) -> Sniffer pill pulses -> Tap pill -> Pick MP4 or HLS .m3u8 -> S02 (Pre-filled w/ cookies+UA+Referer) -> S01
    happy path clicks: 3
    edge: multi-bitrate HLS master playlist lets user pick 1080p/720p/audio variant

F03 Batch Pattern & Website Grabber
    S05 -> Enter URL with [1..20] or Webpage URL -> Preview matched items -> Enqueue Selected -> S01
    happy path clicks: 3
    edge: zero matches, duplicate filename auto-renaming

F04 Hidden Vault Privacy
    S06 -> Set/Enter 4-digit PIN -> Move or Download directly to Vault (.nomedia excluded from Gallery)
    happy path clicks: 2
```

## Components

| component | variants | states | used on |
| --- | --- | --- | --- |
| PrimaryButton / ActionPill | filled, tonal, danger, ghost | default, pressed, disabled, loading | S01-S06 |
| DownloadCard | active, paused, completed, error | collapsed, expanded-telemetry | S01 |
| SegmentBar | 1..32 segments | active (pulsing leading edges), idle, stalled | S01, S04 |
| FilterChipRow | horizontal scrollable | selected, unselected | S01, S05 |
| SnifferFloatingPill | compact count badge | hidden, subtle, highlighted | S03 |
| ModalBottomSheet | drag-handle, safe-area | open, dismissing | S02, S03, S05 |

## Feature matrix

See `features.csv`.
