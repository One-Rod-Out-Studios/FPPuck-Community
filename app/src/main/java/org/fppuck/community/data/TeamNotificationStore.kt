package org.fppuck.community.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import org.fppuck.community.BuildConfig
import java.util.Locale

/**
 * Per-team alert switches (#003). A team with no saved choice follows its
 * favorite status, so existing users keep alerts for their favorites. A saved
 * choice wins either way: mute a favorite, or follow a team you have not
 * favorited. The team's FCM topic follows the effective switch.
 */
object TeamNotificationStore {
    private const val PREFS_FILE = "fppuck_team_notifications"
    private const val TOPIC_PREFIX = "fppuck_team_"
    private const val KEY_PREFIX = "on_"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    private fun normalize(abbreviation: String) = abbreviation.trim().uppercase(Locale.ROOT)

    /** Pure rule: a saved choice wins, otherwise favorites are on. */
    fun effective(saved: Boolean?, isFavorite: Boolean): Boolean = saved ?: isFavorite

    fun isEnabled(context: Context, abbreviation: String): Boolean {
        val key = KEY_PREFIX + normalize(abbreviation)
        val p = prefs(context)
        val saved = if (p.contains(key)) p.getBoolean(key, false) else null
        val favorites = FavoriteTeamsStore.load(context).map(::normalize)
        return effective(saved, normalize(abbreviation) in favorites)
    }

    /** Teams whose alerts are on, from the league list plus any saved choices. */
    fun enabledTeams(context: Context): Set<String> {
        val saved = prefs(context).all.keys.filter { it.startsWith(KEY_PREFIX) }.map { it.removePrefix(KEY_PREFIX) }
        val candidates = sampleTeams.map { it.abbreviation } + FavoriteTeamsStore.load(context) + saved
        return candidates.map(::normalize).filter { isEnabled(context, it) }.toSet()
    }

    fun setEnabled(context: Context, abbreviation: String, enabled: Boolean) {
        appContext = context.applicationContext
        prefs(context).edit().putBoolean(KEY_PREFIX + normalize(abbreviation), enabled).apply()
        applyTopic(abbreviation, enabled)
    }

    /** Re-applies every team's topic, e.g. after start-up or an account sync. */
    fun sync(context: Context) {
        if (!BuildConfig.PUSH_ENABLED) return
        org.fppuck.community.notifications.PushTopics.resyncAll(context)
    }

    /** Called when a team's favorite status changes. */
    fun refresh(context: Context, abbreviation: String) {
        appContext = context.applicationContext
        applyTopic(abbreviation, isEnabled(context, abbreviation))
    }

    private fun applyTopic(abbreviation: String, enabled: Boolean) {
        if (!BuildConfig.PUSH_ENABLED) return
        org.fppuck.community.notifications.PushTopics.apply(appContext ?: return, TOPIC_PREFIX + normalize(abbreviation), enabled)
    }

    private var appContext: Context? = null

    /** Every team topic as Firebase tasks, so a full sync can be confirmed together. */
    fun topicTasks(context: Context): List<com.google.android.gms.tasks.Task<Void>> {
        appContext = context.applicationContext
        val enabled = enabledTeams(context)
        val known = (sampleTeams.map { it.abbreviation } + enabled).map(::normalize).toSet()
        val messaging = FirebaseMessaging.getInstance()
        return known.map { if (it in enabled) messaging.subscribeToTopic(TOPIC_PREFIX + it) else messaging.unsubscribeFromTopic(TOPIC_PREFIX + it) }
    }
}
