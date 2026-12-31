package dev.voltdm.app.engine

import android.content.Context
import dev.voltdm.app.model.AdBlockLevel
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.BrowserBookmark
import dev.voltdm.app.model.BrowserHistoryEntry
import dev.voltdm.app.model.ChunkState
import dev.voltdm.app.model.ChunkStatus
import dev.voltdm.app.model.CookieBlockMode
import dev.voltdm.app.model.DohMode
import dev.voltdm.app.model.DohProvider
import dev.voltdm.app.model.DownloadCategory
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.model.HttpsMode
import dev.voltdm.app.model.PopupBlockMode
import dev.voltdm.app.model.SearchEngine
import dev.voltdm.app.model.TorrentFileEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class TaskStore(private val context: Context) {
    private val stateFile = File(context.filesDir, "voltdm_tasks.json")
    private val bookmarksFile = File(context.filesDir, "voltdm_bookmarks.json")
    private val historyFile = File(context.filesDir, "voltdm_history.json")
    private val prefs = context.getSharedPreferences("voltdm_prefs", Context.MODE_PRIVATE)
    private val lock = Any()

    fun loadSettings(): AppSettings {
        val legacyPin = prefs.getString("vaultPin", "").orEmpty()
        if (legacyPin.isNotEmpty()) {
            setVaultPinHash(legacyPin)
            prefs.edit().remove("vaultPin").apply()
        }
        val hasPin = !prefs.getString("vaultPinHash", "").isNullOrEmpty()
        val legacyLight = prefs.getBoolean("useLightTheme", false)
        val savedThemeMode = prefs.getString("themeMode", if (legacyLight) "LIGHT" else "DARK") ?: "DARK"
        val legacyAdBlock = prefs.getBoolean("adBlockEnabled", true)
        val savedAdLevel = prefs.getString(
            "adBlockLevel",
            if (legacyAdBlock) AdBlockLevel.STANDARD.name else AdBlockLevel.OFF.name
        ) ?: AdBlockLevel.STANDARD.name
        val legacyPopup = prefs.getBoolean("popupBlockEnabled", true)
        val savedPopupMode = prefs.getString(
            "popupBlockMode",
            if (legacyPopup) PopupBlockMode.SMART.name else PopupBlockMode.ALLOW_ALL.name
        ) ?: PopupBlockMode.SMART.name
        return AppSettings(
            defaultThreads = prefs.getInt("defaultThreads", 16).coerceIn(1, 32),
            maxTurboThreads = prefs.getInt("maxTurboThreads", 32).coerceIn(1, 32),
            maxConcurrentDownloads = prefs.getInt("maxConcurrentDownloads", 3).coerceIn(1, 10),
            globalSpeedLimitKbps = prefs.getInt("globalSpeedLimitKbps", 0).coerceAtLeast(0),
            wifiOnlyDefault = prefs.getBoolean("wifiOnlyDefault", false),
            smartAutoRetry = prefs.getBoolean("smartAutoRetry", true),
            adBlockEnabled = AdBlockLevel.fromKey(savedAdLevel) != AdBlockLevel.OFF,
            adBlockLevel = AdBlockLevel.fromKey(savedAdLevel).name,
            popupBlockEnabled = PopupBlockMode.fromKey(savedPopupMode) != PopupBlockMode.ALLOW_ALL,
            popupBlockMode = PopupBlockMode.fromKey(savedPopupMode).name,
            dohMode = DohMode.fromKey(prefs.getString("dohMode", DohMode.INCREASED.name)).name,
            dohProvider = DohProvider.fromKey(prefs.getString("dohProvider", DohProvider.CLOUDFLARE.name)).name,
            customDohUrl = prefs.getString("customDohUrl", "").orEmpty(),
            httpsMode = HttpsMode.fromKey(prefs.getString("httpsMode", HttpsMode.SMART.name)).name,
            adBlockAllowedHosts = prefs.getStringSet("adBlockAllowedHosts", emptySet())?.toSet() ?: emptySet(),
            popupAllowedHosts = prefs.getStringSet("popupAllowedHosts", emptySet())?.toSet() ?: emptySet(),
            fingerprintProtectionEnabled = prefs.getBoolean("fingerprintProtectionEnabled", true),
            blockScriptsEnabled = prefs.getBoolean("blockScriptsEnabled", false),
            cookieBlockMode = CookieBlockMode.fromKey(prefs.getString("cookieBlockMode", CookieBlockMode.BLOCK_THIRD_PARTY.name)).name,
            cookieConsentBlockEnabled = prefs.getBoolean("cookieConsentBlockEnabled", true),
            blockAutoplayEnabled = prefs.getBoolean("blockAutoplayEnabled", false),
            scriptBlockedHosts = prefs.getStringSet("scriptBlockedHosts", emptySet())?.toSet() ?: emptySet(),
            customAdBlockHosts = prefs.getStringSet("customAdBlockHosts", emptySet())?.toSet() ?: emptySet(),
            clipboardMonitorEnabled = prefs.getBoolean("clipboardMonitorEnabled", true),
            darkWebCssEnabled = prefs.getBoolean("darkWebCssEnabled", false),
            scheduleEnabled = prefs.getBoolean("scheduleEnabled", false),
            scheduleStartMinute = prefs.getInt("scheduleStartMinute", 23 * 60),
            scheduleEndMinute = prefs.getInt("scheduleEndMinute", 6 * 60),
            strictSchedulePauseOutsideWindow = prefs.getBoolean("strictSchedulePauseOutsideWindow", false),
            hasVaultPin = hasPin,
            vaultAutoLockOnBackground = prefs.getBoolean("vaultAutoLockOnBackground", true),
            useLightTheme = savedThemeMode == "LIGHT",
            themeMode = savedThemeMode,
            accentOption = prefs.getString("accentOption", "SIGNAL_ORANGE") ?: "SIGNAL_ORANGE",
            bufferSizeKb = prefs.getInt("bufferSizeKb", 64).coerceIn(16, 1024),
            autoRetryCount = prefs.getInt("autoRetryCount", 3).coerceIn(0, 10),
            roamingPauseEnabled = prefs.getBoolean("roamingPauseEnabled", true),
            proxyEnabled = prefs.getBoolean("proxyEnabled", false),
            proxyType = prefs.getString("proxyType", "HTTP") ?: "HTTP",
            proxyHost = prefs.getString("proxyHost", "") ?: "",
            proxyPort = prefs.getInt("proxyPort", 8080).coerceIn(1, 65535),
            defaultSavePath = prefs.getString("defaultSavePath", "Downloads/VoltDM") ?: "Downloads/VoltDM",
            browserIntentHandlerEnabled = prefs.getBoolean("browserIntentHandlerEnabled", true),
            defaultSearchEngine = prefs.getString("defaultSearchEngine", SearchEngine.GOOGLE.name)
                ?: SearchEngine.GOOGLE.name,
            searchSuggestionsEnabled = prefs.getBoolean("searchSuggestionsEnabled", true)
        )
    }

    fun saveSettings(s: AppSettings) {
        val resolvedAdLevel = AdBlockLevel.fromKey(s.adBlockLevel)
        val resolvedPopupMode = PopupBlockMode.fromKey(s.popupBlockMode)
        prefs.edit()
            .putInt("defaultThreads", s.defaultThreads)
            .putInt("maxTurboThreads", s.maxTurboThreads)
            .putInt("maxConcurrentDownloads", s.maxConcurrentDownloads)
            .putInt("globalSpeedLimitKbps", s.globalSpeedLimitKbps)
            .putBoolean("wifiOnlyDefault", s.wifiOnlyDefault)
            .putBoolean("smartAutoRetry", s.smartAutoRetry)
            .putBoolean("adBlockEnabled", resolvedAdLevel != AdBlockLevel.OFF)
            .putString("adBlockLevel", resolvedAdLevel.name)
            .putBoolean("popupBlockEnabled", resolvedPopupMode != PopupBlockMode.ALLOW_ALL)
            .putString("popupBlockMode", resolvedPopupMode.name)
            .putString("dohMode", DohMode.fromKey(s.dohMode).name)
            .putString("dohProvider", DohProvider.fromKey(s.dohProvider).name)
            .putString("customDohUrl", s.customDohUrl)
            .putString("httpsMode", HttpsMode.fromKey(s.httpsMode).name)
            .putStringSet("adBlockAllowedHosts", HashSet(s.adBlockAllowedHosts))
            .putStringSet("popupAllowedHosts", HashSet(s.popupAllowedHosts))
            .putBoolean("fingerprintProtectionEnabled", s.fingerprintProtectionEnabled)
            .putBoolean("blockScriptsEnabled", s.blockScriptsEnabled)
            .putString("cookieBlockMode", CookieBlockMode.fromKey(s.cookieBlockMode).name)
            .putBoolean("cookieConsentBlockEnabled", s.cookieConsentBlockEnabled)
            .putBoolean("blockAutoplayEnabled", s.blockAutoplayEnabled)
            .putStringSet("scriptBlockedHosts", HashSet(s.scriptBlockedHosts))
            .putStringSet("customAdBlockHosts", HashSet(s.customAdBlockHosts))
            .putBoolean("clipboardMonitorEnabled", s.clipboardMonitorEnabled)
            .putBoolean("darkWebCssEnabled", s.darkWebCssEnabled)
            .putBoolean("scheduleEnabled", s.scheduleEnabled)
            .putInt("scheduleStartMinute", s.scheduleStartMinute)
            .putInt("scheduleEndMinute", s.scheduleEndMinute)
            .putBoolean("strictSchedulePauseOutsideWindow", s.strictSchedulePauseOutsideWindow)
            .putBoolean("vaultAutoLockOnBackground", s.vaultAutoLockOnBackground)
            .putBoolean("useLightTheme", s.useLightTheme)
            .putString("themeMode", s.themeMode)
            .putString("accentOption", s.accentOption)
            .putInt("bufferSizeKb", s.bufferSizeKb)
            .putInt("autoRetryCount", s.autoRetryCount)
            .putBoolean("roamingPauseEnabled", s.roamingPauseEnabled)
            .putBoolean("proxyEnabled", s.proxyEnabled)
            .putString("proxyType", s.proxyType)
            .putString("proxyHost", s.proxyHost)
            .putInt("proxyPort", s.proxyPort)
            .putString("defaultSavePath", s.defaultSavePath)
            .putBoolean("browserIntentHandlerEnabled", s.browserIntentHandlerEnabled)
            .putString("defaultSearchEngine", s.defaultSearchEngine)
            .putBoolean("searchSuggestionsEnabled", s.searchSuggestionsEnabled)
            .apply()
    }

    fun setVaultPinHash(pin: String) {
        if (pin.isEmpty()) {
            prefs.edit().remove("vaultPinHash").remove("vaultPinSalt").apply()
            return
        }
        val salt = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hashHex = sha256Hex("$saltHex:$pin")
        prefs.edit().putString("vaultPinSalt", saltHex).putString("vaultPinHash", hashHex).apply()
    }

    fun verifyVaultPin(attempt: String): Boolean {
        val expectedHash = prefs.getString("vaultPinHash", "").orEmpty()
        if (expectedHash.isEmpty()) return true
        val saltHex = prefs.getString("vaultPinSalt", "").orEmpty()
        val candidateHash = sha256Hex("$saltHex:$attempt")
        return java.security.MessageDigest.isEqual(
            expectedHash.toByteArray(Charsets.UTF_8),
            candidateHash.toByteArray(Charsets.UTF_8)
        )
    }

    private fun sha256Hex(input: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun loadBookmarks(): List<BrowserBookmark> = synchronized(lock) {
        if (!bookmarksFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(bookmarksFile.readText())
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                BrowserBookmark(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    url = o.getString("url"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrElse { emptyList() }
    }

    fun saveBookmarks(bookmarks: List<BrowserBookmark>) = synchronized(lock) {
        val arr = JSONArray()
        for (b in bookmarks) {
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("title", b.title)
                put("url", b.url)
                put("createdAt", b.createdAt)
            })
        }
        val tmp = File(context.filesDir, "voltdm_bookmarks.json.tmp")
        tmp.writeText(arr.toString())
        if (bookmarksFile.exists()) bookmarksFile.delete()
        tmp.renameTo(bookmarksFile)
    }

    fun loadHistory(): List<BrowserHistoryEntry> = synchronized(lock) {
        if (!historyFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(historyFile.readText())
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                BrowserHistoryEntry(
                    id = o.getString("id"),
                    title = o.optString("title", o.getString("url")),
                    url = o.getString("url"),
                    visitedAt = o.optLong("visitedAt", System.currentTimeMillis())
                )
            }
        }.getOrElse { emptyList() }
    }

    fun saveHistory(history: List<BrowserHistoryEntry>) = synchronized(lock) {
        val arr = JSONArray()
        for (h in history.take(250)) {
            arr.put(JSONObject().apply {
                put("id", h.id)
                put("title", h.title)
                put("url", h.url)
                put("visitedAt", h.visitedAt)
            })
        }
        val tmp = File(context.filesDir, "voltdm_history.json.tmp")
        tmp.writeText(arr.toString())
        if (historyFile.exists()) historyFile.delete()
        tmp.renameTo(historyFile)
    }

    fun loadTasks(): List<DownloadTask> = synchronized(lock) {
        if (!stateFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(stateFile.readText())
            (0 until arr.length()).map { idx -> decodeTask(arr.getJSONObject(idx)) }
        }.getOrElse { emptyList() }
    }

    fun saveTasks(tasks: List<DownloadTask>) = synchronized(lock) {
        val arr = JSONArray()
        for (task in tasks) arr.put(encodeTask(task))
        val tmp = File(context.filesDir, "voltdm_tasks.json.tmp")
        tmp.writeText(arr.toString())
        if (stateFile.exists()) stateFile.delete()
        tmp.renameTo(stateFile)
    }

    private fun encodeTask(t: DownloadTask): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("url", t.url)
        put("refererUrl", t.refererUrl ?: JSONObject.NULL)
        put("pageUrl", t.pageUrl ?: JSONObject.NULL)
        put("fileName", t.fileName)
        put("localPath", t.localPath)
        put("exportedUri", t.exportedUri ?: JSONObject.NULL)
        put("mimeType", t.mimeType ?: JSONObject.NULL)
        put("category", t.category.name)
        put("totalBytes", t.totalBytes)
        put("downloadedBytes", t.downloadedBytes)
        val diskStatus = if (t.status == DownloadStatus.ACTIVE || t.status == DownloadStatus.PROBING) {
            DownloadStatus.PAUSED.name
        } else {
            t.status.name
        }
        put("status", diskStatus)
        put("threads", t.threads)
        put("speedLimitKbps", t.speedLimitKbps)
        put("supportsRange", t.supportsRange)
        put("eTag", t.eTag ?: JSONObject.NULL)
        put("isHls", t.isHls)
        put("hlsTotalSegments", t.hlsTotalSegments)
        put("hlsDoneSegments", t.hlsDoneSegments)
        put("isTorrent", t.isTorrent)
        put("isVault", t.isVault)
        put("wifiOnly", t.wifiOnly)
        put("retryCount", t.retryCount)
        put("errorCode", t.errorCode)
        put("errorMessage", t.errorMessage ?: JSONObject.NULL)
        put("isEncryptedAtRest", t.isEncryptedAtRest)
        put("scheduledAtMillis", t.scheduledAtMillis)
        put("createdAt", t.createdAt)
        put("updatedAt", t.updatedAt)
        put("infoHashHex", t.infoHashHex ?: JSONObject.NULL)
        put("torrentPeers", t.torrentPeers)
        put("torrentSeeds", t.torrentSeeds)
        put("torrentPiecesDone", t.torrentPiecesDone)
        put("torrentPiecesTotal", t.torrentPiecesTotal)
        put("expectedChecksum", t.expectedChecksum ?: JSONObject.NULL)
        put("checksumAlgorithm", t.checksumAlgorithm)
        put("checksumVerifiedHex", t.checksumVerifiedHex ?: JSONObject.NULL)
        if (t.checksumMatch != null) put("checksumMatch", t.checksumMatch) else put("checksumMatch", JSONObject.NULL)
        put("saveSubfolder", t.saveSubfolder)
        put("speedHistoryBps", JSONArray().apply { t.speedHistoryBps.forEach { put(it) } })
        put("headers", JSONObject().apply { t.headers.forEach { (k, v) -> put(k, v) } })
        put("torrentTrackers", JSONArray().apply { t.torrentTrackers.forEach { put(it) } })
        put("torrentFiles", JSONArray().apply {
            t.torrentFiles.forEach { f ->
                put(JSONObject().apply {
                    put("path", f.path)
                    put("sizeBytes", f.sizeBytes)
                    put("selected", f.selected)
                })
            }
        })
        put("chunks", JSONArray().apply {
            t.chunks.forEach { c ->
                put(JSONObject().apply {
                    put("index", c.index)
                    put("startByte", c.startByte)
                    put("endByte", c.endByte)
                    put("downloadedByte", c.downloadedByte)
                    put("status", if (c.status == ChunkStatus.ACTIVE) ChunkStatus.IDLE.name else c.status.name)
                })
            }
        })
    }

    private fun decodeTask(o: JSONObject): DownloadTask {
        val headersObj = o.optJSONObject("headers")
        val headers = LinkedHashMap<String, String>()
        headersObj?.keys()?.forEach { k -> headers[k] = headersObj.optString(k) }

        val historyArr = o.optJSONArray("speedHistoryBps")
        val speedHistory = if (historyArr != null) {
            (0 until historyArr.length()).map { idx -> historyArr.optLong(idx, 0L) }
        } else emptyList()

        val trackersArr = o.optJSONArray("torrentTrackers")
        val trackers = if (trackersArr != null) {
            (0 until trackersArr.length()).mapNotNull { idx -> trackersArr.optString(idx).takeIf { it.isNotBlank() } }
        } else emptyList()

        val tFilesArr = o.optJSONArray("torrentFiles")
        val tFiles = if (tFilesArr != null) {
            (0 until tFilesArr.length()).map { idx ->
                val f = tFilesArr.getJSONObject(idx)
                TorrentFileEntry(
                    path = f.getString("path"),
                    sizeBytes = f.optLong("sizeBytes", 0L),
                    selected = f.optBoolean("selected", true)
                )
            }
        } else emptyList()

        val chunksArr = o.optJSONArray("chunks")
        val chunks = if (chunksArr != null) {
            (0 until chunksArr.length()).map { idx ->
                val c = chunksArr.getJSONObject(idx)
                ChunkState(
                    index = c.getInt("index"),
                    startByte = c.getLong("startByte"),
                    endByte = c.getLong("endByte"),
                    downloadedByte = c.getLong("downloadedByte"),
                    status = runCatching { ChunkStatus.valueOf(c.getString("status")) }.getOrDefault(ChunkStatus.IDLE)
                )
            }
        } else emptyList()

        return DownloadTask(
            id = o.getString("id"),
            url = o.getString("url"),
            refererUrl = o.optString("refererUrl").takeIf { !o.isNull("refererUrl") && it.isNotBlank() },
            pageUrl = o.optString("pageUrl").takeIf { !o.isNull("pageUrl") && it.isNotBlank() },
            fileName = o.getString("fileName"),
            localPath = o.getString("localPath"),
            exportedUri = o.optString("exportedUri").takeIf { !o.isNull("exportedUri") && it.isNotBlank() },
            mimeType = o.optString("mimeType").takeIf { !o.isNull("mimeType") && it.isNotBlank() },
            category = runCatching { DownloadCategory.valueOf(o.getString("category")) }.getOrDefault(DownloadCategory.OTHER),
            totalBytes = o.optLong("totalBytes", -1L),
            downloadedBytes = o.optLong("downloadedBytes", 0L),
            status = runCatching { DownloadStatus.valueOf(o.getString("status")) }.getOrDefault(DownloadStatus.PAUSED),
            threads = o.optInt("threads", 16),
            speedLimitKbps = o.optInt("speedLimitKbps", 0),
            supportsRange = o.optBoolean("supportsRange", false),
            eTag = o.optString("eTag").takeIf { !o.isNull("eTag") && it.isNotBlank() },
            isHls = o.optBoolean("isHls", false),
            hlsTotalSegments = o.optInt("hlsTotalSegments", 0),
            hlsDoneSegments = o.optInt("hlsDoneSegments", 0),
            isTorrent = o.optBoolean("isTorrent", false),
            isVault = o.optBoolean("isVault", false),
            wifiOnly = o.optBoolean("wifiOnly", false),
            retryCount = o.optInt("retryCount", 0),
            errorCode = o.optInt("errorCode", 0),
            errorMessage = o.optString("errorMessage").takeIf { !o.isNull("errorMessage") && it.isNotBlank() },
            headers = headers,
            chunks = chunks,
            speedHistoryBps = speedHistory,
            isEncryptedAtRest = o.optBoolean("isEncryptedAtRest", false),
            scheduledAtMillis = o.optLong("scheduledAtMillis", 0L),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
            infoHashHex = o.optString("infoHashHex").takeIf { !o.isNull("infoHashHex") && it.isNotBlank() },
            torrentFiles = tFiles,
            torrentTrackers = trackers,
            torrentPeers = o.optInt("torrentPeers", 0),
            torrentSeeds = o.optInt("torrentSeeds", 0),
            torrentPiecesDone = o.optInt("torrentPiecesDone", 0),
            torrentPiecesTotal = o.optInt("torrentPiecesTotal", 0),
            expectedChecksum = o.optString("expectedChecksum").takeIf { !o.isNull("expectedChecksum") && it.isNotBlank() },
            checksumAlgorithm = o.optString("checksumAlgorithm", "SHA-256"),
            checksumVerifiedHex = o.optString("checksumVerifiedHex").takeIf { !o.isNull("checksumVerifiedHex") && it.isNotBlank() },
            checksumMatch = if (o.has("checksumMatch") && !o.isNull("checksumMatch")) o.optBoolean("checksumMatch") else null,
            saveSubfolder = o.optString("saveSubfolder", "Downloads")
        )
    }
}
