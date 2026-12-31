package dev.voltdm.app.engine

import dev.voltdm.app.model.AdBlockLevel
import dev.voltdm.app.model.MediaKind
import dev.voltdm.app.model.SniffedMedia
import java.net.URI

/**
 * Clean-room WebView Ad, Tracker & Popunder Blocker (Off / Standard / Aggressive + per-site whitelist)
 * + Live Network & DOM Media Sniffer built for Firefox-class browsing and 1DM+ movie/video grabbing.
 */
object AdBlockEngine {

    private val defaultBlockedDomains = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "googletagmanager.com",
        "google-analytics.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "taboola.com",
        "outbrain.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "highperformanceformat.com",
        "effectivegatecpm.com",
        "profitablegate.com",
        "topcreativeformat.com",
        "exoclick.com",
        "magsrv.com",
        "pemsrv.com",
        "juicyads.com",
        "trafficjunky.net",
        "trafficstars.com",
        "tsyndicate.com",
        "realsrv.com",
        "onclickalgo.com",
        "onclkds.com",
        "hilltopads.net",
        "hilltopads.com",
        "clickadu.com",
        "monetag.com",
        "admaven.com",
        "ad-maven.com",
        "acscdn.com",
        "dtscout.com",
        "betteradsystem.com",
        "popunder.net",
        "ero-advertising.com",
        "plugrush.com",
        "adspyglass.com",
        "bidvertiser.com",
        "scorecardresearch.com",
        "quantserve.com",
        "amazon-adsystem.com",
        "adnxs.com",
        "rubiconproject.com",
        "pubmatic.com",
        "criteo.com",
        "openx.net",
        "casalemedia.com",
        "mgid.com",
        "revcontent.com",
        "hotjar.com",
        "mixpanel.com",
        "clarity.ms",
        "mc.yandex.ru",
        "connect.facebook.net",
        "ads.twitter.com",
        "analytics.tiktok.com",
        "histats.com",
        "amung.us",
        "1xbet.com",
        "1xbit.com",
        "melbet.com",
        "mostbet.com",
        "parimatch.com",
        "4rabet.com",
        "stripchat.com",
        "chaturbate.com",
        "bongacams.com",
        "livejasmin.com",
        "cam4.com",
        "jerkmate.com"
    )

    private val aggressiveExtraDomains = setOf(
        "adcolony.com",
        "unityads.unity3d.com",
        "applovin.com",
        "smartadserver.com",
        "media.net",
        "advertising.com",
        "adf.ly",
        "ouo.io",
        "shrinkme.io",
        "gplinks.co",
        "v2links.com",
        "arolinks.com",
        "adrinolinks.in",
        "shareus.io",
        "shorte.st",
        "a-ads.com",
        "coinzilla.com",
        "coinhive.com",
        "surfe.pro",
        "pushame.com",
        "notifpush.com",
        "zpush.net",
        "sentry.io",
        "bugsnag.com",
        "fullstory.com",
        "segment.io",
        "amplitude.com",
        "appsflyer.com",
        "branch.io"
    )

    private val trustedDownloadHosts = setOf(
        "hubcloud.dad",
        "hubcloud.lol",
        "hubcloud.club",
        "hubcloud.art",
        "hubcdn.fans",
        "hubdrive.fit",
        "gdflix.dad",
        "gdflix.cfd",
        "gdflix.net",
        "vcloud.lol",
        "filepress.store",
        "drive.google.com",
        "drive.usercontent.google.com",
        "docs.google.com",
        "mediafire.com",
        "mega.nz",
        "pixeldrain.com",
        "gofile.io",
        "1fichier.com",
        "krakenfiles.com",
        "buzzheavier.com",
        "terabox.com",
        "archive.org",
        "github.com",
        "githubusercontent.com",
        "dropbox.com",
        "workers.dev",
        "r2.dev"
    )

    private val adPathHints = listOf(
        "/pagead/", "/adserver/", "/popunder", "/vast.xml", "/vpaid",
        "adsense", "adbanner", "/afu.php", "/invoke.js", "clickunder"
    )

    private val aggressivePathHints = listOf(
        "/pop.js", "/popunder.js", "/ads.js", "/adframe", "/interstitial",
        "/prebid", "/tracker.js", "/beacon", "/pixel.gif", "zoneid=", "smartlink"
    )

    private val downloadableExts = setOf(
        "mp4", "mkv", "webm", "avi", "mov", "flv", "m3u8", "mpd",
        "mp3", "m4a", "flac", "aac", "ogg", "wav",
        "zip", "rar", "7z", "tar", "gz", "iso",
        "apk", "xapk", "pdf", "epub", "torrent"
    )

    fun extractHost(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return runCatching { URI(url).host?.lowercase()?.removePrefix("www.") }.getOrNull()
    }

    fun isSameOrSubdomain(urlA: String?, urlB: String?): Boolean {
        val h1 = extractHost(urlA) ?: return false
        val h2 = extractHost(urlB) ?: return false
        return h1 == h2 || h1.endsWith(".$h2") || h2.endsWith(".$h1")
    }

    fun isKnownDownloadHost(url: String?): Boolean {
        val host = extractHost(url) ?: return false
        return matchesDomain(host, trustedDownloadHosts)
    }

    fun isHostWhitelisted(pageUrl: String?, allowedHosts: Set<String>): Boolean {
        if (allowedHosts.isEmpty()) return false
        val host = extractHost(pageUrl) ?: return false
        return matchesDomain(host, allowedHosts.map { it.lowercase().removePrefix("www.") }.toSet())
    }

    fun isAdOrTracker(
        url: String,
        customHosts: Set<String> = emptySet()
    ): Boolean = isAdOrTracker(
        url = url,
        pageUrl = null,
        level = AdBlockLevel.STANDARD,
        allowedHosts = emptySet(),
        customHosts = customHosts
    )

    fun isAdOrTracker(
        url: String,
        pageUrl: String?,
        level: AdBlockLevel,
        allowedHosts: Set<String> = emptySet(),
        customHosts: Set<String> = emptySet()
    ): Boolean {
        if (level == AdBlockLevel.OFF) return false
        if (isHostWhitelisted(pageUrl, allowedHosts)) return false
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        val normalizedCustom = if (customHosts.isEmpty()) emptySet() else customHosts.mapNotNull {
            val h = it.trim().lowercase().removePrefix("www.")
            h.ifEmpty { null }
        }.toSet()
        if (matchesDomain(host, defaultBlockedDomains) || matchesDomain(host, normalizedCustom)) {
            return true
        }
        val lower = url.lowercase()
        if (adPathHints.any { lower.contains(it) }) return true

        if (level == AdBlockLevel.AGGRESSIVE) {
            if (matchesDomain(host, aggressiveExtraDomains)) return true
            if (aggressivePathHints.any { lower.contains(it) }) return true
        }
        return false
    }

    fun isKnownAdPopupUrl(url: String): Boolean {
        if (isKnownDownloadHost(url)) return false
        return isAdOrTracker(url = url, pageUrl = null, level = AdBlockLevel.AGGRESSIVE)
    }

    private fun matchesDomain(host: String, blockSet: Set<String>): Boolean {
        if (blockSet.isEmpty()) return false
        var current = host
        while (current.contains('.')) {
            if (blockSet.contains(current)) return true
            current = current.substringAfter('.')
        }
        return blockSet.contains(current)
    }

    fun detectSniffedMedia(
        url: String,
        mimeType: String?,
        contentLength: Long,
        pageUrl: String,
        pageTitle: String,
        headers: Map<String, String>
    ): SniffedMedia? {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return null
        if (isAdOrTracker(url)) return null

        val lowerUrl = url.lowercase()
        val path = url.substringBefore('#').substringBefore('?')
        val rawName = path.substringAfterLast('/').ifBlank { "media_${System.currentTimeMillis()}" }
        val ext = rawName.substringAfterLast('.', "").lowercase()
        val mime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val isGenericAccept = mime == "*/*" || mime.contains("text/html")

        val queryHasVideo = lowerUrl.contains("mime=video") ||
            lowerUrl.contains("videoplayback") ||
            lowerUrl.contains(".mp4?") ||
            lowerUrl.contains(".mkv?") ||
            lowerUrl.contains(".webm?")
        val queryHasHls = lowerUrl.contains(".m3u8?") || lowerUrl.contains("playlist.m3u8") || lowerUrl.contains("master.m3u8")

        val isVideo = (!isGenericAccept && mime.startsWith("video/")) ||
            ext in setOf("mp4", "mkv", "webm", "mov", "avi", "flv") ||
            queryHasVideo
        val isHls = ext == "m3u8" || mime.contains("mpegurl") || queryHasHls
        val isAudio = (!isGenericAccept && mime.startsWith("audio/")) ||
            ext in setOf("mp3", "m4a", "flac", "aac", "ogg", "wav")
        val isArchive = ext in setOf("zip", "rar", "7z", "tar", "gz", "iso")
        val isApk = ext in setOf("apk", "xapk") || mime.contains("android.package")
        val isDoc = ext in setOf("pdf", "epub") || mime == "application/pdf"

        if (!(isVideo || isHls || isAudio || isArchive || isApk || isDoc || ext in downloadableExts)) {
            return null
        }

        // Ignore tiny 1-5KB audio/video telemetry pings unless it's a playlist (.m3u8)
        if (!isHls && contentLength in 1L..4096L) return null

        val kind = when {
            isHls -> MediaKind.HLS
            isVideo -> MediaKind.VIDEO
            isAudio -> MediaKind.AUDIO
            isArchive -> MediaKind.ARCHIVE
            isApk -> MediaKind.APK
            isDoc -> MediaKind.DOCUMENT
            else -> MediaKind.FILE
        }

        val finalName = if (rawName.contains('.') && ext in downloadableExts) rawName else when (kind) {
            MediaKind.HLS -> "stream_${System.currentTimeMillis() % 10000}.m3u8"
            MediaKind.VIDEO -> "video_${System.currentTimeMillis() % 10000}.mp4"
            MediaKind.AUDIO -> "audio_${System.currentTimeMillis() % 10000}.mp3"
            else -> rawName
        }

        return SniffedMedia(
            url = url,
            fileName = SegmentedDownloadEngine.sanitizeFileName(finalName),
            mimeType = mimeType,
            sizeBytes = contentLength,
            pageTitle = pageTitle,
            pageUrl = pageUrl,
            headers = headers,
            kind = kind
        )
    }

    const val COSMETIC_AD_HIDE_JS = """
        (function() {
          try {
            var selectors = [
              '[id*="google_ads"]', '[class*="ad-banner"]', '[class*="adsbygoogle"]',
              '.sponsored-ad', '.popup-overlay', 'ins.adsbygoogle',
              'iframe[src*="adsterra"]', 'iframe[src*="doubleclick"]', 'iframe[src*="hilltop"]'
            ];
            selectors.forEach(function(s) {
              document.querySelectorAll(s).forEach(function(el) {
                el.style.setProperty('display', 'none', 'important');
              });
            });
          } catch (e) {}
        })();
    """

    /**
     * Neutralizes full-screen transparent click-hijack overlays common on movie sites
     * so taps land directly on real Download buttons instead of ad overlays.
     */
    const val POPUP_OVERLAY_GUARD_JS = """
        (function() {
          try {
            if (!window.__voltOverlayGuard) {
              window.__voltOverlayGuard = true;
              var origOpen = window.open;
              window.open = function(url, name, specs) {
                if (!url || url === 'about:blank') return null;
                var u = String(url).toLowerCase();
                var bad = ['popads','popcash','adsterra','monetag','hilltop','propeller','exoclick','clickadu','realsrv','tsyndicate','highperformanceformat','effectivegatecpm','profitablegate','topcreativeformat','magsrv','pemsrv','acscdn','onclkds','1xbet','melbet','mostbet','stripchat','chaturbate','bongacams'];
                for (var i = 0; i < bad.length; i++) {
                  if (u.indexOf(bad[i]) !== -1) return null;
                }
                return origOpen ? origOpen.call(window, url, name, specs) : null;
              };
              window.__voltSweepOverlays = function() {
                var vw = window.innerWidth || 360;
                var vh = window.innerHeight || 640;
                document.querySelectorAll('div, a, span, ins, section').forEach(function(el) {
                  var cs = window.getComputedStyle(el);
                  if (!cs || cs.display === 'none') return;
                  if (cs.position === 'fixed' || cs.position === 'absolute') {
                    var r = el.getBoundingClientRect();
                    var z = parseInt(cs.zIndex || '0', 10);
                    var op = parseFloat(cs.opacity || '1');
                    var noContent = (el.innerText || '').trim().length === 0;
                    var coversLarge = r.width >= vw * 0.65 && r.height >= vh * 0.55;
                    var invisibleBg = op <= 0.08 || (cs.backgroundColor === 'rgba(0, 0, 0, 0)' || cs.backgroundColor === 'transparent');
                    var isOverlay = (coversLarge && (invisibleBg || noContent)) || (z >= 9999 && invisibleBg && noContent);
                    if (isOverlay && !el.querySelector('video, input, form, main')) {
                      el.style.setProperty('pointer-events', 'none', 'important');
                      el.style.setProperty('display', 'none', 'important');
                    }
                  }
                });
              };
              if (typeof MutationObserver !== 'undefined' && document.documentElement) {
                var timer = null;
                var mo = new MutationObserver(function() {
                  if (timer) return;
                  timer = setTimeout(function() {
                    timer = null;
                    try { window.__voltSweepOverlays(); } catch (e) {}
                  }, 350);
                });
                mo.observe(document.documentElement, { childList: true, subtree: true });
              }
            }
            if (window.__voltSweepOverlays) window.__voltSweepOverlays();
          } catch (e) {}
        })();
    """

    const val AGGRESSIVE_COSMETIC_HIDE_JS = """
        (function() {
          try {
            var selectors = [
              '[id*="google_ads"]', '[class*="ad-banner"]', '[class*="adsbygoogle"]',
              '.sponsored-ad', '.popup-overlay', 'ins.adsbygoogle',
              'iframe[src*="ads"]', 'iframe[src*="doubleclick"]', 'iframe[src*="adsterra"]',
              '[id*="popunder"]', '[class*="floating-ad"]', '[class*="sticky-ad"]',
              'a[target="_blank"][style*="fixed"]'
            ];
            selectors.forEach(function(s) {
              document.querySelectorAll(s).forEach(function(el) {
                el.style.setProperty('display', 'none', 'important');
              });
            });
          } catch (e) {}
        })();
    """

    const val DOM_VIDEO_SNIFFER_JS = """
        (function() {
          try {
            if (!window.VoltMediaBridge) return;
            var seen = {};
            function emit(u, mime) {
              if (!u || typeof u !== 'string') return;
              if (u.indexOf('http://') !== 0 && u.indexOf('https://') !== 0) return;
              if (seen[u]) return;
              seen[u] = true;
              window.VoltMediaBridge.onDomMediaFound(u, mime || 'video/mp4');
            }
            document.querySelectorAll('video, audio, source').forEach(function(el) {
              emit(el.currentSrc || el.src || el.getAttribute('data-src'), el.type || (el.tagName === 'AUDIO' ? 'audio/mpeg' : 'video/mp4'));
            });
          } catch (e) {}
        })();
    """

    const val DARK_WEB_CSS_JS = """
        (function() {
          var id = 'voltdm-dark-filter';
          if (!document.getElementById(id)) {
            var st = document.createElement('style');
            st.id = id;
            st.textContent = 'html { filter: invert(0.92) hue-rotate(180deg); background: #0d0f14 !important; } img, video, picture { filter: invert(1) hue-rotate(180deg); }';
            document.head && document.head.appendChild(st);
          }
        })();
    """

    const val FINGERPRINT_GUARD_JS = """
        (function() {
          try {
            if (window.__voltFpGuard) return;
            window.__voltFpGuard = true;
            function def(obj, prop, val) {
              try {
                Object.defineProperty(obj, prop, { get: function() { return val; }, configurable: true });
              } catch (e) {}
            }
            def(navigator, 'hardwareConcurrency', 4);
            def(navigator, 'deviceMemory', 4);
            def(navigator, 'doNotTrack', '1');
            def(navigator, 'globalPrivacyControl', true);
            if (navigator.getBattery) {
              navigator.getBattery = function() { return Promise.reject(new Error('Blocked')); };
            }
            var origToDataURL = HTMLCanvasElement.prototype.toDataURL;
            HTMLCanvasElement.prototype.toDataURL = function() {
              try {
                var ctx = this.getContext('2d');
                if (ctx && this.width > 0 && this.height > 0 && this.width <= 512 && this.height <= 512) {
                  var d = ctx.getImageData(0, 0, 1, 1);
                  d.data[0] = d.data[0] ^ 1;
                  ctx.putImageData(d, 0, 0);
                }
              } catch (e) {}
              return origToDataURL.apply(this, arguments);
            };
            if (window.WebGLRenderingContext) {
              var origParam = WebGLRenderingContext.prototype.getParameter;
              WebGLRenderingContext.prototype.getParameter = function(p) {
                if (p === 37445) return 'Generic Vendor';
                if (p === 37446) return 'Generic Renderer';
                return origParam.apply(this, arguments);
              };
            }
          } catch (e) {}
        })();
    """

    const val ANNOYANCE_GUARD_JS = """
        (function() {
          try {
            if (window.Notification) {
              window.Notification.requestPermission = function() { return Promise.resolve('denied'); };
            }
            function hideBanners() {
              var sels = [
                '#onetrust-banner-sdk', '#CybotCookiebotDialog', '.cc-window', '.cc-banner',
                '[id*="cookie-consent" i]', '[id*="cookie-banner" i]', '[class*="cookie-banner" i]',
                '[class*="cookie-consent" i]', '[aria-label*="cookie" i][role="dialog"]',
                '[class*="consent-modal" i]', '.fc-consent-root'
              ];
              sels.forEach(function(s) {
                document.querySelectorAll(s).forEach(function(el) {
                  el.style.setProperty('display', 'none', 'important');
                });
              });
              if (document.body && document.body.style.overflow === 'hidden') {
                var anyModal = document.querySelector('[role="dialog"]:not([style*="none"])');
                if (!anyModal) document.body.style.overflow = 'auto';
              }
            }
            hideBanners();
            if (!window.__voltAnnoyObs && document.documentElement) {
              window.__voltAnnoyObs = new MutationObserver(hideBanners);
              window.__voltAnnoyObs.observe(document.documentElement, { childList: true, subtree: true });
            }
          } catch (e) {}
        })();
    """

    fun readerModeJs(dark: Boolean): String {
        val bg = if (dark) "#111315" else "#F3F4F6"
        val fg = if (dark) "#F3F4F6" else "#111827"
        val muted = if (dark) "#9CA3AF" else "#4B5563"
        val surface = if (dark) "#191C20" else "#FFFFFF"
        val border = if (dark) "#2A2F37" else "#E2E5E9"
        return """
            (function() {
              try {
                if (document.getElementById('voltdm-reader-root')) return;
                var candidate = document.querySelector('article, main, [role="main"], .post-content, .article-content, .entry-content');
                if (!candidate) {
                  var best = null, bestLen = 0;
                  document.querySelectorAll('div, section').forEach(function(el) {
                    var txt = (el.innerText || '').trim();
                    if (txt.length > bestLen && el.querySelectorAll('p').length >= 2) {
                      bestLen = txt.length;
                      best = el;
                    }
                  });
                  candidate = best || document.body;
                }
                if (!candidate) return;
                var title = document.title || location.hostname;
                var cloned = candidate.cloneNode(true);
                cloned.querySelectorAll('script, style, nav, footer, aside, iframe, ins, .ad, [class*="ads" i], [id*="ads" i], button').forEach(function(n) { n.remove(); });
                var style = document.createElement('style');
                style.id = 'voltdm-reader-style';
                style.textContent =
                  'html, body { background: $bg !important; color: $fg !important; margin: 0 !important; padding: 0 !important; font-family: system-ui, -apple-system, sans-serif !important; }' +
                  '#voltdm-reader-root { max-width: 68ch; margin: 0 auto; padding: 20px 18px 64px; line-height: 1.68; font-size: 18px; color: $fg; }' +
                  '#voltdm-reader-meta { color: $muted; font-size: 13px; margin-bottom: 18px; padding-bottom: 12px; border-bottom: 1px solid $border; }' +
                  '#voltdm-reader-root h1, #voltdm-reader-root h2, #voltdm-reader-root h3 { line-height: 1.28; color: $fg; margin-top: 1.2em; }' +
                  '#voltdm-reader-root p, #voltdm-reader-root li { margin-bottom: 1.0em; color: $fg; }' +
                  '#voltdm-reader-root pre, #voltdm-reader-root blockquote { background: $surface; border: 1px solid $border; border-radius: 8px; padding: 12px; overflow-x: auto; }' +
                  '#voltdm-reader-root img { max-width: 100%; height: auto; border-radius: 8px; }';
                var root = document.createElement('div');
                root.id = 'voltdm-reader-root';
                var hdr = document.createElement('h1');
                hdr.textContent = title;
                var meta = document.createElement('div');
                meta.id = 'voltdm-reader-meta';
                meta.textContent = location.hostname + ' • Volt Reader Mode';
                root.appendChild(hdr);
                root.appendChild(meta);
                root.appendChild(cloned);
                document.head.innerHTML = '';
                document.head.appendChild(style);
                document.body.innerHTML = '';
                document.body.appendChild(root);
              } catch (e) {}
            })();
        """.trimIndent()
    }
}
