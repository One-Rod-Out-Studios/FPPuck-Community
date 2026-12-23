package org.fppuck.community.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import org.fppuck.community.MainActivity
import org.fppuck.community.R

class FppuckMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FPPuckFCM", "FCM token refreshed")
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        if (!AlertPreferences.shouldDeliver(
                this,
                remoteMessage.data["type"],
                remoteMessage.data["scheduledStartUtc"],
                remoteMessage.data["away"],
                remoteMessage.data["home"],
            )
        ) return

        createFppuckNotificationChannel(this)
        val title = remoteMessage.notification?.title ?: remoteMessage.data["title"] ?: "FPPuck"
        val body = remoteMessage.notification?.body ?: remoteMessage.data["body"] ?: return
        val gameKey = remoteMessage.data["gameKey"]
        val sourceTime = try {
            NotificationEventOrder.sourceTime(remoteMessage.data["observedAt"], System.currentTimeMillis())
        } catch (_: IllegalArgumentException) {
            Log.w("FPPuckFCM", "Ignored notification with invalid source timestamp")
            return
        }
        showNotification(title, body, gameKey, remoteMessage.data["eventId"], sourceTime)
    }

    private fun showNotification(title: String, body: String, gameKey: String?, eventId: String?, sourceTime: Long?) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) return

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!gameKey.isNullOrBlank()) putExtra("gameKey", gameKey)
        }
        // Unique PendingIntents: otherwise later game notifications overwrite older taps.
        val requestCode = (eventId ?: gameKey ?: title).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            this, requestCode, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = Notification.Builder(this, FPPUCK_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent).setAutoCancel(true)
            .setCategory(Notification.CATEGORY_EVENT)
        if (sourceTime != null) builder.setWhen(sourceTime).setShowWhen(true)
        val notice = builder.build()
        val manager = getSystemService(NotificationManager::class.java)
        synchronized(NotificationEventOrder) {
            val trackedGame = gameKey?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}_[A-Z]{3}_[A-Z]{3}")) }
            val order = getSharedPreferences("fppuck_notification_order", MODE_PRIVATE)
            val previous = trackedGame?.takeIf { order.contains(it) }?.let { order.getLong(it, 0) }
            if (!NotificationEventOrder.shouldDisplay(sourceTime, previous)) return
            manager.notify(requestCode, notice)
            if (trackedGame != null && sourceTime != null) {
                val edit = order.edit()
                if (!order.contains(trackedGame)) {
                    order.all.entries.filter { it.value is Long }.sortedBy { it.value as Long }
                        .take((order.all.size - 127).coerceAtLeast(0)).forEach { edit.remove(it.key) }
                }
                if (!edit.putLong(trackedGame, sourceTime).commit()) {
                    Log.w("FPPuckFCM", "Notification order checkpoint could not be saved")
                }
            }
        }
    }
}
