package org.fppuck.community.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import org.fppuck.community.notifications.AlertPreferences
import java.time.LocalDate
import java.util.Locale

/** Device-local counters behind [Achievements]. */
object AchievementProgress {
    private const val PREFS_FILE = "fppuck_achievements"
    private const val KEY_GAME_DETAILS = "game_details_opened"
    private const val KEY_TEAMS_VIEWED = "teams_viewed"
    private const val KEY_LIVE_GAMES = "live_games_viewed"
    private const val KEY_NEWS_READ = "news_read_ids"
    private const val KEY_ROADMAP = "roadmap_opened"
    private const val KEY_LAST_OPEN_DAY = "last_open_epoch_day"
    private const val KEY_STREAK = "streak_days"
    private const val MAX_TRACKED_IDS = 200

    /** Bumped on every change so the Achievements page recomposes. */
    val revision = mutableIntStateOf(0)

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    /**
     * Consecutive-day streak. Days are epoch days (LocalDate.toEpochDay), so a
     * second open on the same day keeps the streak and a skipped day resets it.
     */
    fun nextStreak(lastDay: Long?, today: Long, current: Int): Int = when {
        lastDay == null -> 1
        today == lastDay -> current.coerceAtLeast(1)
        today == lastDay + 1 -> current + 1
        else -> 1
    }

    fun recordAppOpen(context: Context, today: LocalDate = LocalDate.now()) {
        val p = prefs(context)
        val day = today.toEpochDay()
        val last = if (p.contains(KEY_LAST_OPEN_DAY)) p.getLong(KEY_LAST_OPEN_DAY, 0) else null
        val streak = nextStreak(last, day, p.getInt(KEY_STREAK, 0))
        p.edit().putLong(KEY_LAST_OPEN_DAY, day).putInt(KEY_STREAK, streak).apply()
        revision.intValue++
    }

    fun recordGameDetails(context: Context) {
        val p = prefs(context)
        p.edit().putInt(KEY_GAME_DETAILS, p.getInt(KEY_GAME_DETAILS, 0) + 1).apply()
        revision.intValue++
    }

    fun recordTeamViewed(context: Context, abbreviation: String) =
        addToSet(context, KEY_TEAMS_VIEWED, abbreviation.trim().uppercase(Locale.ROOT))

    /** [gameKey] keeps one live game from counting more than once. */
    fun recordLiveGame(context: Context, gameKey: String) = addToSet(context, KEY_LIVE_GAMES, gameKey)

    fun recordNewsRead(context: Context, headlineId: String) = addToSet(context, KEY_NEWS_READ, headlineId)

    fun recordRoadmapOpened(context: Context) {
        val p = prefs(context)
        if (!p.getBoolean(KEY_ROADMAP, false)) {
            p.edit().putBoolean(KEY_ROADMAP, true).apply()
            revision.intValue++
        }
    }

    private fun addToSet(context: Context, key: String, value: String) {
        if (value.isBlank()) return
        val p = prefs(context)
        val current = p.getStringSet(key, emptySet()).orEmpty()
        if (value in current || current.size >= MAX_TRACKED_IDS) return
        p.edit().putStringSet(key, current + value).apply()
        revision.intValue++
    }

    fun state(context: Context): AchievementState {
        val p = prefs(context)
        return AchievementState(
            favoriteTeams = FavoriteTeamsStore.load(context).size,
            favoritePlayers = FavoritePlayersStore.load(context).size,
            gameDetailsOpened = p.getInt(KEY_GAME_DETAILS, 0),
            teamsViewed = p.getStringSet(KEY_TEAMS_VIEWED, emptySet()).orEmpty().size,
            liveGamesViewed = p.getStringSet(KEY_LIVE_GAMES, emptySet()).orEmpty().size,
            newsRead = p.getStringSet(KEY_NEWS_READ, emptySet()).orEmpty().size,
            streakDays = p.getInt(KEY_STREAK, 0),
            allPuckDropsOn = AlertPreferences.isEnabled(context) && AlertPreferences.isAllPucksEnabled(context),
            roadmapOpened = p.getBoolean(KEY_ROADMAP, false),
        )
    }
}
