package dev.voltdm.app.engine

import dev.voltdm.app.model.SearchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import java.io.IOException
import java.net.URLDecoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Firefox-style Awesomebar query classifier, intent:// fallback parser,
 * and OpenSearch live suggestion client (supports Google, DuckDuckGo, Bing,
 * YouTube, Wikipedia). Disabled automatically in Incognito/Private tabs.
 */
object SearchSuggestionEngine {

    private val ipv4Regex = Regex("""^(\d{1,3}\.){3}\d{1,3}(:\d+)?(/.*)?$""")
    private val hostPortOrDomainRegex = Regex("""^[a-zA-Z0-9-]+(\.[a-zA-Z0-9-]+)+(:\d+)?(/.*)?$""")
    private val localhostRegex = Regex("""^localhost(:\d+)?(/.*)?$""", RegexOption.IGNORE_CASE)

    fun looksLikeUrl(raw: String): Boolean {
        val t = raw.trim()
        if (t.isEmpty() || t.any { it.isWhitespace() }) return false
        if (t.equals("about:voltdm", ignoreCase = true)) return true
        if (t.startsWith("https://", ignoreCase = true) ||
            t.startsWith("http://", ignoreCase = true) ||
            t.startsWith("magnet:", ignoreCase = true)
        ) return true
        if (localhostRegex.matches(t) || ipv4Regex.matches(t)) return true
        if (hostPortOrDomainRegex.matches(t)) {
            val hostPart = t.substringBefore('/').substringBefore(':')
            val tld = hostPart.substringAfterLast('.', "")
            return tld.length in 2..15 && tld.all { it.isLetter() }
        }
        return false
    }

    fun resolveInput(raw: String, engine: SearchEngine): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("about:voltdm", ignoreCase = true)) return "about:voltdm"
        if (trimmed.startsWith("magnet:", ignoreCase = true)) return trimmed
        if (trimmed.startsWith("https://", ignoreCase = true)) return trimmed
        if (trimmed.startsWith("http://", ignoreCase = true)) {
            val host = trimmed.removePrefix("http://").removePrefix("HTTP://").substringBefore('/').substringBefore(':')
            return if (host.equals("localhost", true) || host == "127.0.0.1" || host == "10.0.2.2") {
                trimmed
            } else {
                "https://" + trimmed.substring(7)
            }
        }
        if (looksLikeUrl(trimmed)) return "https://$trimmed"
        return engine.buildSearchUrl(trimmed)
    }

    fun extractIntentFallbackUrl(intentUri: String): String? {
        if (!intentUri.startsWith("intent://", ignoreCase = true)) return null
        val match = Regex("""[;?]S\.browser_fallback_url=([^;]+)""").find(intentUri) ?: return null
        val decoded = runCatching { URLDecoder.decode(match.groupValues[1], "UTF-8") }.getOrNull() ?: return null
        return when {
            decoded.startsWith("https://", true) -> decoded
            decoded.startsWith("http://", true) -> "https://" + decoded.substring(7)
            else -> null
        }
    }

    fun displayHostOrUrl(url: String): String {
        if (url == "about:voltdm") return ""
        return runCatching {
            val uri = java.net.URI(url)
            uri.host?.removePrefix("www.") ?: url
        }.getOrDefault(url)
    }

    fun parseOpenSearchJson(body: String, maxItems: Int = 6): List<String> {
        val trimmed = body.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        return runCatching {
            val root = JSONArray(trimmed)
            val list = root.optJSONArray(1) ?: return emptyList()
            val out = ArrayList<String>(maxItems)
            for (i in 0 until list.length()) {
                val candidate = list.optString(i).trim()
                if (candidate.isNotEmpty() && candidate !in out) {
                    out.add(candidate)
                    if (out.size >= maxItems) break
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    suspend fun fetchSuggestions(
        client: OkHttpClient,
        engine: SearchEngine,
        query: String
    ): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2 || looksLikeUrl(trimmed)) return@withContext emptyList()
        val url = engine.buildSuggestUrl(trimmed) ?: return@withContext emptyList()

        val shortClient = client.newBuilder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(2500, TimeUnit.MILLISECONDS)
            .build()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", SegmentedDownloadEngine.DEFAULT_UA)
            .header("Accept", "application/json, text/javascript, */*; q=0.1")
            .get()
            .build()

        suspendCancellableCoroutine { cont ->
            val call = shortClient.newCall(req)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resume(emptyList())
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (!res.isSuccessful) {
                            if (cont.isActive) cont.resume(emptyList())
                            return
                        }
                        val bodyStr = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                        if (cont.isActive) cont.resume(parseOpenSearchJson(bodyStr))
                    }
                }
            })
        }
    }
}
