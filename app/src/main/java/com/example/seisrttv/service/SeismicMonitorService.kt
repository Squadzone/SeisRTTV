package com.example.seisrttv.service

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
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

class SeismicMonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "seismic_stream_channel"
        const val NOTIFICATION_ID = 4001

        const val ACTION_START = "com.example.seisrttv.action.START"
        const val ACTION_UPDATE = "com.example.seisrttv.action.UPDATE"
        const val ACTION_STOP = "com.example.seisrttv.action.STOP"

        const val EXTRA_STREAM_COUNT = "extra_stream_count"

        fun start(context: Context, streamCount: Int) {
            val intent = Intent(context, SeismicMonitorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_STREAM_COUNT, streamCount)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun update(context: Context, streamCount: Int) {
            val intent = Intent(context, SeismicMonitorService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_STREAM_COUNT, streamCount)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, SeismicMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null
    private var currentStreams = 0

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        acquireWakeLock()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundService()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                currentStreams = intent.getIntExtra(EXTRA_STREAM_COUNT, currentStreams)
                updateNotification(currentStreams)
                return START_STICKY
            }
            else -> {
                currentStreams = intent?.getIntExtra(EXTRA_STREAM_COUNT, 0) ?: 0
                startForegroundWithNotification(currentStreams)
                return START_STICKY
            }
        }
    }

    private fun startForegroundWithNotification(streamCount: Int) {
        val notification = buildNotification(streamCount)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(streamCount: Int) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, buildNotification(streamCount))
    }

    private fun buildNotification(streamCount: Int): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val messageText = if (streamCount > 0) {
            "Menerima data real-time ($streamCount stream aktif)"
        } else {
            "Layanan pemantauan seismik aktif di latar belakang"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_seismic_notification)
            .setContentTitle("SeisRTTV • Pemantauan Seismik")
            .setContentText(messageText)
            .setSubText("Latar Belakang Aktif")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pemantauan Seismik Real-Time",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notifikasi status penerimaan sinyal SeedLink secara terus menerus"
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "SeisRTTV:SeismicMonitorWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(24 * 60 * 60 * 1000L) // 24 hours max safeguard
            }
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
        wakeLock = null
    }

    private fun stopForegroundService() {
        releaseWakeLock()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
