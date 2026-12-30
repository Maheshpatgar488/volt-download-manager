package dev.voltdm.app.util

import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object Formatters {
    fun bytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown"
        if (bytes < 1024L) return "$bytes B"
        val exp = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceAtMost(4)
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val value = bytes / 1024.0.pow(exp.toDouble())
        return String.format(Locale.US, if (exp <= 1) "%.0f %s" else "%.2f %s", value, units[exp])
    }

    fun speed(bps: Long): String {
        if (bps <= 0L) return "0 B/s"
        return "${bytes(bps)}/s"
    }

    fun eta(seconds: Long): String {
        if (seconds <= 0L) return "--"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return when {
            h > 0 -> String.format(Locale.US, "%dh %02dm", h, m)
            m > 0 -> String.format(Locale.US, "%dm %02ds", m, s)
            else -> "${s}s"
        }
    }

    fun minuteOfDay(totalMinutes: Int): String {
        val norm = ((totalMinutes % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", norm / 60, norm % 60)
    }

    fun relativeTime(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffSec = ((nowMillis - epochMillis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "Just now"
            diffSec < 3600L -> "${diffSec / 60L}m ago"
            diffSec < 86_400L -> "${diffSec / 3600L}h ago"
            else -> "${diffSec / 86_400L}d ago"
        }
    }
}
