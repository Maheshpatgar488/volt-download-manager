# VoltDM — Phase 0 Baseline Verification Report

**Branch:** `redesign/audit-v2` (created cleanly from `main` @ commit `f74638f`)  
**Repository:** `/home/antigravity/VoltDM` (`https://github.com/Maheshpatgar488/volt-download-manager`)  
**Audit Date:** 2026-12-30  

## 1. Untouched Baseline Build & Test Results

Executed prior to any source modification:

```bash
./gradlew testDebugUnitTest lintDebug --no-daemon
```

- **Exit Code:** `0` (`BUILD SUCCESSFUL in 24s`)
- **Unit & Robolectric UI Tests (`app/src/test/java/dev/voltdm/app/`):**
  - `VoltEngineTest`: **5 / 5 passed** (32-thread segmented HTTP download, HLS master + segments, batch wildcard expansion + link grabber, `.torrent` + `magnet:` Bencode parsing, `SpeedLimiter` token-bucket throttling).
  - `VoltMultiDeviceUiTest`: **6 / 6 passed** (`320dp` narrow, `411dp` standard, `840dp` tablet/foldable, Dark & Light themes, `fontScale = 1.5f`, TalkBack & 48dp touch targets, `TaskStore` salted SHA-256 PIN verification).
- **Android Lint (`lintDebug`):** 0 errors.

## 2. Reference Release APK Verification

Inspected file: `app/build/outputs/apk/release/app-release.apk`

- **Exact File Size:** `1,638,717` bytes (~`1.56 MiB`)
- **Signing Verification (`apksigner verify --verbose --print-certs`):**
  - Signed with persistent project keystore `app/volt-release.keystore` (`CN=VoltDM`)
  - Signer #1 SHA-256 digest: `912681d8e263bd073bc26906e1e45bba0aad108a9d0c519797f0edb06db1d5ec`
  - Package ID: `dev.voltdm.app` (`versionCode = 100`, `versionName = 1.0.0`, `minSdk = 26`, `targetSdk = 35`)
- **APK Size Breakdown (compressed ZIP entries):**
  - `classes.dex` (`2,640.2 KB` raw): `1,260.5 KB` compressed (`76.9%` of APK — R8 minified Kotlin + Jetpack Compose + Material 3 + OkHttp + Coroutines)
  - `resources.arsc`: `163.3 KB`
  - `okhttp3/internal/publicsuffix/publicsuffixes.gz`: `40.4 KB`
  - Native libraries (`libandroidx.graphics.path.so` across 4 ABIs): `36.6 KB` (`10.5 KB` x86_64, `9.9 KB` arm64-v8a, `9.1 KB` x86, `7.1 KB` armeabi-v7a)
  - `res/*`: `10.2 KB` (vector XML launcher icons + minimal XML configs; no heavy raster assets)
  - `META-INF/*` + `kotlin/*` + baseline profile: `~26.4 KB`

**Root Cause of 1.56 MiB Size:**  
`isMinifyEnabled = true` + `isShrinkResources = true` (R8 tree-shaking) combined with zero bundled native C/C++ download/torrent engines (`libtorrent` / `ffmpeg` are absent; segmentation & Bencode parsing are implemented in pure Kotlin). The small APK size is genuine efficiency, not missing code.

## 3. Baseline Environment Capabilities & Constraints

- **Host OS:** Linux container (`Ubuntu 24.04`), Java 17, Android SDK Build Tools `35.0.0`, `adb`, `mobsfscan` available.
- **Hardware Virtualization:** `/dev/kvm` is **not present** (`NO_KVM`), and no physical device (`adb devices` empty) is attached inside this remote container.
  - Therefore, UI verification uses **Robolectric SDK 34 Compose Multi-Device Tests** (plus PNG screenshot capture if JVM Compose rendering supports `captureToImage()` / Roborazzi), while physical iQOO Neo 10 / emulator KVM checks are explicitly documented as manual on-device steps if KVM is unavailable.
