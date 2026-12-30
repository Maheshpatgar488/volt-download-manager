package dev.voltdm.app.engine

import dev.voltdm.app.model.TorrentFileEntry
import dev.voltdm.app.model.TorrentPreview
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Pure-Kotlin Bencode decoder + .torrent & magnet:? metadata parser (zero native .so overhead).
 * Supports single/multi-file trees, SHA-1 info_hash extraction, tracker lists, and BEP-19 HTTP WebSeeds.
 */
object TorrentParser {

    fun parseMagnet(uri: String): TorrentPreview? {
        if (!uri.startsWith("magnet:?", ignoreCase = true)) return null
        val query = uri.substringAfter('?')
        val params = query.split('&').mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) null else part.substring(0, eq).lowercase() to URLDecoder.decode(part.substring(eq + 1), "UTF-8")
        }
        val xt = params.firstOrNull { it.first == "xt" && it.second.startsWith("urn:btih:", true) }?.second ?: return null
        val hash = xt.substringAfter("urn:btih:", "").lowercase()
        val name = params.firstOrNull { it.first == "dn" }?.second?.takeIf { it.isNotBlank() } ?: "Magnet_${hash.take(8)}"
        val trackers = params.filter { it.first == "tr" }.map { it.second }.distinct()
        val webSeeds = params.filter { it.first == "ws" || it.first == "as" }.map { it.second }.distinct()
        val size = params.firstOrNull { it.first == "xl" }?.second?.toLongOrNull() ?: -1L
        return TorrentPreview(
            name = name,
            infoHashHex = hash,
            totalBytes = size,
            files = if (size > 0) listOf(TorrentFileEntry(name, size)) else emptyList(),
            trackers = trackers,
            webSeeds = webSeeds,
            magnetUri = uri
        )
    }

    fun parseTorrentBytes(bytes: ByteArray): TorrentPreview {
        val parser = BencodeReader(bytes)
        val root = parser.readValue() as? Map<*, *> ?: throw IllegalArgumentException("Invalid torrent root")
        val infoMap = root["info"] as? Map<*, *> ?: throw IllegalArgumentException("Missing torrent info dict")
        val infoStart = parser.infoSliceStart
        val infoEnd = parser.infoSliceEnd
        if (infoStart < 0 || infoEnd <= infoStart) throw IllegalArgumentException("Could not slice torrent info bytes")

        val sha1 = MessageDigest.getInstance("SHA-1")
        sha1.update(bytes, infoStart, infoEnd - infoStart)
        val hashHex = sha1.digest().joinToString("") { "%02x".format(it) }

        val name = (infoMap["name"] as? ByteArray)?.toString(Charsets.UTF_8) ?: "Torrent_${hashHex.take(8)}"
        val files = mutableListOf<TorrentFileEntry>()
        val rawFiles = infoMap["files"] as? List<*>
        val totalBytes: Long
        if (rawFiles != null) {
            var acc = 0L
            for (entry in rawFiles) {
                val dict = entry as? Map<*, *> ?: continue
                val len = (dict["length"] as? Number)?.toLong() ?: 0L
                val pathParts = (dict["path"] as? List<*>)?.mapNotNull { (it as? ByteArray)?.toString(Charsets.UTF_8) } ?: emptyList()
                files.add(TorrentFileEntry(pathParts.joinToString("/"), len))
                acc += len
            }
            totalBytes = acc
        } else {
            totalBytes = (infoMap["length"] as? Number)?.toLong() ?: 0L
            files.add(TorrentFileEntry(name, totalBytes))
        }

        val trackers = LinkedHashSet<String>()
        (root["announce"] as? ByteArray)?.toString(Charsets.UTF_8)?.let { if (it.isNotBlank()) trackers.add(it) }
        (root["announce-list"] as? List<*>)?.forEach { tier ->
            (tier as? List<*>)?.forEach { t ->
                (t as? ByteArray)?.toString(Charsets.UTF_8)?.let { if (it.isNotBlank()) trackers.add(it) }
            }
        }

        val webSeeds = mutableListOf<String>()
        when (val urlList = root["url-list"]) {
            is ByteArray -> webSeeds.add(urlList.toString(Charsets.UTF_8))
            is List<*> -> urlList.forEach { u -> (u as? ByteArray)?.toString(Charsets.UTF_8)?.let { webSeeds.add(it) } }
        }

        val magnet = buildString {
            append("magnet:?xt=urn:btih:").append(hashHex)
            append("&dn=").append(URLEncoder.encode(name, "UTF-8"))
            trackers.take(6).forEach { tr -> append("&tr=").append(URLEncoder.encode(tr, "UTF-8")) }
            webSeeds.take(3).forEach { ws -> append("&ws=").append(URLEncoder.encode(ws, "UTF-8")) }
        }

        return TorrentPreview(
            name = name,
            infoHashHex = hashHex,
            totalBytes = totalBytes,
            files = files,
            trackers = trackers.toList(),
            webSeeds = webSeeds.distinct(),
            magnetUri = magnet
        )
    }

    private class BencodeReader(private val data: ByteArray) {
        private var pos = 0
        var infoSliceStart = -1
        var infoSliceEnd = -1

        fun readValue(): Any {
            if (pos >= data.size) throw IllegalArgumentException("Unexpected EOF at $pos")
            return when (val ch = data[pos].toInt().toChar()) {
                'i' -> readInt()
                'l' -> readList()
                'd' -> readDict()
                in '0'..'9' -> readBytes()
                else -> throw IllegalArgumentException("Unexpected bencode token '$ch' at $pos")
            }
        }

        private fun readInt(): Long {
            pos++ // skip 'i'
            val end = indexOf('e'.code.toByte())
            val num = String(data, pos, end - pos, Charsets.US_ASCII).toLong()
            pos = end + 1
            return num
        }

        private fun readBytes(): ByteArray {
            val colon = indexOf(':'.code.toByte())
            val len = String(data, pos, colon - pos, Charsets.US_ASCII).toInt()
            pos = colon + 1
            val slice = data.copyOfRange(pos, pos + len)
            pos += len
            return slice
        }

        private fun readList(): List<Any> {
            pos++ // skip 'l'
            val list = mutableListOf<Any>()
            while (pos < data.size && data[pos] != 'e'.code.toByte()) {
                list.add(readValue())
            }
            pos++ // skip 'e'
            return list
        }

        private fun readDict(): Map<String, Any> {
            pos++ // skip 'd'
            val map = LinkedHashMap<String, Any>()
            while (pos < data.size && data[pos] != 'e'.code.toByte()) {
                val key = readBytes().toString(Charsets.UTF_8)
                val isInfo = key == "info" && infoSliceStart < 0
                if (isInfo) infoSliceStart = pos
                val value = readValue()
                if (isInfo) infoSliceEnd = pos
                map[key] = value
            }
            pos++ // skip 'e'
            return map
        }

        private fun indexOf(target: Byte): Int {
            for (i in pos until data.size) {
                if (data[i] == target) return i
            }
            throw IllegalArgumentException("Missing terminator '${target.toInt().toChar()}' from $pos")
        }
    }
}
