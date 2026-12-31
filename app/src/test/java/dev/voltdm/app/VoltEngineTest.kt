package dev.voltdm.app

import dev.voltdm.app.engine.AdBlockEngine
import dev.voltdm.app.engine.BatchAndGrabber
import dev.voltdm.app.engine.HlsDownloader
import dev.voltdm.app.engine.SegmentedDownloadEngine
import dev.voltdm.app.engine.SpeedLimiter
import dev.voltdm.app.engine.TorrentParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class VoltEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun segmented32ThreadDownloadMatchesExactPayload() = runBlocking {
        // 9 MB synthetic binary payload -> splits across 32 threads (> 256 KB/chunk)
        val totalSize = 9 * 1024 * 1024
        val payload = ByteArray(totalSize) { i -> ((i * 31 + 7) and 0xFF).toByte() }
        val rangeCalls = AtomicInteger(0)

        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "HEAD") {
                    return MockResponse()
                        .setResponseCode(200)
                        .addHeader("Accept-Ranges", "bytes")
                        .addHeader("Content-Length", totalSize.toString())
                        .addHeader("Content-Type", "application/octet-stream")
                }
                val rangeHeader = request.getHeader("Range") ?: return MockResponse().setResponseCode(400)
                rangeCalls.incrementAndGet()
                val match = Regex("bytes=(\\d+)-(\\d*)").find(rangeHeader)!!
                val start = match.groupValues[1].toInt()
                val end = match.groupValues[2].toIntOrNull() ?: (totalSize - 1)
                val slice = payload.copyOfRange(start, end + 1)
                val buf = Buffer().write(slice)
                return MockResponse()
                    .setResponseCode(206)
                    .addHeader("Content-Range", "bytes $start-$end/$totalSize")
                    .addHeader("Content-Length", slice.size.toString())
                    .setBody(buf)
            }
        }
        server.start()

        try {
            val engine = SegmentedDownloadEngine()
            val targetUrl = server.url("/turbo_archive.zip").toString()
            val probe = engine.probe(targetUrl)
            assertTrue(probe.supportsRange)
            assertEquals(totalSize.toLong(), probe.totalBytes)
            assertEquals("turbo_archive.zip", probe.fileName)

            val outFile = File(tempFolder.root, "turbo_archive.zip")
            engine.download(
                url = probe.finalUrl,
                targetFile = outFile,
                headers = emptyMap(),
                requestedThreads = 32,
                supportsRange = probe.supportsRange,
                totalBytes = probe.totalBytes
            ) { _, _, _, _ -> }

            assertTrue("Expected multi-range requests (>=16), saw ${rangeCalls.get()}", rangeCalls.get() >= 16)
            assertArrayEquals(payload, outFile.readBytes())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun hlsMasterAndMediaDownloadConcatenatesSegmentsInOrder() = runBlocking {
        val seg0 = "SEG0_AAA".toByteArray()
        val seg1 = "SEG1_BBB".toByteArray()
        val seg2 = "SEG2_CCC".toByteArray()

        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/master.m3u8" -> MockResponse().setBody(
                        """
                        #EXTM3U
                        #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
                        low.m3u8
                        #EXT-X-STREAM-INF:BANDWIDTH=3200000,RESOLUTION=1920x1080
                        high.m3u8
                        """.trimIndent()
                    )
                    "/high.m3u8" -> MockResponse().setBody(
                        """
                        #EXTM3U
                        #EXT-X-TARGETDURATION:4
                        #EXTINF:4.0,
                        s0.ts
                        #EXTINF:4.0,
                        s1.ts
                        #EXTINF:4.0,
                        s2.ts
                        #EXT-X-ENDLIST
                        """.trimIndent()
                    )
                    "/s0.ts" -> MockResponse().setBody(Buffer().write(seg0))
                    "/s1.ts" -> MockResponse().setBody(Buffer().write(seg1))
                    "/s2.ts" -> MockResponse().setBody(Buffer().write(seg2))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()

        try {
            val engine = SegmentedDownloadEngine()
            val hls = HlsDownloader(engine.client, SpeedLimiter(0))
            val variants = hls.inspectVariants(server.url("/master.m3u8").toString(), emptyMap())
            assertEquals(2, variants.size)
            assertEquals("1920x1080", variants.first().resolution)

            val outFile = File(tempFolder.root, "stream.ts")
            hls.download(
                playlistUrl = server.url("/master.m3u8").toString(),
                targetFile = outFile,
                headers = emptyMap(),
                threads = 8,
                taskLimiter = SpeedLimiter(0)
            ) { _, _, _, _ -> }

            assertArrayEquals(seg0 + seg1 + seg2, outFile.readBytes())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun batchPatternAndHtmlGrabberExtractMediaCleanly() {
        val urls = BatchAndGrabber.expandPattern("https://cdn.site/ep-[001..004].mp4")
        assertEquals(
            listOf(
                "https://cdn.site/ep-001.mp4",
                "https://cdn.site/ep-002.mp4",
                "https://cdn.site/ep-003.mp4",
                "https://cdn.site/ep-004.mp4"
            ),
            urls
        )

        val alpha = BatchAndGrabber.expandPattern("https://cdn.site/part-[a..c].zip")
        assertEquals(3, alpha.size)

        val html = """
            <html><body>
              <video src="/media/clip.mp4"></video>
              <a href="https://files.example.org/pack.zip">Download Pack</a>
              <a href="javascript:void(0)">Ignore</a>
            </body></html>
        """.trimIndent()
        val grabbed = BatchAndGrabber.extractMediaFromHtml("https://example.org/watch/1", html)
        assertEquals(2, grabbed.size)
        assertTrue(grabbed.any { it.url == "https://example.org/media/clip.mp4" })
        assertTrue(grabbed.any { it.url == "https://files.example.org/pack.zip" })
    }

    @Test
    fun torrentBencodeAndMagnetParserWorks() {
        val infoBytes = "d6:lengthi1048576e4:name10:ubuntu.iso12:piece lengthi262144e6:pieces20:12345678901234567890e"
        val ann = "https://tracker.org/announce"
        val ws = "https://mirror.org/ubuntu.iso"
        val torrent = ("d8:announce${ann.length}:$ann" + "4:info" + infoBytes + "8:url-list${ws.length}:$ws" + "e").toByteArray()

        val parsed = TorrentParser.parseTorrentBytes(torrent)
        assertEquals("ubuntu.iso", parsed.name)
        assertEquals(1048576L, parsed.totalBytes)
        assertEquals(40, parsed.infoHashHex.length)
        assertEquals(listOf("https://tracker.org/announce"), parsed.trackers)
        assertEquals(listOf("https://mirror.org/ubuntu.iso"), parsed.webSeeds)

        val magnet = TorrentParser.parseMagnet("magnet:?xt=urn:btih:abcdef0123456789&dn=Fedora+ISO&tr=https%3A%2F%2Ftr.org%2Fann")
        assertNotNull(magnet)
        assertEquals("Fedora ISO", magnet!!.name)
        assertEquals("abcdef0123456789", magnet.infoHashHex)
    }

    @Test
    fun adBlockAndMediaSnifferClassifyCorrectly() {
        assertTrue(AdBlockEngine.isAdOrTracker("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"))
        assertFalse(AdBlockEngine.isAdOrTracker("https://cdn.vimeo.com/video/1080p.mp4"))

        val sniffed = AdBlockEngine.detectSniffedMedia(
            url = "https://stream.cdn.net/hls/master.m3u8?token=abc",
            mimeType = "application/vnd.apple.mpegurl",
            contentLength = -1L,
            pageUrl = "https://watch.site/123",
            pageTitle = "Sample Stream",
            headers = mapOf("Referer" to "https://watch.site/123")
        )
        assertNotNull(sniffed)
        assertEquals("master.m3u8", sniffed!!.fileName)
    }

    @Test
    fun vaultCryptoSealsAndUnsealsPayloadAndRejectsTampering() {
        val kg = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }
        val key = kg.generateKey()

        val plain = File(tempFolder.root, "private_note.bin")
        val original = ByteArray(128 * 1024) { i -> ((i * 17 + 3) and 0xFF).toByte() }
        plain.writeBytes(original)

        assertTrue(dev.voltdm.app.engine.VaultCrypto.sealInPlace(plain, key))
        assertTrue(dev.voltdm.app.engine.VaultCrypto.isEncryptedFile(plain))
        assertFalse(plain.readBytes().contentEquals(original))

        val restored = File(tempFolder.root, "restored.bin")
        dev.voltdm.app.engine.VaultCrypto.unsealToFile(plain, restored, key)
        assertArrayEquals(original, restored.readBytes())

        // Corrupt last byte (GCM auth tag) -> must throw AEADBadTagException
        val corrupted = plain.readBytes()
        corrupted[corrupted.lastIndex] = (corrupted[corrupted.lastIndex].toInt() xor 0xFF).toByte()
        plain.writeBytes(corrupted)
        var failedOnTamper = false
        try {
            dev.voltdm.app.engine.VaultCrypto.unsealToFile(plain, File(tempFolder.root, "bad.bin"), key)
        } catch (_: Throwable) {
            failedOnTamper = true
        }
        assertTrue("Expected AEAD authentication failure on tampered vault ciphertext", failedOnTamper)
    }

    @Test
    fun hlsDownloaderRejectsUnsupportedDrmSampleAes() {
        val drmPlaylist = """
            #EXTM3U
            #EXT-X-TARGETDURATION:6
            #EXT-X-KEY:METHOD=SAMPLE-AES,URI="skd://fairplay.key"
            #EXTINF:6.0,
            seg0.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        var thrown: dev.voltdm.app.engine.HttpDownloadException? = null
        try {
            HlsDownloader.parseM3u8("https://cdn.example.org/drm.m3u8", drmPlaylist)
        } catch (e: dev.voltdm.app.engine.HttpDownloadException) {
            thrown = e
        }
        assertNotNull(thrown)
        assertEquals(415, thrown!!.code)
    }

    @Test
    fun resumePartialSegmentedChunksWritesRemainingBytesOnly() = runBlocking {
        val totalSize = 1024 * 1024 // 1 MB
        val payload = ByteArray(totalSize) { i -> ((i * 13 + 5) and 0xFF).toByte() }
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val range = request.getHeader("Range") ?: return MockResponse().setResponseCode(400)
                val m = Regex("bytes=(\\d+)-(\\d*)").find(range)!!
                val start = m.groupValues[1].toInt()
                val end = m.groupValues[2].toInt()
                val slice = payload.copyOfRange(start, end + 1)
                return MockResponse()
                    .setResponseCode(206)
                    .addHeader("Content-Range", "bytes $start-$end/$totalSize")
                    .setBody(Buffer().write(slice))
            }
        }
        server.start()
        try {
            val outFile = File(tempFolder.root, "resume_pack.bin")
            val partFile = File(tempFolder.root, "resume_pack.bin.vpart")
            val initialChunks = SegmentedDownloadEngine.computeInitialChunks(totalSize.toLong(), 2)
            // Pre-populate first chunk as DONE inside .vpart
            val firstLen = initialChunks[0].totalLength.toInt()
            partFile.writeBytes(payload.copyOfRange(0, firstLen) + ByteArray(totalSize - firstLen))
            val seed = listOf(
                initialChunks[0].copy(downloadedByte = initialChunks[0].totalLength, status = dev.voltdm.app.model.ChunkStatus.DONE),
                initialChunks[1]
            )
            SegmentedDownloadEngine().download(
                url = server.url("/resume_pack.bin").toString(),
                targetFile = outFile,
                headers = emptyMap(),
                requestedThreads = 2,
                supportsRange = true,
                totalBytes = totalSize.toLong(),
                initialChunks = seed
            ) { _, _, _, _ -> }

            assertArrayEquals(payload, outFile.readBytes())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun firefoxSearchEngineResolvesUrlsQueriesAndIntentFallbacks() {
        val search = dev.voltdm.app.engine.SearchSuggestionEngine
        val google = dev.voltdm.app.model.SearchEngine.GOOGLE
        val ddg = dev.voltdm.app.model.SearchEngine.DUCKDUCKGO
        val yt = dev.voltdm.app.model.SearchEngine.YOUTUBE

        assertTrue(search.looksLikeUrl("google.com"))
        assertTrue(search.looksLikeUrl("http://localhost:8080/test"))
        assertTrue(search.looksLikeUrl("192.168.1.1/admin"))
        assertFalse(search.looksLikeUrl("how to download ubuntu.iso"))
        assertFalse(search.looksLikeUrl("best android browsers"))

        assertEquals(
            "https://www.google.com/search?q=kotlin+compose",
            search.resolveInput("kotlin compose", google)
        )
        assertEquals(
            "https://duckduckgo.com/?q=kotlin+compose",
            search.resolveInput("kotlin compose", ddg)
        )
        assertEquals(
            "https://www.youtube.com/results?search_query=jetpack+compose",
            search.resolveInput("jetpack compose", yt)
        )
        assertEquals("https://example.org/file.zip", search.resolveInput("http://example.org/file.zip", google))
        assertEquals("http://localhost:3000/home", search.resolveInput("http://localhost:3000/home", google))

        val fallback = search.extractIntentFallbackUrl(
            "intent://example.com/item#Intent;scheme=https;package=com.example;S.browser_fallback_url=https%3A%2F%2Fexample.com%2Fitem;end"
        )
        assertEquals("https://example.com/item", fallback)
    }

    @Test
    fun openSearchSuggestionParserDecodesStandardJsonAndHandlesErrors() = runBlocking {
        val sampleJson = """["voltdm",["voltdm android","voltdm download manager","voltdm android","voltdm github"]]"""
        val parsed = dev.voltdm.app.engine.SearchSuggestionEngine.parseOpenSearchJson(sampleJson)
        assertEquals(listOf("voltdm android", "voltdm download manager", "voltdm github"), parsed)
        assertTrue(dev.voltdm.app.engine.SearchSuggestionEngine.parseOpenSearchJson("invalid-html").isEmpty())
    }

    @Test
    fun adBlockTiersStandardVsAggressiveAndSiteWhitelistWork() {
        val popUrl = "https://cdn.hilltopads.net/pop.js"
        val stdAd = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"
        val mediaUrl = "https://cdn.example.org/movie_1080p.mp4"

        // OFF allows everything
        assertFalse(AdBlockEngine.isAdOrTracker(stdAd, null, dev.voltdm.app.model.AdBlockLevel.OFF))
        // STANDARD blocks standard ad domains, ignores aggressive-only shorteners without ad paths
        assertTrue(AdBlockEngine.isAdOrTracker(stdAd, "https://news.example.com", dev.voltdm.app.model.AdBlockLevel.STANDARD))
        assertFalse(AdBlockEngine.isAdOrTracker("https://gplinks.co/xyz", "https://movies.example.com", dev.voltdm.app.model.AdBlockLevel.STANDARD))
        // AGGRESSIVE blocks both aggressive domains & paths
        assertTrue(AdBlockEngine.isAdOrTracker(popUrl, "https://movies.example.com", dev.voltdm.app.model.AdBlockLevel.AGGRESSIVE))
        assertTrue(AdBlockEngine.isAdOrTracker("https://gplinks.co/xyz", "https://movies.example.com", dev.voltdm.app.model.AdBlockLevel.AGGRESSIVE))
        // Whitelisting a host disables blocking on that site while protecting real media detection
        assertFalse(
            AdBlockEngine.isAdOrTracker(
                popUrl,
                "https://trusted.example.com/watch",
                dev.voltdm.app.model.AdBlockLevel.AGGRESSIVE,
                allowedHosts = setOf("trusted.example.com")
            )
        )
        assertFalse(AdBlockEngine.isKnownAdPopupUrl(mediaUrl))
        assertTrue(AdBlockEngine.isKnownAdPopupUrl(popUrl))
    }

    @Test
    fun dohWireFormatQueryAndResponseParsesCleanly() {
        val query = dev.voltdm.app.engine.VoltDohResolver.buildDnsQuery("example.com", qType = 1)
        assertTrue(query.size > 12)
        // QDCOUNT = 1
        assertEquals(1, ((query[4].toInt() and 0xFF) shl 8) or (query[5].toInt() and 0xFF))

        // Build synthetic DNS response echoing question + A record (93.184.216.34)
        val out = java.io.ByteArrayOutputStream()
        out.write(query.copyOfRange(0, 12).also {
            it[2] = 0x81.toByte(); it[3] = 0x80.toByte() // QR=1, NOERROR
            it[6] = 0x00; it[7] = 0x01 // ANCOUNT=1
        })
        out.write(query.copyOfRange(12, query.size))
        // Answer RR with compression pointer 0xC00C, TYPE=A (1), CLASS=IN (1), TTL=60, RDLEN=4, 93.184.216.34
        out.write(byteArrayOf(
            0xC0.toByte(), 0x0C,
            0x00, 0x01,
            0x00, 0x01,
            0x00, 0x00, 0x00, 0x3C,
            0x00, 0x04,
            93, 184.toByte(), 216.toByte(), 34
        ))
        val parsed = dev.voltdm.app.engine.VoltDohResolver.parseDnsResponse(out.toByteArray())
        assertEquals(1, parsed.size)
        assertEquals("93.184.216.34", parsed.first().hostAddress)
    }

    @Test
    fun dohLocalConnectProxyTunnelRelaysLoopbackTraffic() {
        val echoServer = java.net.ServerSocket(0, 4, java.net.InetAddress.getByName("127.0.0.1"))
        val echoThread = Thread {
            echoServer.accept().use { s ->
                val line = s.getInputStream().bufferedReader().readLine()
                s.getOutputStream().write("ECHO:$line\n".toByteArray())
                s.getOutputStream().flush()
            }
        }.apply { isDaemon = true; start() }

        val proxyPort = dev.voltdm.app.engine.VoltDohProxyServer.ensureStarted()
        try {
            java.net.Socket("127.0.0.1", proxyPort).use { client ->
                client.soTimeout = 5000
                val out = client.getOutputStream()
                val reader = client.getInputStream().bufferedReader()
                out.write("CONNECT 127.0.0.1:${echoServer.localPort} HTTP/1.1\r\nHost: 127.0.0.1:${echoServer.localPort}\r\n\r\n".toByteArray())
                out.flush()
                val statusLine = reader.readLine()
                assertTrue("Expected 200 Connection Established, got $statusLine", statusLine.contains("200"))
                while (reader.readLine().isNotEmpty()) { /* consume headers */ }
                out.write("VOLT_DOH_OK\n".toByteArray())
                out.flush()
                assertEquals("ECHO:VOLT_DOH_OK", reader.readLine())
            }
        } finally {
            runCatching { echoServer.close() }
            echoThread.join(1000)
        }
    }

    @Test
    fun moviePopupFilterBlocksAdNetworksButAllowsDownloadHostsAndSniffsQueryStreams() {
        assertTrue(AdBlockEngine.isKnownAdPopupUrl("https://www.effectivegatecpm.com/xyz?zoneid=42"))
        assertTrue(AdBlockEngine.isKnownAdPopupUrl("https://highperformanceformat.com/afu.php"))
        assertFalse(AdBlockEngine.isKnownAdPopupUrl("https://hubcloud.dad/drive/abc123"))
        assertFalse(AdBlockEngine.isKnownAdPopupUrl("https://pixeldrain.com/u/moviefile"))
        assertTrue(AdBlockEngine.isKnownDownloadHost("https://gdflix.dad/file/9911"))
        assertTrue(AdBlockEngine.isSameOrSubdomain("https://hdhub4u.tv/movie", "https://cdn.hdhub4u.tv/dl"))

        val videoFromQuery = AdBlockEngine.detectSniffedMedia(
            url = "https://cdn.example.org/videoplayback?id=99&mime=video%2Fmp4",
            mimeType = "*/*",
            contentLength = -1L,
            pageUrl = "https://movies.example.org/watch",
            pageTitle = "Watch Movie",
            headers = emptyMap()
        )
        assertNotNull(videoFromQuery)
        assertEquals(dev.voltdm.app.model.MediaKind.VIDEO, videoFromQuery!!.kind)

        val hlsFromQuery = AdBlockEngine.detectSniffedMedia(
            url = "https://stream.example.org/master.m3u8?token=abc",
            mimeType = "*/*",
            contentLength = -1L,
            pageUrl = "https://movies.example.org/watch",
            pageTitle = "Watch Movie",
            headers = emptyMap()
        )
        assertNotNull(hlsFromQuery)
        assertEquals(dev.voltdm.app.model.MediaKind.HLS, hlsFromQuery!!.kind)
    }

    @Test
    fun probeFallsBackToPlainGetWhenHeadAndRangeZeroAreRejected() {
        val payload = ByteArray(4096) { 0x41 }
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "HEAD") return MockResponse().setResponseCode(405)
                if (request.getHeader("Range") != null) return MockResponse().setResponseCode(416)
                return MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Disposition", "attachment; filename=\"Inception_1080p.mkv\"")
                    .addHeader("Content-Type", "video/x-matroska")
                    .addHeader("Content-Length", payload.size.toString())
                    .setBody(Buffer().write(payload))
            }
        }
        server.start()
        try {
            val res = SegmentedDownloadEngine().probe(server.url("/d/token987").toString())
            assertEquals("Inception_1080p.mkv", res.fileName)
            assertEquals(payload.size.toLong(), res.totalBytes)
            assertFalse(res.supportsRange)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun htmlChallengeIsRejectedWith422InsteadOfSavingFakeMovie() {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "text/html; charset=utf-8")
                    .setBody("<!DOCTYPE html><html><body>Cloudflare verification required</body></html>")
            }
        }
        server.start()
        try {
            var code = 0
            try {
                SegmentedDownloadEngine().probe(server.url("/movie_1080p.mkv").toString())
            } catch (e: dev.voltdm.app.engine.HttpDownloadException) {
                code = e.code
            }
            assertEquals(422, code)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun metaRefreshAndDriveHtmlWrappersUnwrapToRealPayload() = runBlocking {
        val engine = SegmentedDownloadEngine()
        val gdriveHtml = """
            <html><body>
            <form id="download-form" action="https://drive.usercontent.google.com/download" method="get">
              <input type="hidden" name="id" value="FILE_123">
              <input type="hidden" name="export" value="download">
              <input type="hidden" name="confirm" value="t">
            </form></body></html>
        """.trimIndent()
        val extracted = engine.extractDirectUrlFromHtml("https://drive.google.com/uc?id=FILE_123", gdriveHtml)
        assertEquals(
            "https://drive.usercontent.google.com/download?id=FILE_123&export=download&confirm=t",
            extracted
        )

        val realBytes = ByteArray(8192) { 0x5A }
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/step1" -> MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Type", "text/html")
                        .setBody("""<html><head><meta http-equiv="refresh" content="0;url=/real_movie.mkv"></head></html>""")
                    "/real_movie.mkv" -> MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Type", "video/x-matroska")
                        .addHeader("Content-Disposition", "attachment; filename=\"real_movie.mkv\"")
                        .addHeader("Content-Length", realBytes.size.toString())
                        .setBody(Buffer().write(realBytes))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        try {
            val outFile = File(tempFolder.root, "real_movie.mkv")
            engine.download(
                url = server.url("/step1").toString(),
                targetFile = outFile,
                headers = emptyMap(),
                requestedThreads = 4,
                supportsRange = false,
                totalBytes = -1L
            ) { _, _, _, _ -> }
            assertArrayEquals(realBytes, outFile.readBytes())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun braveSearchAndCustomBlocklistAndCookiePolicyWork() {
        val searchUrl = dev.voltdm.app.engine.SearchSuggestionEngine.resolveInput("inception 1080p", dev.voltdm.app.model.SearchEngine.BRAVE)
        assertTrue(searchUrl.startsWith("https://search.brave.com/search?q="))

        val customHosts = setOf("WWW.PopAds.NET", "tracker.bad-site.org")
        assertTrue(
            AdBlockEngine.isAdOrTracker(
                url = "https://sub.popads.net/afu.js",
                pageUrl = "https://movies.example.com",
                level = dev.voltdm.app.model.AdBlockLevel.STANDARD,
                allowedHosts = emptySet(),
                customHosts = customHosts
            )
        )
        assertFalse(
            AdBlockEngine.isAdOrTracker(
                url = "https://cdn.example.com/movie.mp4",
                pageUrl = "https://movies.example.com",
                level = dev.voltdm.app.model.AdBlockLevel.STANDARD,
                allowedHosts = emptySet(),
                customHosts = customHosts
            )
        )
        assertEquals(
            dev.voltdm.app.model.CookieBlockMode.BLOCK_ALL,
            dev.voltdm.app.model.CookieBlockMode.fromKey("BLOCK_ALL")
        )
        assertTrue(AdBlockEngine.readerModeJs(dark = true).contains("voltdm-reader-root"))
    }
}
