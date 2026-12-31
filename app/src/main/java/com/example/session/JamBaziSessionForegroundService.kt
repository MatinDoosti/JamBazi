package com.example.session

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * سرویس پیش‌زمینه اندروید (Foreground Service از نوع `connectedDevice`) جهت زنده نگه داشتن
 * سوکت‌های شبکه محلی آفلاین، ضربان قلب Raft و کانال رمزنگاری‌شده در زمان جابه‌جایی موقت کاربر
 * یا قفل کوتاه صفحه‌نمایش در میانه بازی.
 *
 * کاملاً سازگار با سیاست‌های Google Play و اندروید ۱۴+ (API 34+):
 * - نوع سرویس: `android:foregroundServiceType="connectedDevice"`
 * - اعلان دائمی فارسی با دکمه صریح «قطع نشست» ([ACTION_STOP_SESSION])
 * - بدون اجرای پس‌زمینه مخفی پس از پایان بازی (در [ACTION_STOP_SESSION] بلافاصله `stopSelf()` می‌شود).
 */
class JamBaziSessionForegroundService : Service() {

    private var wifiLock: WifiManager.WifiLock? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_SESSION
        if (action == ACTION_STOP_SESSION) {
            val programmaticStop = intent?.getBooleanExtra(EXTRA_PROGRAMMATIC_STOP, false) == true
            _isRunning.value = false
            _activeRoomLabel.value = null
            releaseLocks()
            if (!programmaticStop) {
                val callback = onStopRequestedCallback
                onStopRequestedCallback = null
                callback?.invoke()
            } else {
                onStopRequestedCallback = null
            }
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val roomLabel = intent?.getStringExtra(EXTRA_ROOM_LABEL)?.takeIf { it.isNotBlank() }
            ?: "نشست بازی محلی جمع‌بازی"
        val peerCount = intent?.getIntExtra(EXTRA_PEER_COUNT, 1)?.coerceAtLeast(1) ?: 1

        val notification = buildOngoingNotification(roomLabel, peerCount)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        } else {
            0
        }
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
            acquireLocks()
            _isRunning.value = true
            _activeRoomLabel.value = roomLabel
            START_NOT_STICKY
        } catch (_: RuntimeException) {
            // Handles ForegroundServiceStartNotAllowedException (API 31+) and SecurityException gracefully
            releaseLocks()
            _isRunning.value = false
            _activeRoomLabel.value = null
            stopSelf()
            START_NOT_STICKY
        }
    }

    override fun onDestroy() {
        releaseLocks()
        _isRunning.value = false
        _activeRoomLabel.value = null
        onStopRequestedCallback = null
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun acquireLocks() {
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wm != null && wifiLock == null) {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "JamBazi:SessionWifiLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
        runCatching {
            val pm = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm != null && wakeLock == null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "JamBazi:SessionWakeLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                // Bounded 30-minute partial wake lock prevents indefinite battery drain if orphaned.
                wakeLock?.acquire(MAX_WAKE_LOCK_MS)
            }
        }
    }

    private fun releaseLocks() {
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
        wifiLock = null
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "کانال نشست بازی جمع‌بازی",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "حفظ اتصال وای‌فای محلی، هات‌اسپات یا رله امن در طول بازی گروهی جمع‌بازی"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildOngoingNotification(roomLabel: String, peerCount: Int): Notification {
        val stopIntent = buildStopIntent(this)
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val stopPendingIntent = PendingIntent.getService(
            this,
            STOP_ACTION_REQUEST_CODE,
            stopIntent,
            pendingFlags
        )
        val contentPendingIntent = packageManager.getLaunchIntentForPackage(packageName)?.let { launchIntent ->
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            PendingIntent.getActivity(this, CONTENT_ACTION_REQUEST_CODE, launchIntent, pendingFlags)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_jambazi)
            .setContentTitle("جمع‌بازی — نشست فعال")
            .setContentText("$roomLabel ($peerCount دستگاه متصل)")
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "پایان نشست", stopPendingIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID: String = "jambazi_offline_session_channel"
        const val NOTIFICATION_ID: Int = 7001
        const val ACTION_START_SESSION: String = "com.example.session.ACTION_START_SESSION"
        const val ACTION_STOP_SESSION: String = "com.example.session.ACTION_STOP_SESSION"
        const val EXTRA_ROOM_LABEL: String = "extra_room_label"
        const val EXTRA_PEER_COUNT: String = "extra_peer_count"
        const val EXTRA_PROGRAMMATIC_STOP: String = "extra_programmatic_stop"
        private const val STOP_ACTION_REQUEST_CODE: Int = 7002
        private const val CONTENT_ACTION_REQUEST_CODE: Int = 7003
        private const val MAX_WAKE_LOCK_MS: Long = 30L * 60L * 1_000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _activeRoomLabel = MutableStateFlow<String?>(null)
        val activeRoomLabel: StateFlow<String?> = _activeRoomLabel.asStateFlow()

        /**
         * Strong volatile callback invoked once when the user taps "پایان نشست" on the ongoing
         * notification. Cleared automatically on `ACTION_STOP_SESSION`, `onDestroy()`, and
         * [JamBaziSessionManager.stopForegroundService] to prevent premature GC and static leaks.
         */
        @Volatile
        var onStopRequestedCallback: (() -> Unit)? = null

        fun buildStartIntent(
            context: Context,
            roomLabel: String,
            peerCount: Int = 1
        ): Intent = Intent(context, JamBaziSessionForegroundService::class.java).apply {
            action = ACTION_START_SESSION
            putExtra(EXTRA_ROOM_LABEL, roomLabel)
            putExtra(EXTRA_PEER_COUNT, peerCount)
        }

        fun buildStopIntent(context: Context): Intent =
            Intent(context, JamBaziSessionForegroundService::class.java).apply {
                action = ACTION_STOP_SESSION
            }

        fun buildProgrammaticStopIntent(context: Context): Intent =
            buildStopIntent(context).apply {
                putExtra(EXTRA_PROGRAMMATIC_STOP, true)
            }
    }
}
