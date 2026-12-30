package dev.voltdm.app.engine

import dev.voltdm.app.model.MediaKind
import dev.voltdm.app.model.SniffedMedia
import java.net.URI

/**
 * Clean-room WebView Ad/Tracker Blocker + Live Media Sniffer matching 1DM+ privacy browser behavior.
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

    private val adPathHints = listOf(
        "/pagead/", "/adserver/", "/popunder", "/vast.xml", "/vpaid", "adsense", "adbanner"
    )

    private val downloadableExts = setOf(
        "mp4", "mkv", "webm", "avi", "mov", "flv", "m3u8", "mpd",
        "mp3", "m4a", "flac", "aac", "ogg", "wav",
        "zip", "rar", "7z", "tar", "gz", "iso",
        "apk", "xapk", "pdf", "epub", "torrent"
    )

    fun isAdOrTracker(url: String, customHosts: Set<String> = emptySet()): Boolean {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        if (matchesDomain(host, defaultBlockedDomains) || matchesDomain(host, customHosts)) {
            return true
        }
        val lower = url.lowercase()
        return adPathHints.any { lower.contains(it) }
    }

    private fun matchesDomain(host: String, blockSet: Set<String>): Boolean {
        if (blockSet.isEmpty()) return false
        var current = host
        while (current.contains('.')) {
            if (blockSet.contains(current)) return true
            current = current.substringAfter('.')
        }
        return false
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
