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
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class SeismicMonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "seismic_stream_channel"
        const val NOTIFICATION_ID = 4001

        const val ACTION_START = "com.example.seisrttv.action.START"
        const val ACTION_UPDATE = "com.example.seisrttv.action.UPDATE"
        const val ACTION_STOP = "com.example.seisrttv.action.STOP"

        const val EXTRA_STREAM_COUNT = "extra_stream_count"
        const val EXTRA_STATUS_TEXT = "extra_status_text"

        private val _stopRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        val stopRequests: SharedFlow<Unit> = _stopRequests.asSharedFlow()

        fun start(context: Context, streamCount: Int, statusText: String? = null) {
            val intent = Intent(context, SeismicMonitorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_STREAM_COUNT, streamCount)
                if (!statusText.isNullOrBlank()) {
                    putExtra(EXTRA_STATUS_TEXT, statusText)
                }
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun update(context: Context, streamCount: Int, statusText: String? = null) {
            val intent = Intent(context, SeismicMonitorService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_STREAM_COUNT, streamCount)
                if (!statusText.isNullOrBlank()) {
                    putExtra(EXTRA_STATUS_TEXT, statusText)
                }
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, SeismicMonitorService::class.java))
            }
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null
    private var currentStreams = 0
    private var currentStatusText: String? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        acquireWakeLock()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                _stopRequests.tryEmit(Unit)
                stopForegroundService()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                currentStreams = intent.getIntExtra(EXTRA_STREAM_COUNT, currentStreams)
                val incomingText = intent.getStringExtra(EXTRA_STATUS_TEXT)
                if (!incomingText.isNullOrBlank()) {
                    currentStatusText = incomingText
                }
                startForegroundWithNotification(currentStreams, currentStatusText)
                return START_STICKY
            }
            else -> {
                currentStreams = intent?.getIntExtra(EXTRA_STREAM_COUNT, 0) ?: 0
                currentStatusText = intent?.getStringExtra(EXTRA_STATUS_TEXT)
                startForegroundWithNotification(currentStreams, currentStatusText)
                return START_STICKY
            }
        }
    }

    private fun startForegroundWithNotification(streamCount: Int, statusText: String?) {
        val notification = buildNotification(streamCount, statusText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(streamCount: Int, statusText: String?): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, SeismicMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val messageText = when {
            !statusText.isNullOrBlank() -> statusText
            streamCount > 0 -> "Streaming real-time aktif ($streamCount stream)"
            else -> "Layanan pemantauan seismik aktif"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_seismic_notification)
            .setContentTitle("SeisRTTV • Streaming Real-Time")
            .setContentText(messageText)
            .setSubText("SeedLink Aktif")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .addAction(0, "Hentikan", stopPendingIntent)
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
