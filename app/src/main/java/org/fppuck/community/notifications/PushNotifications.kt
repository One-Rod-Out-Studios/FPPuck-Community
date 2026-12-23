package org.fppuck.community.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.firebase.messaging.FirebaseMessaging
import org.fppuck.community.BuildConfig

const val FPPUCK_NOTIFICATION_CHANNEL_ID =
    "favorite_team_updates"

fun createFppuckNotificationChannel(
    context: Context
) {

    val notificationManager =
        context.getSystemService(
            NotificationManager::class.java
        )

    val channel =
        NotificationChannel(
            FPPUCK_NOTIFICATION_CHANNEL_ID,
            "Favorite Team Updates",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {

            description =
                "Game starts, goals, score changes, and finals for favorite teams."

            enableVibration(
                true
            )
        }

    notificationManager.createNotificationChannel(
        channel
    )
}

@Composable
fun PushNotificationSetup() {
    if (!BuildConfig.PUSH_ENABLED) return

    val context =
        LocalContext.current

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts.RequestPermission()
        ) { granted ->
            Log.d("FPPuckFCM", "Notification permission granted=$granted")
        }

    LaunchedEffect(Unit) {

        createFppuckNotificationChannel(
            context
        )

        FirebaseMessaging
            .getInstance()
            .token
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Log.d("FPPuckFCM", "FCM token ready")
                    /*
                     * Re-apply every alert sign-up and confirm it; anything that fails
                     * is retried until Firebase confirms it.
                     */
                    PushTopics.resyncAll(context)
                } else {
                    Log.e("FPPuckFCM", "Unable to get FCM token.", task.exception)
                    PushTopics.failed(context)
                }
            }

        /* First open: ask once up front. Turning on any alert later asks again if needed. */
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationAccess.permissionGranted(context) &&
            !NotificationAccess.askedBefore(context)
        ) {
            NotificationAccess.markAsked(context)
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        PushTopics.resyncIfPending(context)
    }
}
