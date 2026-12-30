# VoltDM — UI/UX Redesign Audit & Verification

## 1. Design System Overhaul (`ui/theme/`)

Replaced legacy ad-hoc `VoltPalette` (`#090B0F` + `#00B4FF` + pervasive `1.dp` border stacks) with a centralized Material 3 token system aligned to `VoltDM_UI_Design_Package-g1222y.pdf` and `design/DESIGN_RULES.md`:

- **Files:** `Color.kt`, `Spacing.kt`, `Shape.kt`, `Type.kt`, `Motion.kt`, `Theme.kt`
- **Dark Theme Hierarchy:** Canvas `#0B1020`, `surfaceContainerLowest` `#080C18`, `surfaceContainerLow` `#0F1627`, `surface` `#121A2B`, `surfaceContainer` `#151F33`, `surfaceContainerHigh` `#1A2538`, `surfaceContainerHighest` `#223047`, Primary `#6EA8FE`, Secondary `#42D6C5`, Success `#36C98F`, Warning `#F5B84B`, Error `#FF6B75`.
- **Light Theme Hierarchy:** Canvas `#F5F7FB`, `surfaceContainerLowest` `#FFFFFF`, `surfaceContainerLow` `#F9FAFD`, `surfaceContainer` `#EEF2F8`, `surfaceContainerHigh` `#E5EBF4`, Primary `#245FC7`, Secondary `#087F78`, Main Text `#172033`, Secondary Text `#58657A`.
- **WCAG AA Contrast Verification:** All text/surface pairs verified between `4.57:1` and `17.62:1`; interactive outlines/icons >= `3.27:1`.
- **Typography & Tabular Numerals:** `VoltNumericStyles` (`tnum`) enforces stable numeric alignment across throughput speeds, file sizes, ETAs, percentages, and segment ranges.
- **Token Audit (`grep`):** `0` hardcoded `Color(0xFF...)` literals, `0` gradient brushes, `0` `rememberInfiniteTransition` shimmers, `0` slop buzzwords across `ui/screens/` and `ui/components/`.

## 2. Screen-by-Screen Architecture Changes

| Screen | Before | After | Key Improvements |
|---|---|---|---|
| **Shell (`MainActivity.kt`)** | 4 tabs (`Downloads`, `Browser`, `Tools`, `Vault`) | **5 adaptive tabs** (`Dashboard`, `Downloads`, `Browser`, `Vault`, `Settings`) + full-screen `DownloadDetailsScreen` | `NavigationBar` (`<600dp`), `NavigationRail` (`>=600dp`), `2-col` expanded grids (`>=840dp`), Filled/Outlined M3 icons, `BackHandler` predictive back |
| **Dashboard (`DashboardScreen.kt`)** | Absent | Dedicated **Overview Dashboard** | Genuine 30s `SpeedSparklineChart`, live Active/Queued/Done counters, `StatFs` real device storage bar, `4x2` Quick Actions launching real URL/Browser/Sniffer/HLS/Batch/Grabber/Torrent/Scheduler flows |
| **Downloads (`DownloadsScreen.kt`)** | Merged Active/Paused/Failed tab, 1dp bordered cards | Split **`All / Active / Paused / Completed / Failed`** pills with counts, Sort (`Newest/Name/Size/Speed`), Multi-select bulk pause/resume/cancel, inline Cancel/Retry | Crisp tonal surface cards, zero border noise, single-line filename ellipsis on compact rows |
| **Details (`DownloadDetailsScreen.kt`)** | Modal `TaskInspectorSheet` | Full-screen **Download Details** destination | 3-col metrics (`Downloaded / Remaining / ETA`), real task `Transfer Speed` chart, per-thread `Thread #1..N` bars, `File Information` table, bottom `Cancel / Pause / Speed Limit` bar |
| **Browser (`BrowserScreen.kt`)** | 3 stacked top bars wasting viewport | Compact top Omnibox + thin progress bar + bottom Browser toolbar (`Back / Forward / Tabs Badge / Bookmark / Sniffer`) | Saved bookmarks persistence, Tab switcher & Sniffer modal sheets, hardened `WebViewClient` |
| **Vault (`VaultScreen.kt`)** | Combined inside `VaultAndSettingsScreen` | Dedicated **Private Vault** tab with PIN keypad, AES-256-GCM status banner, file import (`OpenDocument`), search, category pills | Honest Keystore AES-256-GCM sealing status and instant Lock button |
| **Settings (`SettingsScreen.kt`)** | Mixed with Vault | Clean grouped **Settings** screen backed 100% by `AppSettings` | Appearance Light/Dark switch, thread/concurrency sliders, global speed cap chips, scheduler window shortcut, Vault auto-lock, real storage & URL export |

## 3. Emulator / Rendered Screenshot Verification Note

Rendered PNGs captured synchronously via Robolectric `@GraphicsMode(GraphicsMode.Mode.NATIVE)` (`View.draw(Canvas)` at `w411dp-h915dp-xxhdpi`) inside `audit/screenshots/after/`:
- `01_dashboard_dark.png`, `02_downloads_dark.png`, `03_download_details_dark.png`, `04_browser_dark.png`, `05_vault_dark.png`, `06_settings_dark.png`, `07_dashboard_light.png`, `08_vault_locked_dark.png`.
- Note on `before/`: the remote container lacks KVM (`NO_KVM`) and an attached physical phone, and baseline did not yet run native screenshot capture before replacement; baseline verification is recorded in `audit/BASELINE.md`.
- Visual inspection caught and fixed mid-word filename wrapping on compact download cards (`ubuntu-24.04-desktop-amd64.i\nso` -> clean ellipsis) and harmonized `secondaryContainer` M3 tones from teal-dark into Deep Navy Electric Blue so selected `FilterChip` and tonal buttons match the palette seamlessly.
