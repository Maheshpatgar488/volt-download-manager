# VoltDM — Phase 3 Real UI Reference Board

> **Integrity Rule:** Every source URL below was directly retrieved via web search / browse tools during this audit. No AI-generated mockup images or unverified screenshot URLs are fabricated. Where an upstream site (`f-droid.org`, `apps2sd.info`) blocked automated browsing in this environment, that limitation is noted explicitly alongside the user-supplied `VoltDM_UI_Design_Package-g1222y.pdf` visual specification.

## 1. Navigation & Adaptive Shell (Bottom Bar / Navigation Rail / Canonical Layouts)

- **Source Application / System:** Material Design 3 & Android Adaptive Apps
- **Verified URLs:**
  - [Navigation bar – Material Design 3](https://m3.material.io/components/navigation-bar/guidelines)
  - [Navigation rail – Material Design 3](https://m3.material.io/components/navigation-rail/guidelines)
  - [Canonical layouts – Android Developers](https://developer.android.com/develop/adaptive-apps/guides/canonical-layouts)
  - [Support different display sizes – Android Developers](https://developer.android.com/develop/adaptive-apps/guides/support-different-display-sizes)
- **What to Learn:**
  - Use a bottom `NavigationBar` for `3–5` top-level destinations on Compact widths (`< 600dp`), switching to a `NavigationRail` on Medium/Expanded tablets and foldables (`>= 600dp`).
  - Selected destinations use a Filled icon inside an active indicator pill; unselected destinations use Outlined icons with 1-word clear labels (`Dashboard`, `Downloads`, `Browser`, `Vault`, `Settings`).
  - Never allow horizontal swipe across root tabs when nested web/scroll views live inside; use tap selection + Predictive Back for pushed details screens (`List-detail` / `BackHandler`).
- **What VoltDM Implements Differently:**
  - Combines adaptive `NavigationBar`/`NavigationRail` shell with an expandable list-detail layout pattern on `>= 840dp` and a pushed full-screen `Download Details` route on phones (`< 840dp`).

## 2. Bottom Sheets & Modals (Add URL, Media Sniffer, Batch, Inspector)

- **Source Application / System:** Material Design 3 Bottom Sheets
- **Verified URLs:**
  - [Bottom sheets – Material Design 3 Guidelines](https://m3.material.io/components/bottom-sheets/guidelines)
  - [Bottom sheets – Material Design 3 Specs](https://m3.material.io/components/bottom-sheets/specs)
- **What to Learn:**
  - Modal bottom sheets span full width up to `640dp`, include a clear header + dismiss action, and stay capped cleanly with scrollable body content on tall payloads.
- **What VoltDM Implements Differently:**
  - Moves heavy live telemetry (`Transfer Speed` chart + `1..32` `Thread #1..N` segment breakdown + `File Information`) OUT of a cramped modal sheet into a full-screen `Download Details` route (per `VoltDM_UI_Design_Package` Page 4), keeping Bottom Sheets focused strictly on quick Add URL, Browser Sniffer capture list, and quick tool sheets.

## 3. Built-in Privacy Browser & Media Controls

- **Source Application:** Firefox Fast & Private Browser for Android
- **Verified URLs:**
  - [Firefox for Android – Google Play Listing](https://play.google.com/store/apps/details?id=org.mozilla.firefox&hl=en)
  - Verified listing screenshot assets:
    - `https://play-lh.googleusercontent.com/oZY3Zz09xQk8o67GJHVBWtACaYtZ3Zq9-9-dYwCZMuaaKWn1NKOlx_2y9qU0V1WWxVLuZZ9WAUaE-UdECStFcT4=w526-h296-rw`
    - `https://play-lh.googleusercontent.com/yBzV5_Aqinc-dZQ8Hgw7-WhiAi8EE17ZHFKPhUlq5JpPFgtcnUFs8MkXxl4M1H0T9sNTE6dtQZmkivatGE6YWMQ=w526-h296-rw`
- **What to Learn:**
  - Keep a single streamlined omnibox with clear HTTPS lock/incognito indicator + inline refresh/go action, thin progress indicator right below the bar, and thumb-reachable bottom toolbar navigation (`Back`, `Forward`, `Tabs Count Badge`, `Bookmarks`, `New/Switch Tab`) instead of stacking 3 top bars above web content.
- **What VoltDM Implements Differently:**
  - Adds live Tracker Blocker badge + anchored Media Sniffer capture sheet with format filter pills (`MP4 / HLS / AAC`) tailored specifically for download capture & expired-link refresh.

## 4. Power Download & Torrent / Magnet Metadata Inspection

- **Source Application:** LibreTorrent (`org.proninyaroslav.libretorrent`) & 1DM (`apps2sd.info/1dm`)
- **Verified URLs & Status:**
  - [LibreTorrent Source – GitHub](https://github.com/Katya-Incorporated/LibreTorrent)
  - [LibreTorrent Metadata Summary – 4APK](https://4apk.app/app/libretorrent)
  - Note: `https://f-droid.org/en/packages/org.proninyaroslav.libretorrent/` and `https://www.apps2sd.info/1dm/` were network-blocked (`browse` returned unavailable) in this remote sandbox, so live web screenshots from those two hosts could not be opened directly; VoltDM's target layouts follow the verified user-provided `VoltDM_UI_Design_Package-g1222y.pdf` specification instead of unverified external screenshots.
- **What to Learn:**
  - High-density technical utility lists present filename, status, size progress, speed, ETA, and primary action in a single glanceable card using aligned tabular numerals (`tnum`), never vague decorative filler.
  - Wi-Fi-only unmetered toggles and scheduled download windows stay plain, explicit, and scannable.
- **What VoltDM Implements Differently:**
  - Eliminates noisy `1dp` outline borders on every nested card by using Material 3 tonal surface steps (`surfaceContainerLowest` -> `surfaceContainerHigh`), strict 1-accent focus (`#6EA8FE` dark / `#245FC7` light), and honest scope labeling on Torrent WebSeed vs `.magnet` metadata saves.

## 5. User-Supplied Screen Blueprint (`VoltDM_UI_Design_Package-g1222y.pdf`)

Directly inspected all 7 pages on disk:
1. **Page 1:** Color palette (`#0B1020` / `#121A2B` / `#1A2538` / `#6EA8FE` / `#42D6C5` Dark; `#F5F7FB` / `#FFFFFF` / `#245FC7` / `#087F78` Light) & `4..48dp` spacing scale.
2. **Pages 2 & 7 (`01 Main Dashboard` Dark & Light):** 5-tab bar, Hero Transfer Overview (real speed + real throughput sparkline + Active/Queued/Done + real `StatFs` storage bar), `4x2` Quick Actions grid, Active & Recent Downloads.
3. **Page 3 (`02 All Downloads`):** Sort + Multi-Select + Search + counted Filter Pills (`All`, `Active`, `Paused`, `Completed`, `Failed`) + state-distinct download cards + `+` FAB.
4. **Page 4 (`03 Download Details`):** Full-screen details view with 3-col metrics (`Downloaded / Remaining / ETA`), `Transfer Speed` sparkline, `Multi-Connection Segments` + per-thread `Thread #1..N` list, `File Information` table, bottom action bar (`Cancel`, `Pause/Resume`, `Speed Limit`).
5. **Page 5 (`04 Browser & Media Detection`):** Clean top omnibox, thin progress indicator, bottom browser bar, anchored Media Sniffer sheet.
6. **Page 6 (`05 Private Vault`):** Dedicated Vault tab, `AES-256-GCM Encrypted Storage` banner (backed by real `VaultCrypto` Keystore encryption!), category filters, protected file cards, Lock Now control, `+` FAB.
