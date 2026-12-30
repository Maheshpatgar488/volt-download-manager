# VoltDM — Phase 13 Test Execution Results

All checks listed below were executed cleanly against final `main` code (`./gradlew testDebugUnitTest lintDebug lintVitalRelease assembleRelease --no-daemon`).

## 1. Unit & Engine Integration Tests (`VoltEngineTest`) — **8 / 8 PASSED**

Command: `./gradlew testDebugUnitTest lintDebug lintVitalRelease assembleRelease --no-daemon` (`0` errors, `0` skipped, `0` failed)

1. `segmented32ThreadDownloadMatchesExactPayload`: 9 MB payload across `MockWebServer` verifying >= 16 parallel HTTP range requests + byte-for-byte payload integrity (`PASS`).
2. `hlsMasterAndMediaDownloadConcatenatesSegmentsInOrder`: Master `.m3u8` -> `1920x1080` variant selection -> ordered `.ts` muxing (`PASS`).
3. `hlsDownloaderRejectsUnsupportedDrmSampleAes`: Verifies `#EXT-X-KEY:METHOD=SAMPLE-AES` raises `HttpDownloadException(415)` (`PASS`).
4. `resumePartialSegmentedChunksWritesRemainingBytesOnly`: Seeds partially downloaded `.vpart` + chunk metadata and verifies only missing ranges fetch + exact payload completion (`PASS`).
5. `batchPatternAndHtmlGrabberExtractMediaCleanly`: Tests `[001..004]`, `[a..c]`, and HTML video/archive extraction while ignoring `javascript:` (`PASS`).
6. `torrentBencodeAndMagnetParserWorks`: Decodes single/multi-file Bencode `.torrent`, SHA-1 `info_hash`, trackers, BEP-19 WebSeeds, and `magnet:?` URIs (`PASS`).
7. `adBlockAndMediaSnifferClassifyCorrectly`: Blocks ad/tracker domains while detecting `.m3u8` + headers cleanly (`PASS`).
8. `vaultCryptoSealsAndUnsealsPayloadAndRejectsTampering`: AES-256-GCM encryption/decryption roundtrip on 128 KB payload + `AEADBadTagException` verification on corrupted ciphertext (`PASS`).

## 2. Multi-Device, Multi-Font-Scale, RTL & Security UI Suite (`VoltMultiDeviceUiTest`) — **10 / 10 PASSED**

1. `compactNarrowPhone320dp_allFiveTabsAndPinKeypadWork` (`w320dp-h568dp`): Verifies Dashboard, Downloads (`Failed (1)` filter), Browser, Vault PIN keypad (`1234 -> Unlock -> secret_clip.mp4`), Settings (`Engine`), and `48dp` touch targets (`PASS`).
2. `standardPhone360dp_newDownloadSheetAndSliderWork` (`w360dp-h800dp`): Verifies `NewDownloadSheetContent` URL Add sheet, `1–16` thread slider (`16x threads`), `Add to Queue`, and `Start Download` (`>=48dp`) CTA (`PASS`).
3. `extremeFontScale200pct_detailsScreenAndExpiredRefreshAccessible` (`w411dp-h915dp`, **`fontScale = 2.0f`**): Verifies `DownloadDetailsScreen` at 200% system font scale renders filename & `Refresh Link` (`>=48dp`) cleanly without vertical letter wrapping or clipping (`PASS`).
4. `tablet600dp_switchesToNavigationRailAndTwoColumnDownloads` (`w600dp-h960dp`): Verifies `NavigationRail` + 2-column grid layout (`PASS`).
5. `foldableLandscape840dp_lightThemeDashboardAndSettingsWork` (`w840dp-h600dp`, **Light Theme**): Verifies Swiss Precision Graphite Light mode across 2-column Dashboard + Settings (`Global speed limiter` / `Unlimited`) (`PASS`).
6. `batchDeduplicationSkipsAlreadyQueuedUrls`: Verifies duplicate/invalid URL filtering in `DownloadController.addBatchDownloadsDetailed` (`PASS`).
7. `vaultPinIsHashedWithSaltNeverPlaintext`: Verifies `TaskStore` salted SHA-256 storage & timing-safe verification (`PASS`).
8. `checksumVerifierComputesSha256AndDetectsMismatch`: Verifies `ChecksumVerifier` SHA-256 hex digest computation & mismatch rejection (`PASS`).
9. `captureRedesignedScreenshotsToAuditDir`: Renders & exports 8 Swiss Precision Graphite screen screenshots (`01_dashboard_dark.png`..`08_vault_locked_dark.png`) under Robolectric Native graphics (`PASS`).
10. `captureStressPersonaScreenshots`: Renders & exports narrow `320dp` (`09_dashboard_320dp.png`), `320dp` + `200% fontScale` Details (`10_details_320dp_font200.png`), and `320dp` + `RTL` (`11_dashboard_320dp_rtl.png`) screenshots (`PASS`).

## 3. Android Lint & Static Analysis

- `./gradlew lintDebug`: **Exit 0** (`app/build/reports/lint-results-debug.html`).
- `./gradlew lintVitalRelease`: **Exit 0**.
- `mobsfscan`: **0 Errors, 0 Warnings** (Info-level domain config / optional attestation prompts only).
- Token audit (`rg` in `ui/screens` & `ui/components`): **`TOKEN_AUDIT_CLEAN`**.

## 4. Environment Limitation Disclosure (Physical Device / Emulator)

- No physical Android device (`adb devices` empty) and no `/dev/kvm` hypervisor (`NO_KVM`) exist inside this remote cloud Linux VM.
- Therefore, physical device tests on **iQOO Neo 10** (live hardware cellular/Wi-Fi switching, Android System Gallery `.nomedia` check, interactive WebView playback, APK side-by-side upgrade install from v1.0.0 to redesigned build) require on-device verification by the user after downloading the signed release APK.
