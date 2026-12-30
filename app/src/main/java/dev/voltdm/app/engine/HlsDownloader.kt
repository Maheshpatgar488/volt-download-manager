package dev.voltdm.app.engine

import dev.voltdm.app.model.HlsVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URI
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class HlsSegment(
    val index: Int,
    val url: String,
    val keyUrl: String? = null,
    val ivBytes: ByteArray? = null
)

data class ParsedPlaylist(
    val isMaster: Boolean,
    val variants: List<HlsVariant> = emptyList(),
    val initSegmentUrl: String? = null,
    val segments: List<HlsSegment> = emptyList()
)

/**
 * High-speed concurrent HLS (.m3u8) playlist parser & segment downloader.
 * Supports master playlist variant resolution, AES-128 encrypted segments, and
 * up to 32 parallel segment connections.
 */
class HlsDownloader(
    private val client: OkHttpClient,
    private val globalLimiter: SpeedLimiter
) {
    companion object {
        fun resolveUri(baseUrl: String, relative: String): String {
            if (relative.startsWith("http://", true) || relative.startsWith("https://", true)) return relative
            return runCatching { URI(baseUrl).resolve(relative).toString() }.getOrElse { relative }
        }

        fun parseM3u8(playlistUrl: String, content: String): ParsedPlaylist {
            val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
                val variants = mutableListOf<HlsVariant>()
                var i = 0
                while (i < lines.size) {
                    val line = lines[i]
                    if (line.startsWith("#EXT-X-STREAM-INF")) {
                        val bw = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.get(1)?.toIntOrNull()?.div(1000) ?: 0
                        val res = Regex("RESOLUTION=([0-9xX]+)").find(line)?.groupValues?.get(1) ?: "${bw}k"
                        var j = i + 1
                        while (j < lines.size && lines[j].startsWith("#")) j++
                        if (j < lines.size) {
                            variants.add(HlsVariant(resolveUri(playlistUrl, lines[j]), res, bw))
                        }
                        i = j + 1
                    } else {
                        i++
                    }
                }
                return ParsedPlaylist(
                    isMaster = true,
                    variants = variants.sortedByDescending { it.bandwidthKbps }
                )
            }

            var initUrl: String? = null
            var activeKeyUrl: String? = null
            var activeIv: ByteArray? = null
            val segments = mutableListOf<HlsSegment>()
            var segIndex = 0
            var expectUri = false

            for (line in lines) {
                when {
                    line.startsWith("#EXT-X-MAP:") -> {
                        val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                        if (uri != null) initUrl = resolveUri(playlistUrl, uri)
                    }
                    line.startsWith("#EXT-X-KEY:") -> {
                        val method = Regex("METHOD=([^,]+)").find(line)?.groupValues?.get(1)?.trim()
                        if (method.equals("AES-128", ignoreCase = true)) {
                            val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                            activeKeyUrl = uri?.let { resolveUri(playlistUrl, it) }
                            val ivHex = Regex("IV=0[xX]([0-9a-fA-F]+)").find(line)?.groupValues?.get(1)
                            activeIv = ivHex?.let { parseHexIv(it) }
                        } else if (method.equals("NONE", ignoreCase = true)) {
                            activeKeyUrl = null
                            activeIv = null
                        } else if (!method.isNullOrBlank()) {
                            throw HttpDownloadException(415, "DRM-protected HLS stream ($method) is not supported")
                        }
                    }
                    line.startsWith("#EXTINF:") -> expectUri = true
                    !line.startsWith("#") && expectUri -> {
                        val iv = activeIv ?: sequenceIv(segIndex)
                        segments.add(HlsSegment(segIndex, resolveUri(playlistUrl, line), activeKeyUrl, iv))
                        segIndex++
                        expectUri = false
                    }
                }
            }

            return ParsedPlaylist(isMaster = false, initSegmentUrl = initUrl, segments = segments)
        }

        private fun parseHexIv(hex: String): ByteArray {
            val padded = hex.padStart(32, '0').takeLast(32)
            return ByteArray(16) { i -> padded.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        }

        private fun sequenceIv(seq: Int): ByteArray = ByteArray(16).apply {
            this[12] = ((seq ushr 24) and 0xFF).toByte()
            this[13] = ((seq ushr 16) and 0xFF).toByte()
            this[14] = ((seq ushr 8) and 0xFF).toByte()
            this[15] = (seq and 0xFF).toByte()
        }
    }

    fun inspectVariants(playlistUrl: String, headers: Map<String, String>): List<HlsVariant> {
        val text = fetchText(playlistUrl, headers)
        val parsed = parseM3u8(playlistUrl, text)
        return parsed.variants
    }

    suspend fun download(
        playlistUrl: String,
        targetFile: File,
        headers: Map<String, String>,
        threads: Int,
        taskLimiter: SpeedLimiter,
        onProgress: (doneSegments: Int, totalSegments: Int, downloadedBytes: Long, speedBps: Long) -> Unit
    ) = coroutineScope {
        targetFile.parentFile?.mkdirs()
        val tempDir = File(targetFile.parentFile, ".hls_${targetFile.name.hashCode()}_${System.currentTimeMillis()}")
        tempDir.mkdirs()

        try {
            var activeUrl = playlistUrl
            var parsed = parseM3u8(activeUrl, fetchText(activeUrl, headers))
            if (parsed.isMaster && parsed.variants.isNotEmpty()) {
                activeUrl = parsed.variants.first().url
                parsed = parseM3u8(activeUrl, fetchText(activeUrl, headers))
            }

            val segments = parsed.segments
            if (segments.isEmpty()) throw IllegalStateException("Playlist contains 0 media segments")

            val keyCache = HashMap<String, ByteArray>()
            segments.mapNotNull { it.keyUrl }.distinct().forEach { kUrl ->
                keyCache[kUrl] = fetchBytes(kUrl, headers)
            }

            val initFile = parsed.initSegmentUrl?.let { initUrl ->
                File(tempDir, "init.mp4").also { f -> f.writeBytes(fetchBytes(initUrl, headers)) }
            }

            val totalSegments = segments.size
            val doneCount = AtomicInteger(0)
            val totalBytes = AtomicLong(0L)
            val lastTick = AtomicLong(System.currentTimeMillis())
            val lastWindowBytes = AtomicLong(0L)
            val sem = Semaphore(threads.coerceIn(1, 32))

            val deferred = segments.map { seg ->
                async(Dispatchers.IO) {
                    sem.withPermit {
                        val outFile = File(tempDir, "seg_%06d.part".format(seg.index))
                        var raw = fetchBytes(seg.url, headers)
                        if (seg.keyUrl != null) {
                            val keyBytes = keyCache.getValue(seg.keyUrl)
                            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                            cipher.init(
                                Cipher.DECRYPT_MODE,
                                SecretKeySpec(keyBytes, "AES"),
                                IvParameterSpec(seg.ivBytes ?: sequenceIv(seg.index))
                            )
                            raw = cipher.doFinal(raw)
                        }
                        taskLimiter.consume(raw.size)
                        globalLimiter.consume(raw.size)
                        outFile.writeBytes(raw)

                        val bytesNow = totalBytes.addAndGet(raw.size.toLong())
                        val doneNow = doneCount.incrementAndGet()
                        lastWindowBytes.addAndGet(raw.size.toLong())
                        val now = System.currentTimeMillis()
                        val prev = lastTick.get()
                        if (now - prev >= 220L && lastTick.compareAndSet(prev, now)) {
                            val win = lastWindowBytes.getAndSet(0L)
                            val speed = (win * 1000L) / (now - prev).coerceAtLeast(1L)
                            onProgress(doneNow, totalSegments, bytesNow, speed)
                        }
                        outFile
                    }
                }
            }

            val partFiles = deferred.awaitAll()
            targetFile.outputStream().buffered().use { out ->
                initFile?.inputStream()?.use { it.copyTo(out) }
                for (part in partFiles) {
                    part.inputStream().use { it.copyTo(out) }
                }
            }
            onProgress(totalSegments, totalSegments, totalBytes.get(), 0L)
        } finally {
            runCatching { tempDir.deleteRecursively() }
        }
    }

    private fun fetchText(url: String, headers: Map<String, String>): String =
        String(fetchBytes(url, headers), Charsets.UTF_8)

    private fun fetchBytes(url: String, headers: Map<String, String>): ByteArray {
        val builder = Request.Builder().url(url)
        var hasUa = false
        for ((k, v) in headers) {
            if (k.equals("User-Agent", ignoreCase = true)) hasUa = true
            builder.header(k, v)
        }
        if (!hasUa) builder.header("User-Agent", SegmentedDownloadEngine.DEFAULT_UA)
        client.newCall(builder.get().build()).execute().use { resp ->
            if (!resp.isSuccessful) throw HttpDownloadException(resp.code, "HLS HTTP ${resp.code}")
            return resp.body?.bytes() ?: ByteArray(0)
        }
    }
}
