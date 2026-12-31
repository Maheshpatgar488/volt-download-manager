package dev.voltdm.app.model

import java.util.UUID

enum class DownloadStatus {
    PROBING,
    QUEUED,
    SCHEDULED,
    ACTIVE,
    PAUSED,
    COMPLETED,
    FAILED
}

enum class DownloadCategory(val label: String) {
    ALL("All"),
    VIDEO("Video"),
    MUSIC("Music"),
    DOCS("Docs"),
    ARCHIVE("Archive"),
    APK("APK"),
    TORRENT("Torrent"),
    OTHER("Other");

    companion object {
        fun infer(fileName: String, mimeType: String? = null, isTorrent: Boolean = false): DownloadCategory {
            if (isTorrent || fileName.endsWith(".torrent", ignoreCase = true)) return TORRENT
            val lower = fileName.lowercase()
            val mime = mimeType?.lowercase().orEmpty()
            return when {
                mime.startsWith("video/") || lower.endsWithAny(".mp4", ".mkv", ".webm", ".avi", ".mov", ".m3u8", ".ts", ".flv") -> VIDEO
                mime.startsWith("audio/") || lower.endsWithAny(".mp3", ".m4a", ".flac", ".wav", ".ogg", ".aac", ".opus") -> MUSIC
                lower.endsWithAny(".zip", ".rar", ".7z", ".tar", ".gz", ".xz", ".iso") -> ARCHIVE
                lower.endsWith(".apk") || lower.endsWith(".xapk") || mime.contains("android.package") -> APK
                mime.startsWith("application/pdf") || mime.startsWith("text/") ||
                    lower.endsWithAny(".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx", ".txt", ".epub", ".csv") -> DOCS
                else -> OTHER
            }
        }

        private fun String.endsWithAny(vararg suffixes: String): Boolean = suffixes.any { endsWith(it) }
    }
}

enum class ChunkStatus {
    IDLE,
    ACTIVE,
    DONE,
    ERROR
}

data class ChunkState(
    val index: Int,
    val startByte: Long,
    val endByte: Long,
    val downloadedByte: Long = 0L,
    val status: ChunkStatus = ChunkStatus.IDLE,
    val speedBps: Long = 0L
) {
    val totalLength: Long get() = if (endByte >= startByte) (endByte - startByte + 1L) else 0L
    val currentOffset: Long get() = startByte + downloadedByte
    val remainingBytes: Long get() = (totalLength - downloadedByte).coerceAtLeast(0L)
    val progressFraction: Float
        get() = if (totalLength > 0L) (downloadedByte.toFloat() / totalLength.toFloat()).coerceIn(0f, 1f) else 0f
}

data class TorrentFileEntry(
    val path: String,
    val sizeBytes: Long,
    val selected: Boolean = true
)

data class DownloadTask(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val refererUrl: String? = null,
    val pageUrl: String? = null,
    val fileName: String,
    val localPath: String,
    val exportedUri: String? = null,
    val mimeType: String? = null,
    val category: DownloadCategory = DownloadCategory.infer(fileName, mimeType),
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBps: Long = 0L,
    val etaSeconds: Long = -1L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val threads: Int = 16,
    val activeWorkers: Int = 0,
    val speedLimitKbps: Int = 0,
    val supportsRange: Boolean = false,
    val eTag: String? = null,
    val isHls: Boolean = false,
    val hlsTotalSegments: Int = 0,
    val hlsDoneSegments: Int = 0,
    val isTorrent: Boolean = false,
    val isVault: Boolean = false,
    val wifiOnly: Boolean = false,
    val retryCount: Int = 0,
    val errorCode: Int = 0,
    val errorMessage: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val chunks: List<ChunkState> = emptyList(),
    val speedHistoryBps: List<Long> = emptyList(),
    val isEncryptedAtRest: Boolean = false,
    val scheduledAtMillis: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val infoHashHex: String? = null,
    val torrentFiles: List<TorrentFileEntry> = emptyList(),
    val torrentTrackers: List<String> = emptyList(),
    val torrentPeers: Int = 0,
    val torrentSeeds: Int = 0,
    val torrentPiecesDone: Int = 0,
    val torrentPiecesTotal: Int = 0,
    val expectedChecksum: String? = null,
    val checksumAlgorithm: String = "SHA-256",
    val checksumVerifiedHex: String? = null,
    val checksumMatch: Boolean? = null,
    val saveSubfolder: String = "Downloads"
) {
    val progressFraction: Float
        get() = when {
            status == DownloadStatus.COMPLETED -> 1f
            isHls && hlsTotalSegments > 0 -> (hlsDoneSegments.toFloat() / hlsTotalSegments.toFloat()).coerceIn(0f, 1f)
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val isExpiredAuthError: Boolean
        get() = status == DownloadStatus.FAILED && errorCode in listOf(401, 403, 410, 422)
}

enum class DownloadSort(val label: String) {
    NEWEST("Newest"),
    NAME("Name"),
    SIZE("Size"),
    SPEED("Speed")
}

data class StorageStats(
    val freeBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val voltUsedBytes: Long = 0L
)

data class BatchEnqueueResult(
    val added: Int,
    val skippedDuplicates: Int,
    val skippedInvalid: Int
)

data class BrowserBookmark(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

enum class MediaKind(val badge: String) {
    VIDEO("VIDEO"),
    HLS("HLS"),
    AUDIO("AUDIO"),
    ARCHIVE("ARCHIVE"),
    APK("APK"),
    DOCUMENT("DOC"),
    IMAGE("IMAGE"),
    FILE("FILE")
}

data class HlsVariant(
    val url: String,
    val resolution: String,
    val bandwidthKbps: Int
)

data class SniffedMedia(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val fileName: String,
    val mimeType: String?,
    val sizeBytes: Long = -1L,
    val pageTitle: String = "",
    val pageUrl: String = "",
    val headers: Map<String, String> = emptyMap(),
    val kind: MediaKind = MediaKind.FILE,
    val detectedAt: Long = System.currentTimeMillis()
)

enum class SearchEngine(
    val label: String,
    val badge: String,
    val searchUrlTemplate: String,
    val suggestUrlTemplate: String?,
    val homeUrl: String
) {
    GOOGLE(
        label = "Google",
        badge = "G",
        searchUrlTemplate = "https://www.google.com/search?q=%s",
        suggestUrlTemplate = "https://suggestqueries.google.com/complete/search?client=firefox&q=%s",
        homeUrl = "https://www.google.com"
    ),
    BRAVE(
        label = "Brave",
        badge = "BR",
        searchUrlTemplate = "https://search.brave.com/search?q=%s",
        suggestUrlTemplate = "https://search.brave.com/api/suggest?q=%s",
        homeUrl = "https://search.brave.com"
    ),
    DUCKDUCKGO(
        label = "DuckDuckGo",
        badge = "D",
        searchUrlTemplate = "https://duckduckgo.com/?q=%s",
        suggestUrlTemplate = "https://duckduckgo.com/ac/?q=%s&type=list",
        homeUrl = "https://duckduckgo.com"
    ),
    BING(
        label = "Bing",
        badge = "B",
        searchUrlTemplate = "https://www.bing.com/search?q=%s",
        suggestUrlTemplate = "https://api.bing.com/osjson.aspx?query=%s",
        homeUrl = "https://www.bing.com"
    ),
    YOUTUBE(
        label = "YouTube",
        badge = "YT",
        searchUrlTemplate = "https://www.youtube.com/results?search_query=%s",
        suggestUrlTemplate = "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q=%s",
        homeUrl = "https://www.youtube.com"
    ),
    WIKIPEDIA(
        label = "Wikipedia",
        badge = "W",
        searchUrlTemplate = "https://en.wikipedia.org/w/index.php?search=%s",
        suggestUrlTemplate = "https://en.wikipedia.org/w/api.php?action=opensearch&search=%s",
        homeUrl = "https://en.wikipedia.org"
    ),
    GITHUB(
        label = "GitHub",
        badge = "GH",
        searchUrlTemplate = "https://github.com/search?q=%s",
        suggestUrlTemplate = null,
        homeUrl = "https://github.com"
    ),
    STARTPAGE(
        label = "Startpage",
        badge = "SP",
        searchUrlTemplate = "https://www.startpage.com/do/dsearch?query=%s",
        suggestUrlTemplate = null,
        homeUrl = "https://www.startpage.com"
    );

    fun buildSearchUrl(query: String): String {
        val encoded = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        return searchUrlTemplate.replace("%s", encoded)
    }

    fun buildSuggestUrl(query: String): String? {
        val tpl = suggestUrlTemplate ?: return null
        val encoded = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        return tpl.replace("%s", encoded)
    }

    companion object {
        fun fromKey(key: String?): SearchEngine =
            entries.firstOrNull { it.name.equals(key?.trim(), ignoreCase = true) } ?: GOOGLE
    }
}

enum class AdBlockLevel(val label: String, val summary: String) {
    OFF("Off", "Allow all ads and trackers"),
    STANDARD("Standard", "Blocks major ad networks, trackers & popunders"),
    AGGRESSIVE("Aggressive", "Strict filter: blocks third-party ad scripts, link shorteners & overlays");

    companion object {
        fun fromKey(key: String?): AdBlockLevel =
            entries.firstOrNull { it.name.equals(key?.trim(), ignoreCase = true) } ?: STANDARD
    }
}

enum class PopupBlockMode(val label: String, val summary: String) {
    SMART("Smart (Ask on tap)", "Auto-blocks ad popups; asks Allow once / Always for movie & download links"),
    STRICT("Strict Block", "Blocks all popups unless domain is explicitly allowed"),
    ALLOW_ALL("Allow All", "Permits user-initiated popups in new tabs");

    companion object {
        fun fromKey(key: String?): PopupBlockMode =
            entries.firstOrNull { it.name.equals(key?.trim(), ignoreCase = true) } ?: SMART
    }
}

enum class DohMode(val label: String, val summary: String) {
    OFF("Off (ISP DNS)", "Uses system / carrier DNS resolver"),
    INCREASED("Auto DoH", "Encrypted DNS over HTTPS with automatic system fallback"),
    MAX("Max Strict DoH", "Strictly uses DNS over HTTPS to bypass ISP DNS blocks");

    companion object {
        fun fromKey(key: String?): DohMode =
            entries.firstOrNull { it.name.equals(key?.trim(), ignoreCase = true) } ?: INCREASED
    }
}

enum class DohProvider(
    val label: String,
    val endpointUrl: String,
    val bootstrapIps: List<String>,
    val summary: String
) {
    CLOUDFLARE(
        label = "Cloudflare (1.1.1.1)",
        endpointUrl = "https://cloudflare-dns.com/dns-query",
        bootstrapIps = listOf("1.1.1.1", "1.0.0.1"),
        summary = "Fast privacy-first DNS • bypasses ISP blocks"
    ),
    GOOGLE(
        label = "Google (8.8.8.8)",
        endpointUrl = "https://dns.google/dns-query",
        bootstrapIps = listOf("8.8.8.8", "8.8.4.4"),
        summary = "High-availability global DNS"
    ),
    QUAD9(
        label = "Quad9 (9.9.9.9)",
        endpointUrl = "https://dns.quad9.net/dns-query",
        bootstrapIps = listOf("9.9.9.9", "149.112.112.112"),
        summary = "Security-focused malware-blocking DNS"
    ),
    ADGUARD(
        label = "AdGuard DNS",
        endpointUrl = "https://dns.adguard-dns.com/dns-query",
        bootstrapIps = listOf("94.140.14.14", "94.140.15.15"),
        summary = "DNS-level ad, tracker & analytics blocker"
    ),
    CONTROLD(
        label = "ControlD Uncensored",
        endpointUrl = "https://freedns.controld.com/p0",
        bootstrapIps = listOf("76.76.2.0", "76.76.10.0"),
        summary = "Uncensored non-filtering resolver"
    ),
    CUSTOM(
        label = "Custom DoH",
        endpointUrl = "",
        bootstrapIps = emptyList(),
        summary = "User-specified RFC 8484 HTTPS resolver URL"
    );

    companion object {
        fun fromKey(key: String?): DohProvider =
            entries.firstOrNull { it.name.equals(key?.trim(), ignoreCase = true) } ?: CLOUDFLARE
    }
}

enum class HttpsMode(val label: String, val summary: String) {
    SMART("HTTPS-First", "Tries HTTPS first; falls back to HTTP when a site requires it"),
    STRICT("HTTPS-Only", "Upgrades and blocks non-HTTPS connections (except localhost)"),
    OFF("Allow HTTP & HTTPS", "Connects using link protocol as-is");

    companion object {
        fun fromKey(key: String?): HttpsMode =
            entries.firstOrNull { it.name.equals(key?.trim(), ignoreCase = true) } ?: SMART
    }
}

enum class CookieBlockMode(val label: String, val summary: String) {
    BLOCK_THIRD_PARTY("Block 3rd-party", "Standard Brave & Firefox cross-site cookie isolation"),
    BLOCK_ALL("Block all", "Blocks every site cookie; may break logins"),
    ALLOW_ALL("Allow all", "Permits first-party and third-party cookies");

    companion object {
        fun fromKey(key: String?): CookieBlockMode =
            entries.firstOrNull { it.name.equals(key?.trim(), ignoreCase = true) } ?: BLOCK_THIRD_PARTY
    }
}

data class BrowserHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

data class PendingPopupRequest(
    val id: String = UUID.randomUUID().toString(),
    val sourceHost: String,
    val targetUrl: String
)

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = "about:voltdm",
    val title: String = "Speed Dial",
    val isIncognito: Boolean = false,
    val isDesktopUa: Boolean = false,
    val readerModeEnabled: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val blockedAdsCount: Int = 0,
    val blockedPopupsCount: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val navigationSerial: Long = 0L,
    val errorMessage: String? = null
)

data class GrabbedLink(
    val url: String,
    val fileName: String,
    val kind: MediaKind,
    val selected: Boolean = true
)

data class TorrentPreview(
    val name: String,
    val infoHashHex: String,
    val totalBytes: Long,
    val files: List<TorrentFileEntry>,
    val trackers: List<String>,
    val webSeeds: List<String>,
    val magnetUri: String
)

data class AppSettings(
    val defaultThreads: Int = 16,
    val maxTurboThreads: Int = 32,
    val maxConcurrentDownloads: Int = 3,
    val globalSpeedLimitKbps: Int = 0,
    val wifiOnlyDefault: Boolean = false,
    val smartAutoRetry: Boolean = true,
    val adBlockEnabled: Boolean = true,
    val adBlockLevel: String = AdBlockLevel.STANDARD.name,
    val popupBlockEnabled: Boolean = true,
    val popupBlockMode: String = PopupBlockMode.SMART.name,
    val dohMode: String = DohMode.INCREASED.name,
    val dohProvider: String = DohProvider.CLOUDFLARE.name,
    val customDohUrl: String = "",
    val httpsMode: String = HttpsMode.SMART.name,
    val adBlockAllowedHosts: Set<String> = emptySet(),
    val popupAllowedHosts: Set<String> = emptySet(),
    val fingerprintProtectionEnabled: Boolean = true,
    val blockScriptsEnabled: Boolean = false,
    val cookieBlockMode: String = CookieBlockMode.BLOCK_THIRD_PARTY.name,
    val cookieConsentBlockEnabled: Boolean = true,
    val blockAutoplayEnabled: Boolean = false,
    val scriptBlockedHosts: Set<String> = emptySet(),
    val customAdBlockHosts: Set<String> = emptySet(),
    val clipboardMonitorEnabled: Boolean = true,
    val darkWebCssEnabled: Boolean = false,
    val scheduleEnabled: Boolean = false,
    val scheduleStartMinute: Int = 23 * 60,
    val scheduleEndMinute: Int = 6 * 60,
    val strictSchedulePauseOutsideWindow: Boolean = false,
    val hasVaultPin: Boolean = false,
    val vaultAutoLockOnBackground: Boolean = true,
    val useLightTheme: Boolean = false,
    val themeMode: String = "DARK",
    val accentOption: String = "SIGNAL_ORANGE",
    val bufferSizeKb: Int = 64,
    val autoRetryCount: Int = 3,
    val roamingPauseEnabled: Boolean = true,
    val proxyEnabled: Boolean = false,
    val proxyType: String = "HTTP",
    val proxyHost: String = "",
    val proxyPort: Int = 8080,
    val defaultSavePath: String = "Downloads/VoltDM",
    val browserIntentHandlerEnabled: Boolean = true,
    val defaultSearchEngine: String = SearchEngine.GOOGLE.name,
    val searchSuggestionsEnabled: Boolean = true
)
