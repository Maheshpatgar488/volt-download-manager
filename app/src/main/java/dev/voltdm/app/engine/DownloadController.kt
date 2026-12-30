package dev.voltdm.app.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.BrowserTab
import dev.voltdm.app.model.ChunkState
import dev.voltdm.app.model.DownloadCategory
import dev.voltdm.app.model.DownloadStatus
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.model.HlsVariant
import dev.voltdm.app.model.SniffedMedia
import dev.voltdm.app.model.TorrentPreview
import dev.voltdm.app.service.VoltDownloadService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

class DownloadController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store = TaskStore(context)
    private val globalLimiter = SpeedLimiter(0)
    val engine = SegmentedDownloadEngine(globalLimiter = globalLimiter)
    private val hlsDownloader = HlsDownloader(engine.client, globalLimiter)

    private val runningJobs = ConcurrentHashMap<String, Job>()
    private val taskLimiters = ConcurrentHashMap<String, SpeedLimiter>()

    private val _settings = MutableStateFlow(store.loadSettings().also {
        globalLimiter.limitKbps = it.globalSpeedLimitKbps
    })
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _tasks = MutableStateFlow(store.loadTasks())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val _sniffedMedia = MutableStateFlow<List<SniffedMedia>>(emptyList())
    val sniffedMedia: StateFlow<List<SniffedMedia>> = _sniffedMedia.asStateFlow()

    private val _tabs = MutableStateFlow(listOf(BrowserTab()))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabIndex = MutableStateFlow(0)
    val activeTabIndex: StateFlow<Int> = _activeTabIndex.asStateFlow()

    private val _refreshTaskId = MutableStateFlow<String?>(null)
    val refreshTaskId: StateFlow<String?> = _refreshTaskId.asStateFlow()

    private val _browserNavigateRequest = MutableStateFlow<String?>(null)
    val browserNavigateRequest: StateFlow<String?> = _browserNavigateRequest.asStateFlow()

    private val _incomingUrl = MutableStateFlow<String?>(null)
    val incomingUrl: StateFlow<String?> = _incomingUrl.asStateFlow()

    private val _isWifiConnected = MutableStateFlow(checkWifiConnected())
    val isWifiConnected: StateFlow<Boolean> = _isWifiConnected.asStateFlow()

    private val _vaultUnlocked = MutableStateFlow(_settings.value.vaultPin.isEmpty())
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()

    val publicRootDir: File by lazy {
        File(context.filesDir, "downloads").apply { mkdirs() }
    }

    val vaultRootDir: File by lazy {
        File(context.filesDir, "vault").apply {
            mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        }
    }

    init {
        registerNetworkMonitor()
        startSchedulerLoop()
        syncNotification()
    }

    private fun checkWifiConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun registerNetworkMonitor() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    val wifi = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    val prev = _isWifiConnected.value
                    _isWifiConnected.value = wifi
                    if (prev && !wifi) {
                        // Auto-pause Wi-Fi-only transfers gracefully
                        _tasks.value.filter { it.status == DownloadStatus.ACTIVE && it.wifiOnly }
                            .forEach { pauseTask(it.id) }
                    } else if (!prev && wifi) {
                        dispatchQueue()
                    }
                }

                override fun onAvailable(network: Network) {
                    val wifi = checkWifiConnected()
                    _isWifiConnected.value = wifi
                    dispatchQueue()
                }
            })
        }
    }

    private fun startSchedulerLoop() {
        scope.launch {
            while (isActive) {
                delay(15_000L)
                val s = _settings.value
                if (s.scheduleEnabled) {
                    if (isWithinScheduleWindow(s.scheduleStartMinute, s.scheduleEndMinute)) {
                        var changed = false
                        _tasks.update { list ->
                            list.map { t ->
                                if (t.status == DownloadStatus.SCHEDULED) {
                                    changed = true
                                    t.copy(status = DownloadStatus.QUEUED)
                                } else t
                            }
                        }
                        if (changed) {
                            persistTasks()
                            dispatchQueue()
                        }
                    } else {
                        // Outside window: pause active transfers marked queued/scheduled? Keep manual active, pause auto-scheduled.
                    }
                }
            }
        }
    }

    fun isWithinScheduleWindow(startMin: Int, endMin: Int, nowCal: Calendar = Calendar.getInstance()): Boolean {
        val now = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        return if (startMin <= endMin) {
            now in startMin until endMin
        } else {
            now >= startMin || now < endMin
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        store.saveSettings(next)
        globalLimiter.limitKbps = next.globalSpeedLimitKbps
        if (next.vaultPin.isEmpty()) _vaultUnlocked.value = true
        dispatchQueue()
    }

    fun consumeIncomingUrl(url: String?) {
        if (!url.isNullOrBlank()) _incomingUrl.value = url.trim()
    }

    fun clearIncomingUrl() {
        _incomingUrl.value = null
    }

    suspend fun probeUrl(url: String, headers: Map<String, String> = emptyMap()): ProbeResult =
        withContext(Dispatchers.IO) { engine.probe(url, headers) }

    suspend fun inspectHlsVariants(url: String, headers: Map<String, String> = emptyMap()): List<HlsVariant> =
        withContext(Dispatchers.IO) { runCatching { hlsDownloader.inspectVariants(url, headers) }.getOrElse { emptyList() } }

    fun addDownload(
        url: String,
        fileName: String,
        threads: Int = _settings.value.defaultThreads,
        totalBytes: Long = -1L,
        supportsRange: Boolean = false,
        mimeType: String? = null,
        isHls: Boolean = false,
        isVault: Boolean = false,
        wifiOnly: Boolean = _settings.value.wifiOnlyDefault,
        speedLimitKbps: Int = 0,
        startImmediately: Boolean = true,
        scheduled: Boolean = false,
        refererUrl: String? = null,
        pageUrl: String? = null,
        headers: Map<String, String> = emptyMap()
    ): DownloadTask {
        val cleanName = uniqueFileName(
            SegmentedDownloadEngine.sanitizeFileName(fileName.ifBlank { "download.bin" }),
            isVault
        )
        val dir = if (isVault) vaultRootDir else publicRootDir
        val outFile = File(dir, cleanName)
        val resolvedHeaders = LinkedHashMap<String, String>(headers).apply {
            if (!refererUrl.isNullOrBlank() && !containsKey("Referer")) put("Referer", refererUrl)
        }
        val category = DownloadCategory.infer(cleanName, mimeType)
        val chunks = if (!isHls && supportsRange && totalBytes > 0L) {
            SegmentedDownloadEngine.computeInitialChunks(totalBytes, threads)
        } else emptyList()

        val initialStatus = when {
            scheduled -> DownloadStatus.SCHEDULED
            startImmediately -> DownloadStatus.QUEUED
            else -> DownloadStatus.PAUSED
        }

        val task = DownloadTask(
            url = url.trim(),
            refererUrl = refererUrl,
            pageUrl = pageUrl,
            fileName = cleanName,
            localPath = outFile.absolutePath,
            mimeType = mimeType,
            category = category,
            totalBytes = totalBytes,
            status = initialStatus,
            threads = threads.coerceIn(1, 32),
            speedLimitKbps = speedLimitKbps,
            supportsRange = supportsRange,
            isHls = isHls,
            isVault = isVault,
            wifiOnly = wifiOnly,
            headers = resolvedHeaders,
            chunks = chunks
        )
        _tasks.update { listOf(task) + it }
        persistTasks()
        if (startImmediately && !scheduled) dispatchQueue()
        return task
    }

    fun addBatchDownloads(urls: List<String>, threads: Int, wifiOnly: Boolean, isVault: Boolean): Int {
        var added = 0
        for (raw in urls) {
            val u = raw.trim()
            if (!u.startsWith("http://", true) && !u.startsWith("https://", true)) continue
            val inferred = SegmentedDownloadEngine.inferFileName(u, null, null)
            addDownload(
                url = u,
                fileName = inferred,
                threads = threads,
                isHls = inferred.endsWith(".m3u8", true),
                isVault = isVault,
                wifiOnly = wifiOnly,
                startImmediately = true
            )
            added++
        }
        return added
    }

    fun enqueueTorrentPreview(preview: TorrentPreview, threads: Int, isVault: Boolean): DownloadTask? {
        val webSeed = preview.webSeeds.firstOrNull { it.startsWith("http://", true) || it.startsWith("https://", true) }
        if (webSeed != null) {
            return addDownload(
                url = webSeed,
                fileName = preview.name,
                threads = threads,
                totalBytes = preview.totalBytes,
                supportsRange = true,
                isVault = isVault
            )
        }
        // Record torrent/magnet entry cleanly in Torrent category with trackers metadata so user can export/copy or handoff
        val cleanName = "${SegmentedDownloadEngine.sanitizeFileName(preview.name)}.magnet"
        val outFile = File(if (isVault) vaultRootDir else publicRootDir, cleanName)
        outFile.writeText(buildString {
            appendLine(preview.magnetUri)
            appendLine("InfoHash: ${preview.infoHashHex}")
            preview.files.forEach { appendLine("File: ${it.path} (${it.sizeBytes} bytes)") }
            preview.trackers.forEach { appendLine("Tracker: $it") }
        })
        val task = DownloadTask(
            url = preview.magnetUri,
            fileName = preview.name,
            localPath = outFile.absolutePath,
            category = DownloadCategory.TORRENT,
            totalBytes = preview.totalBytes,
            downloadedBytes = outFile.length(),
            status = DownloadStatus.COMPLETED,
            threads = 1,
            isTorrent = true,
            isVault = isVault,
            errorMessage = if (preview.trackers.isEmpty()) "Magnet saved (${preview.files.size} file entries)" else "${preview.trackers.size} tracker(s) indexed"
        )
        _tasks.update { listOf(task) + it }
        persistTasks()
        return task
    }

    fun pauseTask(id: String) {
        runningJobs.remove(id)?.cancel()
        updateTask(id) {
            it.copy(
                status = DownloadStatus.PAUSED,
                speedBps = 0L,
                activeWorkers = 0,
                updatedAt = System.currentTimeMillis()
            )
        }
        persistTasks()
        syncNotification()
        dispatchQueue()
    }

    fun pauseAll() {
        runningJobs.keys.toList().forEach { id -> runningJobs.remove(id)?.cancel() }
        _tasks.update { list ->
            list.map {
                if (it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.PROBING || it.status == DownloadStatus.QUEUED) {
                    it.copy(status = DownloadStatus.PAUSED, speedBps = 0L, activeWorkers = 0, updatedAt = System.currentTimeMillis())
                } else it
            }
        }
        persistTasks()
        syncNotification()
    }

    fun resumeTask(id: String) {
        updateTask(id) {
            if (it.status == DownloadStatus.COMPLETED) it
            else it.copy(status = DownloadStatus.QUEUED, errorCode = 0, errorMessage = null, updatedAt = System.currentTimeMillis())
        }
        persistTasks()
        dispatchQueue()
    }

    fun resumeAll() {
        _tasks.update { list ->
            list.map {
                if (it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED) {
                    it.copy(status = DownloadStatus.QUEUED, errorCode = 0, errorMessage = null, updatedAt = System.currentTimeMillis())
                } else it
            }
        }
        persistTasks()
        dispatchQueue()
    }

    fun setTaskSpeedLimit(id: String, kbps: Int) {
        taskLimiters[id]?.limitKbps = kbps
        updateTask(id) { it.copy(speedLimitKbps = kbps.coerceAtLeast(0)) }
        persistTasks()
    }

    fun updateTaskThreads(id: String, threads: Int) {
        updateTask(id) { it.copy(threads = threads.coerceIn(1, 32)) }
        persistTasks()
    }

    fun deleteTask(id: String, deleteFile: Boolean) {
        runningJobs.remove(id)?.cancel()
        val target = _tasks.value.firstOrNull { it.id == id }
        _tasks.update { it.filterNot { t -> t.id == id } }
        persistTasks()
        syncNotification()
        if (deleteFile && target != null) {
            runCatching {
                File(target.localPath).delete()
                File("${target.localPath}.vpart").delete()
            }
        }
        dispatchQueue()
    }

    fun startRefreshExpiredLink(taskId: String): String? {
        val task = _tasks.value.firstOrNull { it.id == taskId } ?: return null
        _refreshTaskId.value = taskId
        val targetPage = task.pageUrl ?: task.refererUrl ?: task.url
        _browserNavigateRequest.value = targetPage
        return targetPage
    }

    fun completeRefreshExpiredLink(freshUrl: String, headers: Map<String, String>) {
        val targetId = _refreshTaskId.value ?: return
        _refreshTaskId.value = null
        updateTask(targetId) { old ->
            val mergedHeaders = LinkedHashMap(old.headers).apply { putAll(headers) }
            old.copy(
                url = freshUrl,
                headers = mergedHeaders,
                status = DownloadStatus.QUEUED,
                errorCode = 0,
                errorMessage = null,
                updatedAt = System.currentTimeMillis()
            )
        }
        persistTasks()
        dispatchQueue()
    }

    fun cancelRefreshExpiredLink() {
        _refreshTaskId.value = null
    }

    fun clearBrowserNavigateRequest() {
        _browserNavigateRequest.value = null
    }

    // ---- Vault Lock ----
    fun setVaultPin(pin: String) {
        updateSettings { it.copy(vaultPin = pin) }
        _vaultUnlocked.value = pin.isEmpty()
    }

    fun unlockVault(pinAttempt: String): Boolean {
        val expected = _settings.value.vaultPin
        val ok = expected.isEmpty() || expected == pinAttempt
        if (ok) _vaultUnlocked.value = true
        return ok
    }

    fun lockVault() {
        if (_settings.value.vaultPin.isNotEmpty()) {
            _vaultUnlocked.value = false
        }
    }

    // ---- Browser & Media Sniffer State ----
    fun pushSniffedMedia(media: SniffedMedia) {
        // If user came here to refresh an expired download link, match & immediately let UI/user apply!
        _sniffedMedia.update { existing ->
            val filtered = existing.filterNot { it.url == media.url }
            (listOf(media) + filtered).take(40)
        }
    }

    fun clearSniffedMedia() {
        _sniffedMedia.value = emptyList()
    }

    fun selectTab(index: Int) {
        if (index in _tabs.value.indices) _activeTabIndex.value = index
    }

    fun addTab(incognito: Boolean = false) {
        val tab = BrowserTab(isIncognito = incognito, title = if (incognito) "Private Tab" else "Speed Dial")
        _tabs.update { it + tab }
        _activeTabIndex.value = _tabs.value.lastIndex
    }

    fun closeTab(index: Int) {
        if (_tabs.value.size <= 1) {
            _tabs.value = listOf(BrowserTab())
            _activeTabIndex.value = 0
            return
        }
        _tabs.update { list -> list.filterIndexed { i, _ -> i != index } }
        _activeTabIndex.value = _activeTabIndex.value.coerceIn(0, _tabs.value.lastIndex)
    }

    fun updateActiveTab(transform: (BrowserTab) -> BrowserTab) {
        val idx = _activeTabIndex.value
        _tabs.update { list ->
            list.mapIndexed { i, tab -> if (i == idx) transform(tab) else tab }
        }
    }

    fun exportAllLinksText(): String =
        _tasks.value.joinToString("\n") { it.url }

    fun openCompletedFile(task: DownloadTask): Intent? {
        val file = File(task.localPath)
        val uri: Uri = when {
            task.exportedUri != null -> Uri.parse(task.exportedUri)
            file.exists() -> FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            else -> return null
        }
        val mime = task.mimeType ?: "*/*"
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun shareCompletedFile(task: DownloadTask): Intent? {
        val file = File(task.localPath)
        val uri: Uri = when {
            file.exists() -> FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            task.exportedUri != null -> Uri.parse(task.exportedUri)
            else -> return null
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = task.mimeType ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.let { Intent.createChooser(it, task.fileName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    }

    // ---- Internal Queue & Worker Dispatch ----

    private fun dispatchQueue() {
        val s = _settings.value
        val activeCount = _tasks.value.count { it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.PROBING }
        val slots = (s.maxConcurrentDownloads - activeCount).coerceAtLeast(0)
        if (slots <= 0) {
            syncNotification()
            return
        }

        val candidates = _tasks.value.filter {
            it.status == DownloadStatus.QUEUED && (!it.wifiOnly || _isWifiConnected.value)
        }.take(slots)

        for (task in candidates) {
            if (runningJobs.containsKey(task.id)) continue
            startTaskWorker(task.id)
        }
        syncNotification()
    }

    private fun startTaskWorker(taskId: String) {
        val job = scope.launch {
            var current = _tasks.value.firstOrNull { it.id == taskId } ?: return@launch
            try {
                // Probe if unknown size or first launch
                if (current.totalBytes <= 0L && !current.isHls) {
                    updateTask(taskId) { it.copy(status = DownloadStatus.PROBING, errorMessage = null) }
                    val probe = engine.probe(current.url, current.headers)
                    val chunks = if (probe.supportsRange && probe.totalBytes > 0L) {
                        SegmentedDownloadEngine.computeInitialChunks(probe.totalBytes, current.threads)
                    } else current.chunks

                    val newName = if (current.fileName.startsWith("download_") && probe.fileName.isNotBlank()) {
                        uniqueFileName(probe.fileName, current.isVault)
                    } else current.fileName
                    val newPath = File(if (current.isVault) vaultRootDir else publicRootDir, newName).absolutePath

                    updateTask(taskId) {
                        it.copy(
                            url = probe.finalUrl,
                            fileName = newName,
                            localPath = newPath,
                            totalBytes = probe.totalBytes,
                            supportsRange = probe.supportsRange,
                            mimeType = probe.mimeType ?: it.mimeType,
                            eTag = probe.eTag,
                            isHls = probe.isHls,
                            category = if (probe.isHls) DownloadCategory.VIDEO else probe.category,
                            chunks = chunks,
                            status = DownloadStatus.ACTIVE
                        )
                    }
                } else {
                    updateTask(taskId) { it.copy(status = DownloadStatus.ACTIVE, errorMessage = null) }
                }

                current = _tasks.value.firstOrNull { it.id == taskId } ?: return@launch
                val limiter = taskLimiters.getOrPut(taskId) { SpeedLimiter(current.speedLimitKbps) }
                limiter.limitKbps = current.speedLimitKbps
                val targetFile = File(current.localPath)
                var lastPersist = 0L

                if (current.isHls) {
                    hlsDownloader.download(
                        playlistUrl = current.url,
                        targetFile = targetFile,
                        headers = current.headers,
                        threads = current.threads,
                        taskLimiter = limiter
                    ) { doneSeg, totalSeg, bytesNow, speedBps ->
                        updateTask(taskId) { t ->
                            t.copy(
                                downloadedBytes = bytesNow,
                                totalBytes = if (doneSeg == totalSeg) bytesNow else t.totalBytes,
                                speedBps = speedBps,
                                activeWorkers = current.threads,
                                hlsDoneSegments = doneSeg,
                                hlsTotalSegments = totalSeg,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                        syncNotification()
                    }
                } else {
                    engine.download(
                        url = current.url,
                        targetFile = targetFile,
                        headers = current.headers,
                        requestedThreads = current.threads,
                        supportsRange = current.supportsRange,
                        totalBytes = current.totalBytes,
                        initialChunks = current.chunks,
                        taskLimiter = limiter,
                        smartAutoRetry = _settings.value.smartAutoRetry
                    ) { downloaded, speedBps, workers, chunkList ->
                        val total = current.totalBytes
                        val eta = if (speedBps > 0L && total > downloaded) (total - downloaded) / speedBps else -1L
                        updateTask(taskId) { t ->
                            t.copy(
                                downloadedBytes = downloaded,
                                speedBps = speedBps,
                                etaSeconds = eta,
                                activeWorkers = workers,
                                chunks = chunkList,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                        syncNotification()
                        val now = System.currentTimeMillis()
                        if (now - lastPersist >= 1500L) {
                            lastPersist = now
                            persistTasks()
                        }
                    }
                }

                // Export to Android Downloads/VoltDM if not in Private Vault!
                val latest = _tasks.value.firstOrNull { it.id == taskId } ?: return@launch
                val exportedUri = if (!latest.isVault) exportToMediaStore(targetFile, latest.fileName, latest.mimeType) else null

                updateTask(taskId) {
                    it.copy(
                        status = DownloadStatus.COMPLETED,
                        downloadedBytes = targetFile.length(),
                        totalBytes = if (it.totalBytes <= 0L) targetFile.length() else it.totalBytes,
                        speedBps = 0L,
                        etaSeconds = 0L,
                        activeWorkers = 0,
                        exportedUri = exportedUri,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                persistTasks()
                VoltDownloadService.notifyCompleted(context, latest.fileName, success = true)
            } catch (_: kotlinx.coroutines.CancellationException) {
                // Handled by pause/delete
            } catch (t: Throwable) {
                val code = (t as? HttpDownloadException)?.code ?: 0
                val msg = t.message ?: "Transfer interrupted"
                updateTask(taskId) {
                    it.copy(
                        status = DownloadStatus.FAILED,
                        speedBps = 0L,
                        activeWorkers = 0,
                        errorCode = code,
                        errorMessage = msg,
                        retryCount = it.retryCount + 1,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                persistTasks()
            } finally {
                runningJobs.remove(taskId)
                syncNotification()
                dispatchQueue()
            }
        }
        runningJobs[taskId] = job
    }

    private fun exportToMediaStore(source: File, fileName: String, mimeType: String?): String? {
        if (!source.exists() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType ?: "application/octet-stream")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/VoltDM")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { inp -> inp.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        }.getOrNull()
    }

    private fun syncNotification() {
        val list = _tasks.value
        val active = list.filter { it.status == DownloadStatus.ACTIVE || it.status == DownloadStatus.PROBING }
        if (active.isEmpty()) {
            VoltDownloadService.sync(context, 0, 0L, 0, "")
            return
        }
        val totalSpeed = active.sumOf { it.speedBps }
        val pct = active.map { (it.progressFraction * 100f).toInt() }.average().toInt().coerceIn(0, 100)
        val label = active.first().fileName
        VoltDownloadService.sync(context, active.size, totalSpeed, pct, label)
    }

    private fun uniqueFileName(base: String, isVault: Boolean): String {
        val dir = if (isVault) vaultRootDir else publicRootDir
        if (!File(dir, base).exists() && _tasks.value.none { it.fileName == base && it.isVault == isVault }) {
            return base
        }
        val dot = base.lastIndexOf('.')
        val stem = if (dot > 0) base.substring(0, dot) else base
        val ext = if (dot > 0) base.substring(dot) else ""
        var counter = 1
        while (counter < 1000) {
            val candidate = "$stem ($counter)$ext"
            if (!File(dir, candidate).exists() && _tasks.value.none { it.fileName == candidate && it.isVault == isVault }) {
                return candidate
            }
            counter++
        }
        return "${stem}_${System.currentTimeMillis()}$ext"
    }

    private fun updateTask(id: String, transform: (DownloadTask) -> DownloadTask) {
        _tasks.update { list ->
            list.map { if (it.id == id) transform(it) else it }
        }
    }

    private fun persistTasks() {
        store.saveTasks(_tasks.value)
    }
}
