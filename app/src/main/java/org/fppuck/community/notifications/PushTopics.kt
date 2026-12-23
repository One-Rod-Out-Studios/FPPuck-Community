package org.fppuck.community.notifications

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import org.fppuck.community.BuildConfig
import org.fppuck.community.data.TeamNotificationStore
import java.util.concurrent.atomic.AtomicInteger

enum class SignupStatus { UNKNOWN, WORKING, CONFIRMED, RETRYING }

/**
 * Alert sign-ups (FCM topic subscriptions) with confirmation. Every change is checked; if
 * any fails, a full re-sync is retried with growing gaps, and again the next time FPPuck
 * opens or comes back to the screen, until Firebase confirms all of them.
 */
object PushTopics {
    private const val PREFS = "fppuck_topic_sync"
    private const val PENDING = "pending"
    private const val CONFIRMED_AT = "confirmed_at"
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val attempt = AtomicInteger(0)
    private var scheduled = false

    val status = mutableStateOf(SignupStatus.UNKNOWN)

    /** Gaps between in-app retries: 15 s, 1 min, 5 min, then every 15 min while open. */
    fun retryDelayMs(attempt: Int): Long = when (attempt) {
        0 -> 15_000L
        1 -> 60_000L
        2 -> 300_000L
        else -> 900_000L
    }

    fun isPending(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(PENDING, false)

    private fun setPending(context: Context, pending: Boolean) {
        val edit = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(PENDING, pending)
        if (!pending) edit.putLong(CONFIRMED_AT, System.currentTimeMillis())
        edit.apply()
    }

    /** One topic change from a switch. A failure queues a full re-sync. */
    fun apply(context: Context, topic: String, subscribe: Boolean) {
        if (!BuildConfig.PUSH_ENABLED) return
        val app = context.applicationContext
        val messaging = FirebaseMessaging.getInstance()
        val task = if (subscribe) messaging.subscribeToTopic(topic) else messaging.unsubscribeFromTopic(topic)
        task.addOnCompleteListener {
            if (!it.isSuccessful) {
                Log.e("FPPuckFCM", "Topic update failed for $topic", it.exception)
                failed(app)
            }
        }
    }

    /** Every team topic plus All puck drops, confirmed together. */
    fun resyncAll(context: Context) {
        if (!BuildConfig.PUSH_ENABLED) return
        val app = context.applicationContext
        status.value = SignupStatus.WORKING
        val tasks: List<Task<Void>> = runCatching {
            TeamNotificationStore.topicTasks(app) + AlertPreferences.allPucksTask(app)
        }.getOrElse {
            Log.e("FPPuckFCM", "Topic sync could not start", it); failed(app); return
        }
        Tasks.whenAllComplete(tasks).addOnCompleteListener { done ->
            val ok = done.isSuccessful && done.result.all { it.isSuccessful }
            if (ok) {
                attempt.set(0)
                setPending(app, false)
                status.value = SignupStatus.CONFIRMED
                Log.d("FPPuckFCM", "All alert sign-ups confirmed (${tasks.size})")
            } else {
                failed(app)
            }
        }
    }

    /** Called when FPPuck opens or returns: re-syncs if an earlier sign-up never confirmed. */
    fun resyncIfPending(context: Context) {
        if (BuildConfig.PUSH_ENABLED && isPending(context) && status.value != SignupStatus.WORKING) resyncAll(context)
    }

    fun failed(context: Context) {
        val app = context.applicationContext
        setPending(app, true)
        status.value = SignupStatus.RETRYING
        if (scheduled) return
        scheduled = true
        val delay = retryDelayMs(attempt.getAndIncrement())
        Log.w("FPPuckFCM", "Alert sign-up not confirmed; retrying in ${delay / 1000}s")
        handler.postDelayed({ scheduled = false; resyncAll(app) }, delay)
    }
}
