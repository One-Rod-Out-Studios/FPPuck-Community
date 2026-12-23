package org.fppuck.community.notifications

import android.content.Context
import java.time.Instant
import java.time.format.DateTimeParseException
import org.fppuck.community.data.TeamNotificationStore
import com.google.firebase.messaging.FirebaseMessaging
import org.fppuck.community.BuildConfig
import java.util.Locale

object AlertPreferences {
    const val PREFS_FILE = "fppuck_alert_choices"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    object AlertEvent {
        const val PREGAME_REMINDER = "pregame_reminder"
        const val GAME_LIVE = "game_live"
        const val GOAL = "goal"
        const val SCORE_UPDATE = "score_update"
        const val FINAL = "final"
        const val BACKEND_TEST = "backend_test"
        const val ALL_PUCK_DROPS = "all_puck_drops"

        val ALL = listOf(PREGAME_REMINDER, GOAL, SCORE_UPDATE, FINAL)
        val SUPPORTED = ALL + GAME_LIVE
    }

    fun isEnabled(context: Context): Boolean {
        return prefs(context).getBoolean("master_enabled", true)
    }

    fun isAllPucksEnabled(context: Context): Boolean {
        return prefs(context).getBoolean("opt_in_" + AlertEvent.ALL_PUCK_DROPS, false)
    }

    /** Topic the Watcher also targets with every puck-drop reminder (#009). */
    const val ALL_PUCK_DROPS_TOPIC = "fppuck_all_puck_drops"

    fun setAllPucksEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("opt_in_" + AlertEvent.ALL_PUCK_DROPS, enabled).apply()
        syncAllPucksTopic(context)
    }

    fun syncAllPucksTopic(context: Context) {
        if (!BuildConfig.PUSH_ENABLED) return
        PushTopics.apply(context, ALL_PUCK_DROPS_TOPIC, isAllPucksEnabled(context))
    }

    fun allPucksTask(context: Context): com.google.android.gms.tasks.Task<Void> {
        val messaging = FirebaseMessaging.getInstance()
        return if (isAllPucksEnabled(context)) messaging.subscribeToTopic(ALL_PUCK_DROPS_TOPIC)
        else messaging.unsubscribeFromTopic(ALL_PUCK_DROPS_TOPIC)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("master_enabled", enabled).apply()
    }

    fun isOptIn(context: Context, event: String): Boolean {
        if (event !in AlertEvent.SUPPORTED) return false
        val p = prefs(context)
        return when (event) {
            AlertEvent.PREGAME_REMINDER -> p.getBoolean("opt_in_" + AlertEvent.PREGAME_REMINDER, p.getBoolean("opt_in_" + AlertEvent.GAME_LIVE, true))
            else -> p.getBoolean("opt_in_" + event, true)
        }
    }

    fun setOptIn(context: Context, event: String, enabled: Boolean) {
        if (event in AlertEvent.SUPPORTED) {
            prefs(context).edit().putBoolean("opt_in_" + event, enabled).apply()
        }
    }

    fun snapshot(context: Context): Map<String, Boolean> {
        val p = prefs(context)
        return AlertEvent.SUPPORTED.associateWith { event ->
            when (event) {
                AlertEvent.PREGAME_REMINDER -> p.getBoolean("opt_in_" + AlertEvent.PREGAME_REMINDER, p.getBoolean("opt_in_" + AlertEvent.GAME_LIVE, true))
                else -> p.getBoolean("opt_in_" + event, true)
            }
        }
    }

    fun shouldDeliver(choices: Map<String, Boolean>, event: String?, enabled: Boolean = true, scheduledStartUtc: String? = null, now: Instant = Instant.now()): Boolean {
        if (!enabled) return false
        if (event == AlertEvent.BACKEND_TEST) return true
        if (event == null || event !in AlertEvent.SUPPORTED) return false
        if (event == AlertEvent.PREGAME_REMINDER) {
            val pregameChoice = choices[AlertEvent.PREGAME_REMINDER] ?: choices[AlertEvent.GAME_LIVE] ?: true
            if (!pregameChoice) return false
            if (scheduledStartUtc == null) return false
            try {
                val start = Instant.parse(scheduledStartUtc)
                return start.isAfter(now)
            } catch (_: DateTimeParseException) {
                return false
            }
        }
        if (event == AlertEvent.GAME_LIVE) {
            return choices[AlertEvent.GAME_LIVE] ?: false
        }
        return choices[event] ?: true
    }

    fun shouldDeliver(context: Context, event: String?, scheduledStartUtc: String? = null): Boolean {
        return shouldDeliver(snapshot(context), event, isEnabled(context), scheduledStartUtc)
    }

    /**
     * Pure team filter for a game alert (#003, #009). Alerts with no teams
     * (diagnostics, older payloads) pass. A puck-drop reminder passes for any
     * game when All puck drops is on; everything else needs one of the two
     * teams switched on.
     */
    fun teamAllowed(
        event: String?,
        away: String?,
        home: String?,
        enabledTeams: Set<String>,
        allPuckDrops: Boolean,
    ): Boolean {
        if (event == AlertEvent.BACKEND_TEST) return true
        val teams = listOfNotNull(away, home).map { it.trim().uppercase(Locale.ROOT) }.filter { it.isNotEmpty() }
        if (teams.isEmpty()) return true
        if (event == AlertEvent.PREGAME_REMINDER && allPuckDrops) return true
        return teams.any { it in enabledTeams }
    }

    /** Full decision for an incoming push: master switch, event switch, then teams. */
    fun shouldDeliverGameAlert(
        choices: Map<String, Boolean>,
        event: String?,
        enabled: Boolean,
        scheduledStartUtc: String?,
        away: String?,
        home: String?,
        enabledTeams: Set<String>,
        allPuckDrops: Boolean,
        now: Instant = Instant.now(),
    ): Boolean {
        if (!enabled) return false
        if (!teamAllowed(event, away, home, enabledTeams, allPuckDrops)) return false
        val forcedPuckDrop = allPuckDrops && event == AlertEvent.PREGAME_REMINDER
        val effectiveChoices = if (forcedPuckDrop) choices + (AlertEvent.PREGAME_REMINDER to true) else choices
        return shouldDeliver(effectiveChoices, event, enabled, scheduledStartUtc, now)
    }

    fun shouldDeliver(context: Context, event: String?, scheduledStartUtc: String?, away: String?, home: String?): Boolean =
        shouldDeliverGameAlert(
            snapshot(context), event, isEnabled(context), scheduledStartUtc, away, home,
            TeamNotificationStore.enabledTeams(context), isAllPucksEnabled(context),
        )

    fun resetToDefaults(context: Context) {
        prefs(context).edit().clear().apply()
    }

    fun recordedEntryCount(context: Context): Int {
        return prefs(context).all.size
    }
}
