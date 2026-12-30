package dev.voltdm.app.engine

import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import dev.voltdm.app.model.DohMode
import dev.voltdm.app.model.DohProvider
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * RFC 8484 DNS-over-HTTPS resolver with official provider Bootstrap IPs
 * (bypasses ISP DNS blocking completely) + Thread-safe TTL cache + Localhost
 * CONNECT/HTTP proxy server for Android WebView via androidx.webkit.ProxyController.
 */
object VoltDohResolver : Dns {

    private data class CacheEntry(val addresses: List<InetAddress>, val expiresAtMs: Long)

    @Volatile var mode: DohMode = DohMode.INCREASED
    @Volatile var provider: DohProvider = DohProvider.CLOUDFLARE
    @Volatile var customUrl: String = ""

    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val ipv4Literal = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

    private val bootstrapDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val hostLower = hostname.lowercase()
            val matched = DohProvider.entries.firstOrNull { p ->
                p.endpointUrl.isNotBlank() && runCatching { URI(p.endpointUrl).host?.lowercase() }.getOrNull() == hostLower
            }
            if (matched != null && matched.bootstrapIps.isNotEmpty()) {
                return matched.bootstrapIps.map { InetAddress.getByName(it) }
            }
            return Dns.SYSTEM.lookup(hostname)
        }
    }

    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(bootstrapDns)
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    fun configure(nextMode: DohMode, nextProvider: DohProvider, nextCustomUrl: String) {
        val changed = mode != nextMode || provider != nextProvider || customUrl != nextCustomUrl
        mode = nextMode
        provider = nextProvider
        customUrl = nextCustomUrl.trim()
        if (changed) cache.clear()
    }

    fun effectiveEndpoint(): String {
        val candidate = if (provider == DohProvider.CUSTOM) customUrl else provider.endpointUrl
        return candidate.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: DohProvider.CLOUDFLARE.endpointUrl
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val clean = hostname.trim().lowercase()
        if (clean.isEmpty()) throw UnknownHostException("Empty host")
        if (clean == "localhost" || clean == "127.0.0.1" || clean == "10.0.2.2" ||
            ipv4Literal.matches(clean) || clean.contains(':')
        ) {
            return listOf(InetAddress.getByName(clean))
        }

        if (mode == DohMode.OFF) {
            return Dns.SYSTEM.lookup(clean)
        }

        val now = System.currentTimeMillis()
        cache[clean]?.let { entry ->
            if (entry.expiresAtMs > now && entry.addresses.isNotEmpty()) {
                return entry.addresses
            }
        }

        val endpoint = effectiveEndpoint()
        val resolved = runCatching { queryDohWire(dohClient, endpoint, clean, qType = 1) }
            .getOrNull()
            .orEmpty()
            .ifEmpty {
                runCatching { queryDohWire(dohClient, endpoint, clean, qType = 28) }
                    .getOrNull()
                    .orEmpty()
            }

        if (resolved.isNotEmpty()) {
            cache[clean] = CacheEntry(resolved, now + 120_000L)
            return resolved
        }

        if (mode == DohMode.INCREASED) {
            val sys = runCatching { Dns.SYSTEM.lookup(clean) }.getOrNull().orEmpty()
            if (sys.isNotEmpty()) return sys
        }

        throw UnknownHostException("DoH failed to resolve $clean via $endpoint")
    }

    fun queryDohWire(client: OkHttpClient, endpoint: String, hostname: String, qType: Int = 1): List<InetAddress> {
        val wireQuery = buildDnsQuery(hostname, qType)
        val req = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/dns-message")
            .post(wireQuery.toRequestBody("application/dns-message".toMediaType()))
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return emptyList()
            val body = res.body?.bytes() ?: return emptyList()
            return parseDnsResponse(body)
        }
    }

    fun buildDnsQuery(hostname: String, qType: Int = 1): ByteArray {
        val out = ByteArrayOutputStream(64)
        // Header (12 bytes): ID=0x1337, Flags=0x0100 (RD=1), QDCOUNT=1
        out.write(0x13); out.write(0x37)
        out.write(0x01); out.write(0x00)
        out.write(0x00); out.write(0x01)
        out.write(0x00); out.write(0x00)
        out.write(0x00); out.write(0x00)
        out.write(0x00); out.write(0x00)

        hostname.trimEnd('.').split('.').filter { it.isNotEmpty() }.forEach { label ->
            val bytes = label.toByteArray(Charsets.US_ASCII)
            out.write(bytes.size.coerceAtMost(63))
            out.write(bytes, 0, bytes.size.coerceAtMost(63))
        }
        out.write(0x00) // Root terminator
        out.write((qType ushr 8) and 0xFF); out.write(qType and 0xFF) // QTYPE (1=A, 28=AAAA)
        out.write(0x00); out.write(0x01) // QCLASS = IN
        return out.toByteArray()
    }

    fun parseDnsResponse(packet: ByteArray): List<InetAddress> {
        if (packet.size < 12) return emptyList()
        val rcode = packet[3].toInt() and 0x0F
        if (rcode != 0) return emptyList()
        val qdCount = ((packet[4].toInt() and 0xFF) shl 8) or (packet[5].toInt() and 0xFF)
        val anCount = ((packet[6].toInt() and 0xFF) shl 8) or (packet[7].toInt() and 0xFF)

        var pos = 12
        fun skipName(startPos: Int): Int {
            var p = startPos
            var jumps = 0
            while (p < packet.size && jumps < 16) {
                val len = packet[p].toInt() and 0xFF
                if (len == 0) return p + 1
                if ((len and 0xC0) == 0xC0) return p + 2
                p += 1 + len
                jumps++
            }
            return packet.size
        }

        repeat(qdCount) {
            pos = skipName(pos)
            pos += 4 // QTYPE + QCLASS
            if (pos > packet.size) return emptyList()
        }

        val out = ArrayList<InetAddress>(anCount.coerceAtMost(8))
        repeat(anCount) {
            if (pos >= packet.size) return@repeat
            pos = skipName(pos)
            if (pos + 10 > packet.size) return@repeat
            val type = ((packet[pos].toInt() and 0xFF) shl 8) or (packet[pos + 1].toInt() and 0xFF)
            val rdLength = ((packet[pos + 8].toInt() and 0xFF) shl 8) or (packet[pos + 9].toInt() and 0xFF)
            pos += 10
            if (pos + rdLength > packet.size) return@repeat
            if ((type == 1 && rdLength == 4) || (type == 28 && rdLength == 16)) {
                val addrBytes = packet.copyOfRange(pos, pos + rdLength)
                runCatching { InetAddress.getByAddress(addrBytes) }.getOrNull()?.let { out.add(it) }
            }
            pos += rdLength
        }
        return out
    }
}

/**
 * Local loopback HTTP/CONNECT proxy bound strictly to 127.0.0.1.
 * Routes Chromium WebView TCP connections through VoltDohResolver without
 * breaking end-to-end TLS or POST/WebSocket/HTTP2 flows.
 */
object VoltDohProxyServer {
    private val running = AtomicBoolean(false)
    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var acceptThread: Thread? = null
    private val pool: ExecutorService = Executors.newCachedThreadPool()

    @Volatile var localPort: Int = -1
        private set

    fun ensureStarted(): Int {
        if (running.get() && localPort > 0) return localPort
        synchronized(this) {
            if (running.get() && localPort > 0) return localPort
            val ss = ServerSocket(0, 64, InetAddress.getByName("127.0.0.1"))
            serverSocket = ss
            localPort = ss.localPort
            running.set(true)
            acceptThread = Thread({
                while (running.get()) {
                    val client = runCatching { ss.accept() }.getOrNull() ?: break
                    pool.execute { handleClient(client) }
                }
            }, "VoltDohProxyAccept").apply {
                isDaemon = true
                start()
            }
            return localPort
        }
    }

    fun applyWebViewProxy(mode: DohMode) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) return
        val executor = Executor { it.run() }
        if (mode == DohMode.OFF) {
            runCatching { ProxyController.getInstance().clearProxyOverride(executor) {} }
            return
        }
        val port = ensureStarted()
        val config = ProxyConfig.Builder()
            .addProxyRule("127.0.0.1:$port")
            .addBypassRule("localhost")
            .addBypassRule("127.0.0.1")
            .addBypassRule("10.0.2.2")
            .build()
        runCatching { ProxyController.getInstance().setProxyOverride(config, executor) {} }
    }

    fun stop() {
        running.set(false)
        localPort = -1
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread = null
    }

    private fun handleClient(client: Socket) {
        client.use { c ->
            c.soTimeout = 30_000
            val cin = BufferedInputStream(c.getInputStream())
            val cout = c.getOutputStream()

            val headerLines = readHeaderBlock(cin) ?: return
            if (headerLines.isEmpty()) return
            val requestLine = headerLines.first()
            val parts = requestLine.split(' ')
            if (parts.size < 3) return
            val method = parts[0].uppercase()
            val target = parts[1]
            val version = parts[2]

            if (method == "CONNECT") {
                val (host, port) = parseHostPort(target, 443) ?: return
                val upstream = connectViaDoh(host, port)
                if (upstream == null) {
                    runCatching {
                        cout.write("HTTP/1.1 502 Bad Gateway\r\nConnection: close\r\n\r\n".toByteArray())
                        cout.flush()
                    }
                    return
                }
                upstream.use { up ->
                    cout.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                    cout.flush()
                    relayBidirectional(cin, cout, up.getInputStream(), up.getOutputStream())
                }
            } else {
                val uri = runCatching { URI(target) }.getOrNull() ?: return
                val host = uri.host ?: return
                val port = if (uri.port > 0) uri.port else 80
                val pathAndQuery = buildString {
                    append(uri.rawPath.takeUnless { it.isNullOrEmpty() } ?: "/")
                    if (!uri.rawQuery.isNullOrEmpty()) append("?").append(uri.rawQuery)
                }
                val upstream = connectViaDoh(host, port)
                if (upstream == null) {
                    runCatching {
                        cout.write("HTTP/1.1 502 Bad Gateway\r\nConnection: close\r\n\r\n".toByteArray())
                        cout.flush()
                    }
                    return
                }
                upstream.use { up ->
                    val upOut = up.getOutputStream()
                    val sb = StringBuilder()
                    sb.append("$method $pathAndQuery $version\r\n")
                    for (i in 1 until headerLines.size) {
                        val h = headerLines[i]
                        if (!h.startsWith("Proxy-Connection:", true)) {
                            sb.append(h).append("\r\n")
                        }
                    }
                    sb.append("\r\n")
                    upOut.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
                    upOut.flush()
                    relayBidirectional(cin, cout, up.getInputStream(), upOut)
                }
            }
        }
    }

    private fun connectViaDoh(host: String, port: Int): Socket? {
        val addrs = runCatching { VoltDohResolver.lookup(host) }.getOrNull() ?: return null
        for (addr in addrs) {
            val s = Socket()
            val ok = runCatching {
                s.connect(InetSocketAddress(addr, port), 10_000)
                s.soTimeout = 60_000
                true
            }.getOrDefault(false)
            if (ok) return s
            runCatching { s.close() }
        }
        return null
    }

    private fun parseHostPort(authority: String, defaultPort: Int): Pair<String, Int>? {
        val trimmed = authority.trim()
        if (trimmed.isEmpty()) return null
        val idx = trimmed.lastIndexOf(':')
        return if (idx > 0 && idx < trimmed.lastIndex) {
            val host = trimmed.substring(0, idx).removeSurrounding("[", "]")
            val port = trimmed.substring(idx + 1).toIntOrNull() ?: defaultPort
            host to port
        } else {
            trimmed to defaultPort
        }
    }

    private fun readHeaderBlock(input: InputStream): List<String>? {
        val lines = ArrayList<String>(16)
        val lineBuf = ByteArrayOutputStream(256)
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) return if (lines.isEmpty()) null else lines
            if (b == '\n'.code) {
                val raw = lineBuf.toByteArray()
                val str = String(raw, Charsets.ISO_8859_1).trimEnd('\r')
                lineBuf.reset()
                if (str.isEmpty()) return lines
                lines.add(str)
                if (lines.size > 128) return lines
            } else if (b != '\r'.code || prev != '\r'.code) {
                lineBuf.write(b)
                if (lineBuf.size() > 8192) throw EOFException("Header line too long")
            }
            prev = b
        }
    }

    private fun relayBidirectional(
        clientIn: InputStream,
        clientOut: OutputStream,
        upstreamIn: InputStream,
        upstreamOut: OutputStream
    ) {
        val t1 = pool.submit {
            runCatching {
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = clientIn.read(buf)
                    if (n <= 0) break
                    upstreamOut.write(buf, 0, n)
                    upstreamOut.flush()
                }
            }
            runCatching { upstreamOut.close() }
        }
        runCatching {
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = upstreamIn.read(buf)
                if (n <= 0) break
                clientOut.write(buf, 0, n)
                clientOut.flush()
            }
        }
        runCatching { clientOut.close() }
        runCatching { t1.get(1, TimeUnit.SECONDS) }
    }
}
