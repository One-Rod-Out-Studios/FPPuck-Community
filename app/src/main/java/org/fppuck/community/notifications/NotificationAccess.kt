package org.fppuck.community.notifications

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** What to do when someone turns an alert on while Android may be blocking FPPuck. */
enum class AccessAction { NONE, REQUEST, OPEN_SETTINGS }

object NotificationAccess {
    internal const val PREFS = "fppuck_notification_preferences"
    internal const val ASKED_KEY = "notification_permission_asked"

    /**
     * Pure rule. Android shows the permission prompt only until someone has said no twice
     * (or turned FPPuck off in Settings); after that the request returns "denied" instantly,
     * so the only way forward is FPPuck's notification settings.
     */
    fun action(sdk: Int, notificationsEnabled: Boolean, permissionGranted: Boolean,
               askedBefore: Boolean, showRationale: Boolean): AccessAction = when {
        notificationsEnabled -> AccessAction.NONE
        sdk >= 33 && !permissionGranted && (!askedBefore || showRationale) -> AccessAction.REQUEST
        else -> AccessAction.OPEN_SETTINGS
    }

    /** True when FPPuck can actually show alerts: app notifications and the alert channel are on. */
    fun enabled(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val channel = context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(FPPUCK_NOTIFICATION_CHANNEL_ID)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun permissionGranted(context: Context): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun askedBefore(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ASKED_KEY, false)

    fun markAsked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ASKED_KEY, true).apply()
    }

    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    internal fun Context.activity(): Activity? {
        var c: Context? = this
        while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
        return null
    }

    fun nextAction(context: Context): AccessAction {
        val activity = context.activity()
        val rationale = Build.VERSION.SDK_INT >= 33 && activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
        return action(Build.VERSION.SDK_INT, enabled(context), permissionGranted(context), askedBefore(context), rationale)
    }
}

class NotificationAccessState internal constructor(
    enabled: Boolean,
    private val onEnsure: () -> Unit,
) {
    var enabled by mutableStateOf(enabled)
        internal set
    /** Ask for permission, or open FPPuck's notification settings when Android won't ask. */
    fun ensure() = onEnsure()
}

/** Tracks whether Android lets FPPuck notify, refreshed whenever the screen comes back. */
@Composable
fun rememberNotificationAccess(): NotificationAccessState {
    val context = LocalContext.current
    lateinit var state: NotificationAccessState
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        state.enabled = NotificationAccess.enabled(context)
        if (state.enabled) PushTopics.resyncAll(context)
    }
    state = remember {
        NotificationAccessState(NotificationAccess.enabled(context)) {
            when (NotificationAccess.nextAction(context)) {
                AccessAction.NONE -> Unit
                AccessAction.REQUEST -> {
                    NotificationAccess.markAsked(context)
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                AccessAction.OPEN_SETTINGS -> NotificationAccess.openSettings(context)
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state.enabled = NotificationAccess.enabled(context) }
    return state
}
