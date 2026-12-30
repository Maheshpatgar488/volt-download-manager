# VoltDM — Phase 12 Performance & APK Size Audit

## 1. Exact Build Footprint Comparison

| Artifact | Baseline (`main` @ `f74638f`) | Redesigned (`redesign/audit-v2`) | Notes |
|---|---|---|---|
| **Signed Release APK (`app-release.apk`)** | `1,638,717` bytes (~`1.56 MiB`) | **`1,740,413` bytes (~`1.66 MiB`)** | `+101.7 KB` for Dashboard sparkline Canvas, Details screen, Vault AES-GCM sealing, Bookmarks, Sort/Multi-Select & 5-tab UI |
| **Signed Release AAB (`app-release.aab`)** | Not built on baseline | **`3,948,695` bytes (~`3.77 MiB`)** | Uncompressed Play App Bundle across split resources & ABIs |

## 2. Internal Breakdown of Redesigned `app-release.apk` (`1,740,413` bytes)

- **`classes.dex`:** `1,366.7 KB` compressed (`2,901.0 KB` raw) — R8 full-mode shrinking (`isMinifyEnabled = true`) containing VoltDM Kotlin code, Jetpack Compose Material 3, OkHttp `4.12.0`, Kotlin Coroutines `1.9.0`, and AndroidX core.
- **`resources.arsc`:** `166.6 KB` (`isShrinkResources = true`).
- **`okhttp3/internal/publicsuffix/publicsuffixes.gz`:** `40.4 KB`.
- **Native Libraries (`libandroidx.graphics.path.so`):** `36.6 KB` total across 4 ABIs (`10.5 KB` x86_64, `9.9 KB` arm64-v8a, `9.1 KB` x86, `7.1 KB` armeabi-v7a).
- **`res/*` + `META-INF/*` + `kotlin/*` + baseline profile:** `~38.7 KB`.

## 3. Why VoltDM is ~1.66 MiB (Genuine Technical Explanation)

Legacy bloated download managers (`25–80 MB`) bundle native `ffmpeg`, `libtorrent` C++ `.so` shared libraries per CPU ABI, ad/analytics SDKs, and unshrunk legacy icon packs. VoltDM uses:
1. **R8 Minification & Resource Shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`).**
2. **Pure-Kotlin Engines (`0` C/C++ download/torrent `.so` binaries):** Multi-connection range splitting, `FileChannel` positional writes, Bencode `.torrent`/magnet parsing, HLS AES-128 decryption, and Keystore AES-256-GCM Vault sealing are all implemented on top of standard Android runtime + OkHttp.
3. **Vector Icons (`material-icons-extended` tree-shaken by R8) & Zero Unused Raster Drawables.**

## 4. Runtime & UI Performance Measures

- **Main-Thread Safety:** All `probe()`, segmented HTTP `pwrite`, HLS segment writes, `TaskStore` persistence, and `VaultCrypto` file sealing execute on `Dispatchers.IO` / background coroutines. Fixed WebView `shouldInterceptRequest` off-thread Compose state mutation using `Handler(Looper.getMainLooper())`.
- **Lazy List Rendering:** Transfers, chunks, grabbed links, and vault items render through `LazyColumn` / `LazyVerticalGrid` with stable unique keys (`key = { it.id }`, `key = { "chunk_${it.index}" }`).
- **Telemetry Throttling:** Segment progress updates throttle at `220ms`, disk JSON persistence throttles at `1500ms`, speed sparkline sampling throttles at `950ms–1000ms` (24/30-sample bounded ring buffers).
- **Removed `rememberInfiniteTransition`:** Eliminated idle frame invalidations when no transfers are moving.
