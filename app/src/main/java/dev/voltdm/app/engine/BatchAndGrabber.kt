package dev.voltdm.app.engine

import dev.voltdm.app.model.GrabbedLink
import dev.voltdm.app.model.MediaKind
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI

object BatchAndGrabber {

    /**
     * Expands 1DM-style wildcard patterns such as:
     * - https://cdn.example.com/ep-[001..024].mp4
     * - https://cdn.example.com/img_[1..10:2].jpg
     * - https://cdn.example.com/part-[a..d].zip
     */
    fun expandPattern(pattern: String, maxUrls: Int = 500): List<String> {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return emptyList()

        val numRegex = Regex("\\[(\\d+)\\.\\.(\\d+)(?::(\\d+))?\\]")
        val numMatch = numRegex.find(trimmed)
        if (numMatch != null) {
            val startStr = numMatch.groupValues[1]
            val endStr = numMatch.groupValues[2]
            val step = (numMatch.groupValues[3].toIntOrNull() ?: 1).coerceAtLeast(1)
            val start = startStr.toIntOrNull() ?: return listOf(trimmed)
            val end = endStr.toIntOrNull() ?: return listOf(trimmed)
            val padWidth = if (startStr.startsWith("0") && startStr.length > 1) startStr.length else 0

            val out = mutableListOf<String>()
            val range = if (start <= end) (start..end step step) else (start downTo end step step)
            for (v in range) {
                val formatted = if (padWidth > 0) v.toString().padStart(padWidth, '0') else v.toString()
                out.add(trimmed.replaceRange(numMatch.range, formatted))
                if (out.size >= maxUrls) break
            }
            return out
        }

        val alphaRegex = Regex("\\[([a-zA-Z])\\.\\.([a-zA-Z])\\]")
        val alphaMatch = alphaRegex.find(trimmed)
        if (alphaMatch != null) {
            val c1 = alphaMatch.groupValues[1][0]
            val c2 = alphaMatch.groupValues[2][0]
            val out = mutableListOf<String>()
            val chars = if (c1 <= c2) (c1..c2) else (c1 downTo c2)
            for (ch in chars) {
                out.add(trimmed.replaceRange(alphaMatch.range, ch.toString()))
                if (out.size >= maxUrls) break
            }
            return out
        }

        return extractLinksFromText(trimmed).take(maxUrls)
    }

    fun extractLinksFromText(text: String): List<String> {
        val urlRegex = Regex("""(https?://[^\s<>"'()]+|magnet:\?xt=urn:btih:[^\s<>"']+)""", RegexOption.IGNORE_CASE)
        return urlRegex.findAll(text)
            .map { it.value.trimEnd('.', ',', ';', ')') }
            .distinct()
            .toList()
    }

    fun grabLinksFromPage(client: OkHttpClient, pageUrl: String): List<GrabbedLink> {
        val req = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", SegmentedDownloadEngine.DEFAULT_UA)
            .get()
            .build()
        val html = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw HttpDownloadException(resp.code, "HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        return extractMediaFromHtml(pageUrl, html)
    }

    fun extractMediaFromHtml(baseUrl: String, html: String): List<GrabbedLink> {
        val rawUrls = LinkedHashSet<String>()
        val attrRegex = Regex("""(?:href|src|data-src|poster)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        for (m in attrRegex.findAll(html)) {
            val candidate = m.groupValues[1].trim()
            if (candidate.isEmpty() || candidate.startsWith("javascript:", true) || candidate.startsWith("data:", true) || candidate.startsWith("#")) continue
            runCatching { URI(baseUrl).resolve(candidate).toString() }.getOrNull()?.let { resolved ->
                if (resolved.startsWith("http://", true) || resolved.startsWith("https://", true) || resolved.startsWith("magnet:", true)) {
                    rawUrls.add(resolved)
                }
            }
        }

        val inlineMediaRegex = Regex("""https?://[^\s"'<>\\]+\.(?:mp4|mkv|webm|m3u8|mpd|mp3|m4a|flac|zip|rar|7z|pdf|apk|torrent)(?:\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE)
        for (m in inlineMediaRegex.findAll(html)) {
            rawUrls.add(m.value)
        }

        return rawUrls.mapNotNull { url ->
            val kind = classifyUrlKind(url)
            val cleanName = url.substringBefore('#').substringBefore('?').substringAfterLast('/').ifBlank { "resource" }
            val ext = cleanName.substringAfterLast('.', "").lowercase()
            val interesting = kind != MediaKind.FILE || ext in setOf("iso", "exe", "dmg", "deb", "epub", "csv", "json", "torrent")
            if (!interesting) null else GrabbedLink(url = url, fileName = cleanName, kind = kind, selected = kind != MediaKind.IMAGE)
        }.distinctBy { it.url }
    }

    fun classifyUrlKind(url: String, mime: String? = null): MediaKind {
        val path = url.substringBefore('#').substringBefore('?').lowercase()
        val m = mime?.lowercase().orEmpty()
        return when {
            path.endsWith(".m3u8") || m.contains("mpegurl") -> MediaKind.HLS
            path.endsWith(".mp4") || path.endsWith(".mkv") || path.endsWith(".webm") || path.endsWith(".mov") || path.endsWith(".avi") || m.startsWith("video/") -> MediaKind.VIDEO
            path.endsWith(".mp3") || path.endsWith(".m4a") || path.endsWith(".flac") || path.endsWith(".aac") || path.endsWith(".ogg") || m.startsWith("audio/") -> MediaKind.AUDIO
            path.endsWith(".zip") || path.endsWith(".rar") || path.endsWith(".7z") || path.endsWith(".tar") || path.endsWith(".gz") -> MediaKind.ARCHIVE
            path.endsWith(".apk") || path.endsWith(".xapk") || m.contains("android.package") -> MediaKind.APK
            path.endsWith(".pdf") || path.endsWith(".epub") || path.endsWith(".docx") || path.endsWith(".xlsx") || m.contains("pdf") -> MediaKind.DOCUMENT
            path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png") || path.endsWith(".webp") || m.startsWith("image/") -> MediaKind.IMAGE
            else -> MediaKind.FILE
        }
    }
}
