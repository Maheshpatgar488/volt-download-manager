package dev.voltdm.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import dev.voltdm.app.MainActivity
import dev.voltdm.app.VoltApplication
import dev.voltdm.app.util.Formatters

/**
 * Runs strictly while downloads are ACTIVE; stops itself automatically when all transfers
 * pause, finish, or fail so there is NEVER a sticky "idle" notification cluttering Android.
 */
class VoltDownloadService : Service() {

    companion object {
        const val CHANNEL_ACTIVE = "voltdm_active"
        const val CHANNEL_DONE = "voltdm_done"
        const val NOTIF_ID_ACTIVE = 1001
        const val ACTION_START_OR_UPDATE = "dev.voltdm.action.UPDATE"
        const val ACTION_PAUSE_ALL = "dev.voltdm.action.PAUSE_ALL"
        const val EXTRA_ACTIVE_COUNT = "active_count"
        const val EXTRA_SPEED_BPS = "speed_bps"
        const val EXTRA_PROGRESS_PCT = "progress_pct"
        const val EXTRA_LABEL = "label"

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ACTIVE,
                        "Active Downloads",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        setShowBadge(false)
                        description = "Live transfer progress and multi-connection speed"
                    }
                )
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_DONE,
                        "Completed Transfers",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Alerts when downloads finish or need attention"
                    }
                )
            }
        }

        fun sync(context: Context, activeCount: Int, speedBps: Long, progressPct: Int, label: String) {
            ensureChannels(context)
            if (activeCount <= 0) {
                context.stopService(Intent(context, VoltDownloadService::class.java))
                return
            }
            val intent = Intent(context, VoltDownloadService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_ACTIVE_COUNT, activeCount)
                putExtra(EXTRA_SPEED_BPS, speedBps)
                putExtra(EXTRA_PROGRESS_PCT, progressPct)
                putExtra(EXTRA_LABEL, label)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun notifyCompleted(context: Context, fileName: String, success: Boolean) {
            ensureChannels(context)
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val openIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(if (success) "Download complete" else "Download attention needed")
                .setContentText(fileName)
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .build()
            nm.notify((fileName.hashCode() and 0x7FFF) + 2000, notif)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE_ALL) {
            (application as? VoltApplication)?.controller?.pauseAll()
            stopSelf()
            return START_NOT_STICKY
        }

        val activeCount = intent?.getIntExtra(EXTRA_ACTIVE_COUNT, 1) ?: 1
        if (activeCount <= 0) {
            stopSelf()
            return START_NOT_STICKY
        }

        val speedBps = intent?.getLongExtra(EXTRA_SPEED_BPS, 0L) ?: 0L
        val pct = (intent?.getIntExtra(EXTRA_PROGRESS_PCT, 0) ?: 0).coerceIn(0, 100)
        val label = intent?.getStringExtra(EXTRA_LABEL).orEmpty().ifBlank { "Downloading $activeCount file(s)" }

        val notification = buildActiveNotification(activeCount, speedBps, pct, label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID_ACTIVE, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID_ACTIVE, notification)
        }
        return START_NOT_STICKY
    }

    private fun buildActiveNotification(activeCount: Int, speedBps: Long, pct: Int, label: String): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pausePending = PendingIntent.getService(
            this,
            1,
            Intent(this, VoltDownloadService::class.java).setAction(ACTION_PAUSE_ALL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = if (activeCount == 1) label else "$activeCount active transfers"
        val sub = "${Formatters.speed(speedBps)} • $pct%"

        return NotificationCompat.Builder(this, CHANNEL_ACTIVE)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(sub)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, pct, pct == 0)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_media_pause, "Pause All", pausePending)
            .build()
    }
}
