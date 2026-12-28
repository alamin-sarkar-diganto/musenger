package com.musenger.app.data

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import com.musenger.app.model.Conversation

/** Local notifications for agent replies. Works only while the app process is alive. */
object Notify {
    private const val CHANNEL = "replies"
    private var context: Context? = null
    var foreground = false

    fun init(c: Context) {
        context = c.applicationContext
        if (Build.VERSION.SDK_INT >= 26) {
            c.getSystemService(NotificationManager::class.java)
                ?.createNotificationChannel(NotificationChannel(CHANNEL, "Replies", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun reply(conversation: Conversation, sender: String, body: String, mentionsMe: Boolean) {
        val c = context ?: return
        if (foreground || conversation.muted) return
        if (conversation.isGroup) {
            if (conversation.mentionsOnly && !mentionsMe) return
            if (!AppPrefs.notifyGroup && !(mentionsMe && AppPrefs.notifyMentions)) return
        } else if (!AppPrefs.notifyDirect) return

        val open = c.packageManager.getLaunchIntentForPackage(c.packageName) ?: return
        val tap = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, CHANNEL) else Notification.Builder(c)
        builder.setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(if (AppPrefs.preview == 2) "Musenger" else sender)
            .setContentText(if (AppPrefs.preview == 0) body.take(200) else "New message")
            .setContentIntent(tap)
            .setAutoCancel(true)
            .setVisibility(if (AppPrefs.preview == 0) Notification.VISIBILITY_PRIVATE else Notification.VISIBILITY_PUBLIC)
        runCatching { c.getSystemService(NotificationManager::class.java)?.notify(conversation.id.hashCode(), builder.build()) }
    }
}
