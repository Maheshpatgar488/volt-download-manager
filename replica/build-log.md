# VoltDM Build Log

- **S01 Downloads Hub**: done (`DownloadsScreen.kt`, 32x chunk telemetry bar, category/status filters, search, clipboard bar, FAB)
- **S02 New Download Sheet**: done (`SegmentComponents.kt`, URL probing, HLS variant selector, 1..32 connection slider + presets, Vault/Wi-Fi/Schedule toggles)
- **S03 Ad-Block Privacy Browser & Sniffer**: done (`BrowserScreen.kt`, multi-tab, incognito, desktop UA, dark CSS, ad/popup shield counter, floating media capture pill)
- **S04 Transfer Inspector**: done (`SegmentComponents.kt`, live chunk map, per-task thread & speed cap controls, Refresh Expired Link CTA, open/share/delete)
- **S05 Tools & Power Grabber**: done (`ToolsScreen.kt`, Batch `[001..050]` + `.txt` import/export, Webpage Grabber, Torrent/Magnet Bencode parser + BEP-19 WebSeed, Scheduler & Global Cap)
- **S06 Private Vault & Settings**: done (`VaultAndSettingsScreen.kt`, `.nomedia` hidden vault with PIN lock, turbo defaults, browser privacy switches, light/dark toggle)
- **Torrent Scope Note**: Full `.torrent` Bencode & `magnet:` metadata parsing + BEP-19 32x HTTP WebSeed transfer implemented; full UDP/TCP BitTorrent peer-wire swarm omitted cleanly in v1.0.0 to avoid 40+ MB native `.so` bloat (release APK is 1.6 MB).
