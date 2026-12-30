# VoltDM — Phase 11 Security Audit (OWASP MASVS / MASTG)

## 1. Automated SAST Scan (`mobsfscan`)

Executed against all Java/Kotlin sources, `AndroidManifest.xml`, and XML configs after redesign & hardening edits:

- **High / Critical / Warning findings:** **0**
- **Info findings only:**
  - `android_manifest_domain_config_cleartext`: intentionally permits cleartext strictly on `localhost`, `127.0.0.1`, `10.0.2.2` in `res/xml/network_security_config.xml` (`MockWebServer` / local debug), while `base-config` enforces `cleartextTrafficPermitted="false"`.
  - Informational hardening prompts (`android_certificate_transparency`, `android_root_detection`, `android_safetynet`, `android_ssl_pinning`, `android_prevent_screenshot`, `android_tapjacking` global heuristics).

## 2. Control-by-Control Verification

| Control / Surface | Implementation | Status |
|---|---|---|
| **Private Vault At-Rest Encryption** | `VaultCrypto.kt` uses Android Keystore `AES/GCM/NoPadding` (`256-bit` key alias `voltdm_vault_aes256_v1`, 12-byte random IV, 128-bit GCM auth tag). Completed Vault downloads & imported files are sealed in place and verified against ciphertext tampering (`VoltEngineTest.vaultCryptoSealsAndUnsealsPayloadAndRejectsTampering`). | **Hardened** |
| **Ephemeral Decryption & Auto-Lock** | Viewing/sharing a Vault file decrypts strictly into `cacheDir/vault_view/`, served via `FileProvider` `share_cache`, and automatically wiped by `lockVault()`, `deleteTask()`, and `MainActivity.onStop()` when `vaultAutoLockOnBackground = true`. | **Hardened** |
| **Vault PIN Authentication** | 16-byte `SecureRandom` per-user salt + `SHA-256` hash (`TaskStore.kt`), constant-time comparison via `MessageDigest.isEqual`. Legacy plaintext PIN migration preserved. | **Hardened** |
| **Screen Capture & Tapjacking** | `FLAG_SECURE` enabled dynamically while viewing unlocked Vault; `filterTouchesWhenObscured = true` on root `decorView`; `android:launchMode="singleInstance"` + `android:taskAffinity=""` + `android:allowBackup="false"`. | **Verified** |
| **WebView Hardening** | `allowFileAccess = false`, `allowContentAccess = false`, `mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW`, third-party cookies disabled (`setAcceptThirdPartyCookies(..., false)`), `shouldOverrideUrlLoading` permits only `https://` / localhost `http://` and routes `magnet:` links to Inspector while blocking `file://`, `content://`, `javascript:` schemes; background thread `shouldInterceptRequest` marshals UI updates onto `Handler(Looper.getMainLooper())`. | **Fixed & Hardened** |
| **HLS DRM Handling** | `HlsDownloader.parseM3u8` rejects unsupported `SAMPLE-AES` / DRM key methods explicitly with HTTP `415` error instead of downloading unreadable ciphertext. | **Fixed** |
| **Exported Components & Providers** | Only `MainActivity` is exported (with narrow `MAIN`, `magnet:`, `https/*.torrent`, `SEND text/plain` filters). `VoltDownloadService` and `FileProvider` have `android:exported="false"`. | **Verified** |

## 3. Residual Risks & Notes

- **Incognito Cookie Isolation on Android WebView:** Android's `CookieManager` is process-global; VoltDM avoids disabling cookies process-wide (`setAcceptCookie(false)` bug fixed) so concurrent normal tabs stay functional, and skips reading/attaching cookies on incognito requests while disabling `domStorageEnabled` per incognito tab. Complete cookie-jar isolation across WebView instances is an Android WebView API limitation unless running in an isolated child process.
- **No Certificate Pinning:** Intentional, as VoltDM is a general-purpose user download manager connecting to arbitrary HTTPS CDNs chosen by the user; system trust anchors remain strictly enforced.
