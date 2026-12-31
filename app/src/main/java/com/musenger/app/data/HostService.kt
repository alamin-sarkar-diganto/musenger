package com.musenger.app.data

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Background keep-alive (v0.4.1): while the guest invite host or the group
 * loop is active, Musenger runs a foreground service with an honest
 * persistent notification so Android does not kill it quickly in the
 * background. Limits, honestly: OEM battery managers can still kill it,
 * force-stop stops everything, and the battery-optimization exemption is
 * the user's choice (requested in-app, never forced).
 */
object KeepAlive {
    private var appContext: Context? = null
    var running by mutableStateOf(false); internal set

    fun init(context: Context) { appContext = context.applicationContext }

    /** Send/reply work that must survive minimizing (v0.4.3). */
    fun hasPendingWork(): Boolean = Store.executions.any {
        it.state == "QUEUED" || it.state == "RETRY_WAIT" ||
            it.state.startsWith("SENDING") || it.state == "SENT_WAITING_REPLY"
    }

    /** Start the foreground service if hosting/loop/send work exists. Safe to call often. */
    fun ensure() {
        val c = appContext ?: return
        if (GuestHost.status == GuestHost.Status.OFF && Store.activeLoopConvs.isEmpty() &&
            !hasPendingWork()
        ) return
        runCatching {
            val intent = Intent(c, HostService::class.java)
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(intent) else c.startService(intent)
        }
    }

    fun batteryExempt(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) ?: false
}

class HostService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    @Volatile private var watching = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // Restart recovery: a sticky restart must rebuild host state itself.
        Persistence.init(this)
        GuestHost.init(this)
        KeepAlive.init(this)
        KeepAlive.running = true
        startForegroundWithNotification()
        acquireWakeLock()
        watchLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundWithNotification()
        acquireWakeLock()
        return START_STICKY
    }

    override fun onDestroy() {
        watching = false
        KeepAlive.running = false
        runCatching { wakeLock?.release() }
        wakeLock = null
        super.onDestroy()
    }

    private fun startForegroundWithNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager?.createNotificationChannel(
                NotificationChannel(CHANNEL, "Background hosting", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Keeps Musenger hosting the guest invite / group loop" },
            )
        }
        val open = packageManager.getLaunchIntentForPackage(packageName)
        val tap = open?.let {
            PendingIntent.getActivity(this, 1, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val hosting = GuestHost.status != GuestHost.Status.OFF
        @Suppress("DEPRECATION")
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL)
            else Notification.Builder(this)
        val notification = builder
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("Musenger running in background")
            .setContentText(
                if (hosting) "Hosting the guest invite from this phone"
                else "Group conversation loop is active",
            )
            .setContentIntent(tap)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "musenger:host").apply {
            setReferenceCounted(false)
            acquire(30 * 60 * 1000L) // bounded; renewed by watchLoop while work exists
        }
    }

    /** Stop honestly when neither hosting nor loop work remains. */
    private fun watchLoop() {
        if (watching) return
        watching = true
        Thread({
            while (watching) {
                Thread.sleep(20_000)
                val hosting = GuestHost.status != GuestHost.Status.OFF
                val loopWork = Store.activeLoopConvs.isNotEmpty() ||
                    Store.executions.any {
                        it.state == "QUEUED" || it.state == "RETRY_WAIT" ||
                            it.state.startsWith("SENDING") || it.state == "SENT_WAITING_REPLY"
                    }
                if (!hosting && !loopWork) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }
                acquireWakeLock()
                // v0.4.3: while backgrounded, keep session pages resumed so
                // queued sends/replies keep moving (see SessionWebView).
                ReplyEngine.keepSessionsAwake()
            }
        }, "musenger-host-watch").apply { isDaemon = true }.start()
    }

    companion object {
        private const val CHANNEL = "background_hosting"
        private const val NOTIFICATION_ID = 4101
    }
}
