package dev.voltdm.app.engine

import dev.voltdm.app.model.AdBlockLevel
import dev.voltdm.app.model.MediaKind
import dev.voltdm.app.model.SniffedMedia
import java.net.URI

/**
 * Clean-room WebView Ad/Tracker Blocker (Off / Standard / Aggressive + per-site whitelist)
 * + Live Media Sniffer matching 1DM+ / Firefox Enhanced Tracking Protection behavior.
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
        "exoclick.com",
        "juicyads.com",
        "trafficjunky.net",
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
        "analytics.tiktok.com"
    )

    private val aggressiveExtraDomains = setOf(
        "hilltopads.net",
        "hilltopads.com",
        "clickadu.com",
        "ad-maven.com",
        "admaven.com",
        "monetag.com",
        "tsyndicate.com",
        "realsrv.com",
        "onclickalgo.com",
        "bidvertiser.com",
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
        "popunder.net",
        "trafficstars.com",
        "ero-advertising.com",
        "plugrush.com",
        "adspyglass.com",
        "a-ads.com",
        "coinzilla.com",
        "coinhive.com",
        "sentry.io",
        "bugsnag.com",
        "fullstory.com",
        "segment.io",
        "amplitude.com",
        "appsflyer.com",
        "branch.io"
    )

    private val adPathHints = listOf(
        "/pagead/", "/adserver/", "/popunder", "/vast.xml", "/vpaid", "adsense", "adbanner"
    )

    private val aggressivePathHints = listOf(
        "/pop.js", "/popunder.js", "/ads.js", "/adframe", "/interstitial",
        "/prebid", "/tracker.js", "/beacon", "/pixel.gif", "clickunder"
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
        if (matchesDomain(host, defaultBlockedDomains) || matchesDomain(host, customHosts)) {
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

    fun isKnownAdPopupUrl(url: String): Boolean =
        isAdOrTracker(url = url, pageUrl = null, level = AdBlockLevel.AGGRESSIVE)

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

        val path = url.substringBefore('#').substringBefore('?')
        val rawName = path.substringAfterLast('/').ifBlank { "media_${System.currentTimeMillis()}" }
        val ext = rawName.substringAfterLast('.', "").lowercase()
        val mime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()

        val isVideo = mime.startsWith("video/") || ext in setOf("mp4", "mkv", "webm", "mov", "avi", "flv")
        val isHls = ext == "m3u8" || mime.contains("mpegurl")
        val isAudio = mime.startsWith("audio/") || ext in setOf("mp3", "m4a", "flac", "aac", "ogg", "wav")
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

        val finalName = if (rawName.contains('.')) rawName else when (kind) {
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
              '.sponsored-ad', '.popup-overlay', 'ins.adsbygoogle'
            ];
            selectors.forEach(function(s) {
              document.querySelectorAll(s).forEach(function(el) {
                el.style.setProperty('display', 'none', 'important');
              });
            });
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
              '[id*="popunder"]', '[class*="floating-ad"]', '[class*="sticky-ad"]'
            ];
            selectors.forEach(function(s) {
              document.querySelectorAll(s).forEach(function(el) {
                el.style.setProperty('display', 'none', 'important');
              });
            });
            document.querySelectorAll('div, a').forEach(function(el) {
              var cs = window.getComputedStyle(el);
              if (cs && cs.position === 'fixed' && parseInt(cs.zIndex || '0', 10) >= 99999) {
                if (!el.querySelector('video, input, button')) {
                  el.style.setProperty('display', 'none', 'important');
                }
              }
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
}
