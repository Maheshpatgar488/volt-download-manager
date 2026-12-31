package dev.voltdm.app.engine

import dev.voltdm.app.model.ChunkState
import dev.voltdm.app.model.ChunkStatus
import dev.voltdm.app.model.DownloadCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.RandomAccessFile
import java.net.URI
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min

data class ProbeResult(
    val finalUrl: String,
    val fileName: String,
    val totalBytes: Long,
    val supportsRange: Boolean,
    val mimeType: String?,
    val eTag: String?,
    val isHls: Boolean,
    val category: DownloadCategory
)

class HttpDownloadException(
    val code: Int,
    override val message: String
) : Exception(message)

/**
 * Clean-room high-speed segmented downloader supporting up to 32 concurrent HTTP/HTTPS
 * connections, lock-free positional writes via FileChannel, dynamic chunk work-stealing
 * on trailing slow segments, and adaptive backoff on rate-limited CDNs.
 */
class SegmentedDownloadEngine(
    val client: OkHttpClient = createTurboClient(),
    private val globalLimiter: SpeedLimiter = SpeedLimiter(0)
) {
    companion object {
        const val MIN_SPLIT_BYTES = 256L * 1024L
        const val MIN_STEAL_REMAINING = 512L * 1024L
        const val DEFAULT_BUFFER_SIZE = 64 * 1024
        const val DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun createTurboClient(): OkHttpClient {
            val dispatcher = Dispatcher().apply {
                maxRequests = 128
                maxRequestsPerHost = 64
            }
            val cookieStore = ConcurrentHashMap<String, List<Cookie>>()
            val memoryCookieJar = object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                    if (cookies.isEmpty()) return
                    val merged = LinkedHashMap<String, Cookie>()
                    cookieStore[url.host]?.forEach { merged[it.name] = it }
                    cookies.forEach { merged[it.name] = it }
                    cookieStore[url.host] = merged.values.toList()
                }

                override fun loadForRequest(url: HttpUrl): List<Cookie> {
                    val now = System.currentTimeMillis()
                    return cookieStore[url.host]?.filter { it.expiresAt >= now } ?: emptyList()
                }
            }
            return OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .dns(VoltDohResolver)
                .cookieJar(memoryCookieJar)
                .connectionPool(ConnectionPool(48, 2, TimeUnit.MINUTES))
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
        }

        fun computeInitialChunks(
            totalBytes: Long,
            requestedThreads: Int,
            minChunkBytes: Long = MIN_SPLIT_BYTES
        ): List<ChunkState> {
            if (totalBytes <= 0L) {
                return listOf(ChunkState(index = 0, startByte = 0L, endByte = -1L))
            }
            val safeThreads = requestedThreads.coerceIn(1, 32)
            val maxBySize = (totalBytes / minChunkBytes).toInt().coerceAtLeast(1)
            val count = min(safeThreads, maxBySize).coerceAtLeast(1)
            val baseSize = totalBytes / count
            val result = ArrayList<ChunkState>(count)
            var cursor = 0L
            for (i in 0 until count) {
                val end = if (i == count - 1) totalBytes - 1L else (cursor + baseSize - 1L)
                result.add(ChunkState(index = i, startByte = cursor, endByte = end))
                cursor = end + 1L
            }
            return result
        }

        fun inferFileName(url: String, contentDisposition: String?, mimeType: String?): String {
            contentDisposition?.let { cd ->
                // Check RFC 5987 filename*=UTF-8''...
                val starMatch = Regex("filename\\*=([^;]+)", RegexOption.IGNORE_CASE).find(cd)
                if (starMatch != null) {
                    val raw = starMatch.groupValues[1].trim().removeSurrounding("\"")
                    val idx = raw.indexOf("''")
                    val encoded = if (idx >= 0) raw.substring(idx + 2) else raw
                    runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrNull()?.let {
                        val cleaned = sanitizeFileName(it)
                        if (cleaned.isNotBlank()) return cleaned
                    }
                }
                val plainMatch = Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(cd)
                if (plainMatch != null) {
                    val cleaned = sanitizeFileName(plainMatch.groupValues[1])
                    if (cleaned.isNotBlank()) return cleaned
                }
            }

            val pathPart = url.substringBefore('#').substringBefore('?').substringAfterLast('/')
            val decoded = runCatching { URLDecoder.decode(pathPart, "UTF-8") }.getOrElse { pathPart }
            val cleaned = sanitizeFileName(decoded)
            if (cleaned.isNotBlank() && cleaned.contains('.')) return cleaned

            val ext = when {
                mimeType?.contains("mp4") == true -> ".mp4"
                mimeType?.contains("mpegurl") == true -> ".m3u8"
                mimeType?.contains("mpeg") == true || mimeType?.contains("audio/mp3") == true -> ".mp3"
                mimeType?.contains("pdf") == true -> ".pdf"
                mimeType?.contains("zip") == true -> ".zip"
                mimeType?.contains("android.package") == true -> ".apk"
                else -> ".bin"
            }
            val base = cleaned.ifBlank { "download_${System.currentTimeMillis()}" }
            return if (base.contains('.')) base else "$base$ext"
        }

        fun sanitizeFileName(name: String): String =
            name.trim().replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").take(180)
    }

    fun probe(url: String, headers: Map<String, String> = emptyMap()): ProbeResult =
        probeInternal(url, headers, depth = 0)

    private fun probeInternal(url: String, headers: Map<String, String>, depth: Int): ProbeResult {
        val headReq = buildRequest(url, headers).head().build()
        var finalUrl = url
        var total = -1L
        var supportsRange = false
        var mime: String? = null
        var eTag: String? = null
        var cd: String? = null
        var capturedHtmlSnippet: String? = null

        val headOk = runCatching {
            client.newCall(headReq).execute().use { resp ->
                finalUrl = resp.request.url.toString()
                mime = resp.header("Content-Type")?.substringBefore(';')?.trim()
                cd = resp.header("Content-Disposition")
                eTag = resp.header("ETag")
                val acceptRanges = resp.header("Accept-Ranges")
                supportsRange = acceptRanges?.equals("bytes", ignoreCase = true) == true
                total = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                resp.isSuccessful
            }
        }.getOrDefault(false)

        if (!headOk || !supportsRange || total <= 0L || isHtmlContentType(mime)) {
            val rangeReq = buildRequest(finalUrl, headers)
                .addHeader("Range", "bytes=0-0")
                .get()
                .build()
            var rangeSucceeded = false
            runCatching {
                client.newCall(rangeReq).execute().use { resp ->
                    if (resp.isSuccessful || resp.code in listOf(200, 206)) {
                        rangeSucceeded = true
                        finalUrl = resp.request.url.toString()
                        mime = resp.header("Content-Type")?.substringBefore(';')?.trim() ?: mime
                        cd = cd ?: resp.header("Content-Disposition")
                        eTag = eTag ?: resp.header("ETag")

                        val contentRange = resp.header("Content-Range")
                        if (resp.code == 206 && contentRange != null) {
                            supportsRange = true
                            val slashTotal = contentRange.substringAfter('/', "").trim().toLongOrNull()
                            if (slashTotal != null && slashTotal > 0L) {
                                total = slashTotal
                            }
                        } else {
                            val cl = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                            if (cl > 0L) total = cl
                        }
                        if (resp.code == 200 && isHtmlContentType(mime)) {
                            capturedHtmlSnippet = readBoundedText(resp, 256 * 1024)
                        }
                    }
                }
            }
            if (!rangeSucceeded) {
                val plainGetReq = buildRequest(finalUrl, headers).get().build()
                client.newCall(plainGetReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw HttpDownloadException(resp.code, "HTTP ${resp.code}: ${resp.message}")
                    }
                    finalUrl = resp.request.url.toString()
                    mime = resp.header("Content-Type")?.substringBefore(';')?.trim() ?: mime
                    cd = cd ?: resp.header("Content-Disposition")
                    eTag = eTag ?: resp.header("ETag")
                    supportsRange = resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
                    val cl = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    if (cl > 0L) total = cl
                    if (isHtmlContentType(mime)) {
                        capturedHtmlSnippet = readBoundedText(resp, 256 * 1024)
                    }
                }
            }
        }

        val urlPath = finalUrl.substringBefore('#').substringBefore('?')
        val explicitlyWantsHtml = urlPath.endsWith(".html", true) || urlPath.endsWith(".htm", true)
        if (isHtmlContentType(mime) && !explicitlyWantsHtml && cd?.contains(".html", true) != true) {
            val html = capturedHtmlSnippet ?: fetchHtmlSnippet(finalUrl, headers)
            val unwrapped = html?.let { extractDirectUrlFromHtml(finalUrl, it) }
            if (unwrapped != null && unwrapped != finalUrl && depth < 2) {
                return probeInternal(unwrapped, headers, depth + 1)
            }
            throw HttpDownloadException(
                422,
                "Link returned an HTML webpage instead of the media file. Open in Browser to finish verification."
            )
        }

        val fileName = inferFileName(finalUrl, cd, mime)
        val isHls = fileName.endsWith(".m3u8", ignoreCase = true) ||
            urlPath.endsWith(".m3u8", ignoreCase = true) ||
            mime.orEmpty().contains("mpegurl", ignoreCase = true)

        return ProbeResult(
            finalUrl = finalUrl,
            fileName = fileName,
            totalBytes = total,
            supportsRange = supportsRange && total > 0L,
            mimeType = mime,
            eTag = eTag,
            isHls = isHls,
            category = DownloadCategory.infer(fileName, mime)
        )
    }

    private data class MutableChunk(
        val index: Int,
        val startByte: Long,
        var endByte: Long,
        var downloadedByte: Long = 0L,
        var status: ChunkStatus = ChunkStatus.IDLE,
        var speedBps: Long = 0L
    ) {
        val currentOffset: Long get() = startByte + downloadedByte
        val remaining: Long get() = if (endByte >= 0L) (endByte - startByte + 1L - downloadedByte).coerceAtLeast(0L) else Long.MAX_VALUE
        fun toImmutable(): ChunkState = ChunkState(index, startByte, endByte, downloadedByte, status, speedBps)
    }

    suspend fun download(
        url: String,
        targetFile: File,
        headers: Map<String, String>,
        requestedThreads: Int,
        supportsRange: Boolean,
        totalBytes: Long,
        initialChunks: List<ChunkState> = emptyList(),
        taskLimiter: SpeedLimiter = SpeedLimiter(0),
        smartAutoRetry: Boolean = true,
        onProgress: (downloaded: Long, speedBps: Long, activeWorkers: Int, chunks: List<ChunkState>) -> Unit
    ) = coroutineScope {
        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.vpart")

        if (!supportsRange || totalBytes <= 0L) {
            downloadSingleStream(url, tempFile, targetFile, headers, taskLimiter, onProgress)
            return@coroutineScope
        }

        val stateLock = Any()
        val seedChunks = if (initialChunks.isNotEmpty() &&
            initialChunks.sumOf { (it.endByte - it.startByte + 1L).coerceAtLeast(0L) } == totalBytes
        ) {
            initialChunks
        } else {
            computeInitialChunks(totalBytes, requestedThreads)
        }

        val chunks = seedChunks.map {
            MutableChunk(
                index = it.index,
                startByte = it.startByte,
                endByte = it.endByte,
                downloadedByte = it.downloadedByte,
                status = if (it.downloadedByte >= (it.endByte - it.startByte + 1L)) ChunkStatus.DONE else ChunkStatus.IDLE,
                speedBps = 0L
            )
        }.toMutableList()

        val raf = RandomAccessFile(tempFile, "rw")
        try {
            if (raf.length() != totalBytes) {
                raf.setLength(totalBytes)
            }
            val channel = raf.channel
            val totalDownloaded = AtomicLong(chunks.sumOf { it.downloadedByte })
            val activeWorkerCount = AtomicInteger(0)
            val windowBytes = AtomicLong(0L)
            var fatalFailure: Throwable? = null

            val workerCount = requestedThreads.coerceIn(1, 32).coerceAtMost(
                ((totalBytes / MIN_SPLIT_BYTES).toInt().coerceAtLeast(1))
            )

            // Telemetry broadcaster (every 220ms)
            val telemetryJob: Job = launch(Dispatchers.Default) {
                var lastTick = System.currentTimeMillis()
                while (isActive) {
                    delay(220L)
                    val now = System.currentTimeMillis()
                    val dtMs = (now - lastTick).coerceAtLeast(1L)
                    lastTick = now
                    val delta = windowBytes.getAndSet(0L)
                    val speed = (delta * 1000L) / dtMs
                    val snapshot = synchronized(stateLock) { chunks.map { it.toImmutable() } }
                    onProgress(totalDownloaded.get(), speed, activeWorkerCount.get(), snapshot)
                }
            }

            fun claimNextOrSteal(): MutableChunk? = synchronized(stateLock) {
                // 1. Any unfinished IDLE chunk
                val idle = chunks.firstOrNull { it.status == ChunkStatus.IDLE && it.remaining > 0L }
                if (idle != null) {
                    idle.status = ChunkStatus.ACTIVE
                    return@synchronized idle
                }
                // 2. Steal second half of the active chunk with the largest remaining tail
                val donor = chunks
                    .filter { it.status == ChunkStatus.ACTIVE && it.remaining >= MIN_STEAL_REMAINING }
                    .maxByOrNull { it.remaining } ?: return@synchronized null

                val splitRemaining = donor.remaining / 2L
                val newStart = donor.currentOffset + (donor.remaining - splitRemaining)
                val oldEnd = donor.endByte
                donor.endByte = newStart - 1L

                val stolen = MutableChunk(
                    index = chunks.size,
                    startByte = newStart,
                    endByte = oldEnd,
                    downloadedByte = 0L,
                    status = ChunkStatus.ACTIVE,
                    speedBps = 0L
                )
                chunks.add(stolen)
                stolen
            }

            val jobs = (0 until workerCount).map {
                launch(Dispatchers.IO) {
                    activeWorkerCount.incrementAndGet()
                    try {
                        val buf = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (isActive && synchronized(stateLock) { fatalFailure == null }) {
                            val chunk = claimNextOrSteal() ?: break
                            var attempt = 0
                            val maxAttempts = if (smartAutoRetry) 8 else 2

                            while (isActive && chunk.remaining > 0L) {
                                val reqStart = synchronized(stateLock) { chunk.currentOffset }
                                val reqEnd = synchronized(stateLock) { chunk.endByte }
                                if (reqStart > reqEnd) break

                                try {
                                    val req = buildRequest(url, headers)
                                        .addHeader("Range", "bytes=$reqStart-$reqEnd")
                                        .get()
                                        .build()

                                    client.newCall(req).execute().use { resp ->
                                        if (resp.code in listOf(401, 403, 404, 410)) {
                                            throw HttpDownloadException(resp.code, "HTTP ${resp.code}: ${resp.message}")
                                        }
                                        if (resp.code == 429 || resp.code == 503) {
                                            val retryAfterSec = resp.header("Retry-After")?.toLongOrNull()?.coerceIn(1L, 30L) ?: (2L shl attempt.coerceAtMost(3))
                                            delay(retryAfterSec * 1000L)
                                            throw HttpDownloadException(resp.code, "Rate limited (${resp.code})")
                                        }
                                        if (resp.code != 206 && resp.code != 200) {
                                            throw HttpDownloadException(resp.code, "Unexpected HTTP ${resp.code}")
                                        }

                                        val body = resp.body ?: throw HttpDownloadException(500, "Empty response body")
                                        val stream = body.byteStream()
                                        var chunkWindowBytes = 0L
                                        var chunkWindowStart = System.currentTimeMillis()

                                        while (isActive) {
                                            val allowedToRead = synchronized(stateLock) {
                                                chunk.remaining.coerceAtMost(buf.size.toLong()).toInt()
                                            }
                                            if (allowedToRead <= 0) break

                                            val read = stream.read(buf, 0, allowedToRead)
                                            if (read == -1) break
                                            if (read > 0) {
                                                taskLimiter.consume(read)
                                                globalLimiter.consume(read)

                                                val writePos = synchronized(stateLock) {
                                                    val maxLeft = chunk.remaining.toInt().coerceAtMost(read)
                                                    val pos = chunk.currentOffset
                                                    chunk.downloadedByte += maxLeft
                                                    Pair(pos, maxLeft)
                                                }
                                                val (pos, count) = writePos
                                                if (count > 0) {
                                                    val bb = ByteBuffer.wrap(buf, 0, count)
                                                    while (bb.hasRemaining()) {
                                                        channel.write(bb, pos + (count - bb.remaining()))
                                                    }
                                                    totalDownloaded.addAndGet(count.toLong())
                                                    windowBytes.addAndGet(count.toLong())
                                                    chunkWindowBytes += count
                                                }

                                                val now = System.currentTimeMillis()
                                                if (now - chunkWindowStart >= 350L) {
                                                    val rate = (chunkWindowBytes * 1000L) / (now - chunkWindowStart).coerceAtLeast(1L)
                                                    synchronized(stateLock) { chunk.speedBps = rate }
                                                    chunkWindowBytes = 0L
                                                    chunkWindowStart = now
                                                }
                                            }
                                        }
                                    }

                                    synchronized(stateLock) {
                                        if (chunk.remaining <= 0L) {
                                            chunk.status = ChunkStatus.DONE
                                            chunk.speedBps = 0L
                                        }
                                    }
                                    if (synchronized(stateLock) { chunk.remaining <= 0L }) break
                                } catch (ce: CancellationException) {
                                    synchronized(stateLock) {
                                        if (chunk.status == ChunkStatus.ACTIVE) chunk.status = ChunkStatus.IDLE
                                        chunk.speedBps = 0L
                                    }
                                    throw ce
                                } catch (t: Throwable) {
                                    if (t is HttpDownloadException && t.code in listOf(401, 403, 404, 410)) {
                                        synchronized(stateLock) {
                                            chunk.status = ChunkStatus.ERROR
                                            chunk.speedBps = 0L
                                            fatalFailure = t
                                        }
                                        return@launch
                                    }
                                    attempt++
                                    if (attempt >= maxAttempts) {
                                        synchronized(stateLock) {
                                            chunk.status = ChunkStatus.ERROR
                                            chunk.speedBps = 0L
                                            fatalFailure = t
                                        }
                                        return@launch
                                    }
                                    delay((1000L shl attempt.coerceAtMost(3)).coerceAtMost(8000L))
                                }
                            }
                        }
                    } finally {
                        activeWorkerCount.decrementAndGet()
                    }
                }
            }

            jobs.joinAll()
            telemetryJob.cancel()

            fatalFailure?.let { throw it }

            val missing = synchronized(stateLock) { chunks.sumOf { it.remaining } }
            if (missing > 0L) {
                throw IllegalStateException("Transfer incomplete ($missing bytes remaining)")
            }

            channel.force(true)
        } finally {
            runCatching { raf.close() }
        }

        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }

        val finalSnapshot = synchronized(stateLock) { chunks.map { it.toImmutable() } }
        onProgress(totalBytes, 0L, 0, finalSnapshot)
    }

    private suspend fun downloadSingleStream(
        url: String,
        tempFile: File,
        targetFile: File,
        headers: Map<String, String>,
        taskLimiter: SpeedLimiter,
        onProgress: (downloaded: Long, speedBps: Long, activeWorkers: Int, chunks: List<ChunkState>) -> Unit,
        depth: Int = 0
    ) {
        val targetLower = targetFile.name.lowercase()
        val explicitlyHtmlTarget = targetLower.endsWith(".html") || targetLower.endsWith(".htm")
        var retryRedirectUrl: String? = null

        val req = buildRequest(url, headers).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw HttpDownloadException(resp.code, "HTTP ${resp.code}: ${resp.message}")
            }
            val finalUrl = resp.request.url.toString()
            val ct = resp.header("Content-Type")?.substringBefore(';')?.trim()
            if (!explicitlyHtmlTarget && isHtmlContentType(ct)) {
                val html = readBoundedText(resp, 256 * 1024)
                val unwrapped = extractDirectUrlFromHtml(finalUrl, html)
                if (unwrapped != null && unwrapped != finalUrl && depth < 2) {
                    retryRedirectUrl = unwrapped
                } else {
                    throw HttpDownloadException(
                        422,
                        "Server returned an HTML webpage instead of the movie/file. Tap Refresh link to verify in Browser."
                    )
                }
            } else {
                val total = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                val stream = resp.body?.byteStream() ?: throw HttpDownloadException(500, "Empty response body")
                val buf = ByteArray(DEFAULT_BUFFER_SIZE)
                var downloaded = 0L
                var winBytes = 0L
                var winStart = System.currentTimeMillis()
                var checkedMagicBytes = explicitlyHtmlTarget

                tempFile.outputStream().buffered().use { out ->
                    while (true) {
                        val read = stream.read(buf)
                        if (read == -1) break
                        if (!checkedMagicBytes && downloaded == 0L) {
                            checkedMagicBytes = true
                            val headPrefix = String(buf, 0, read.coerceAtMost(256), Charsets.UTF_8).trimStart().lowercase()
                            if (headPrefix.startsWith("<!doctype html") || headPrefix.startsWith("<html")) {
                                val restBytes = runCatching { stream.readBytes() }.getOrElse { ByteArray(0) }
                                val fullSnippet = (String(buf, 0, read, Charsets.UTF_8) +
                                    String(restBytes, 0, restBytes.size.coerceAtMost(256 * 1024), Charsets.UTF_8))
                                val unwrapped = extractDirectUrlFromHtml(finalUrl, fullSnippet)
                                if (unwrapped != null && unwrapped != finalUrl && depth < 2) {
                                    retryRedirectUrl = unwrapped
                                    break
                                }
                                runCatching { tempFile.delete() }
                                throw HttpDownloadException(
                                    422,
                                    "Download link served HTML instead of binary media. Tap Refresh link to verify in Browser."
                                )
                            }
                        }
                        taskLimiter.consume(read)
                        globalLimiter.consume(read)
                        out.write(buf, 0, read)
                        downloaded += read
                        winBytes += read
                        val now = System.currentTimeMillis()
                        if (now - winStart >= 250L) {
                            val speed = (winBytes * 1000L) / (now - winStart).coerceAtLeast(1L)
                            winBytes = 0L
                            winStart = now
                            onProgress(
                                downloaded,
                                speed,
                                1,
                                listOf(ChunkState(0, 0L, (total - 1L).coerceAtLeast(-1L), downloaded, ChunkStatus.ACTIVE, speed))
                            )
                        }
                    }
                }

                if (retryRedirectUrl == null) {
                    if (targetFile.exists()) targetFile.delete()
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }
                    onProgress(
                        downloaded,
                        0L,
                        0,
                        listOf(ChunkState(0, 0L, (downloaded - 1L).coerceAtLeast(0L), downloaded, ChunkStatus.DONE, 0L))
                    )
                }
            }
        }

        val nextUrl = retryRedirectUrl
        if (nextUrl != null) {
            runCatching { tempFile.delete() }
            downloadSingleStream(nextUrl, tempFile, targetFile, headers, taskLimiter, onProgress, depth + 1)
        }
    }

    private fun isHtmlContentType(mime: String?): Boolean {
        val m = mime?.lowercase().orEmpty()
        return m.contains("text/html") || m.contains("application/xhtml")
    }

    private fun readBoundedText(resp: Response, maxBytes: Int): String {
        val stream = resp.body?.byteStream() ?: return ""
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            val n = stream.read(buf, 0, (maxBytes - total).coerceAtMost(buf.size))
            if (n <= 0) break
            out.write(buf, 0, n)
            total += n
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }

    private fun fetchHtmlSnippet(url: String, headers: Map<String, String>): String? {
        return runCatching {
            val req = buildRequest(url, headers).get().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful && isHtmlContentType(resp.header("Content-Type"))) {
                    readBoundedText(resp, 256 * 1024)
                } else null
            }
        }.getOrNull()
    }

    fun extractDirectUrlFromHtml(baseUrl: String, html: String): String? {
        if (html.isBlank()) return null
        // 1. Google Drive virus-scan confirmation form / usercontent link
        if (baseUrl.contains("drive.google.com", true) ||
            baseUrl.contains("drive.usercontent.google.com", true) ||
            html.contains("drive.usercontent.google.com/download", true)
        ) {
            val directMatch = Regex("""https://drive\.usercontent\.google\.com/download\?[^"'\s<>]+""").find(html)
            if (directMatch != null) {
                return directMatch.value.replace("&amp;", "&")
            }
            val formAction = Regex("""<form[^>]*id=["']download-form["'][^>]*action=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)?.replace("&amp;", "&")
            if (formAction != null) {
                val inputPairs = Regex("""<input[^>]*type=["']hidden["'][^>]*>""", RegexOption.IGNORE_CASE)
                    .findAll(html)
                    .mapNotNull { m ->
                        val tag = m.value
                        val name = Regex("""name=["']([^"']+)["']""").find(tag)?.groupValues?.getOrNull(1)
                        val value = Regex("""value=["']([^"']*)["']""").find(tag)?.groupValues?.getOrNull(1)
                        if (name != null && value != null) "$name=${java.net.URLEncoder.encode(value, "UTF-8")}" else null
                    }
                    .toList()
                if (inputPairs.isNotEmpty()) {
                    val sep = if (formAction.contains('?')) '&' else '?'
                    return "$formAction$sep${inputPairs.joinToString("&")}"
                }
            }
            val confirmHref = Regex("""href=["'](/uc\?export=download[^"']+)["']""").find(html)
                ?.groupValues?.getOrNull(1)?.replace("&amp;", "&")
            if (confirmHref != null) {
                return runCatching { URI(baseUrl).resolve(confirmHref).toString() }.getOrNull()
            }
        }

        // 2. HTML <meta http-equiv="refresh" content="0;url=...">
        val metaMatch = Regex(
            """<meta[^>]+http-equiv=["']?refresh["']?[^>]+content=["']?\d+\s*;\s*url=([^"'\s>]+)["']?""",
            RegexOption.IGNORE_CASE
        ).find(html)
        if (metaMatch != null) {
            val target = metaMatch.groupValues[1].trim().replace("&amp;", "&")
            return runCatching { URI(baseUrl).resolve(target).toString() }.getOrNull()
        }
        return null
    }

    private fun buildRequest(url: String, headers: Map<String, String>): Request.Builder {
        val builder = Request.Builder().url(url)
        var hasUa = false
        for ((k, v) in headers) {
            if (k.equals("User-Agent", ignoreCase = true)) hasUa = true
            builder.header(k, v)
        }
        if (!hasUa) {
            builder.header("User-Agent", DEFAULT_UA)
        }
        return builder
    }
}
