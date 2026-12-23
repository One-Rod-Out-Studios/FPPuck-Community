package org.fppuck.community.data

import androidx.annotation.DrawableRes
import org.fppuck.community.R

/**
 * Local, device-only achievements. Every rule reads counters the app already
 * keeps (see [AchievementProgress]); nothing is sent to a server.
 */
data class AchievementState(
    val favoriteTeams: Int = 0,
    val favoritePlayers: Int = 0,
    val gameDetailsOpened: Int = 0,
    val teamsViewed: Int = 0,
    val liveGamesViewed: Int = 0,
    val newsRead: Int = 0,
    val streakDays: Int = 0,
    val allPuckDropsOn: Boolean = false,
    val roadmapOpened: Boolean = false,
)

data class Achievement(
    val id: String,
    val title: String,
    val criteria: String,
    @DrawableRes val icon: Int,
    /** Target for the progress bar; 1 for yes/no achievements. */
    val goal: Int,
    val progress: (AchievementState) -> Int,
) {
    fun current(state: AchievementState): Int = progress(state).coerceIn(0, goal)
    fun unlocked(state: AchievementState): Boolean = progress(state) >= goal
}

object Achievements {
    /** Number of FPHL clubs; League Tour needs every team page opened once. */
    const val LEAGUE_TEAMS = 17

    val ALL: List<Achievement> = listOf(
        Achievement("first_favorite", "First Favorite", "Add a favorite team.",
            R.drawable.badge_first_favorite, 1) { it.favoriteTeams },
        Achievement("bench_boss", "Bench Boss", "Follow 5 favorite teams.",
            R.drawable.badge_bench_boss, 5) { it.favoriteTeams },
        Achievement("fan_favorite", "Fan Favorite", "Add a favorite player.",
            R.drawable.badge_fan_favorite, 1) { it.favoritePlayers },
        Achievement("film_room", "Film Room", "Open 10 game details.",
            R.drawable.badge_film_room, 10) { it.gameDetailsOpened },
        Achievement("league_tour", "League Tour", "Visit all $LEAGUE_TEAMS team pages.",
            R.drawable.badge_league_tour, LEAGUE_TEAMS) { it.teamsViewed },
        Achievement("live_wire", "Live Wire", "Watch 3 different games while they are live.",
            R.drawable.badge_live_wire, 3) { it.liveGamesViewed },
        Achievement("press_box", "Press Box", "Read 5 news headlines.",
            R.drawable.badge_press_box, 5) { it.newsRead },
        Achievement("iron_man", "Iron Man", "Open FPPuck 7 days in a row.",
            R.drawable.badge_iron_man, 7) { it.streakDays },
        Achievement("puck_drop_pro", "Puck Drop Pro", "Turn on alerts for every puck drop.",
            R.drawable.badge_puck_drop_pro, 1) { if (it.allPuckDropsOn) 1 else 0 },
        Achievement("road_ahead", "Road Ahead", "Open the Development Roadmap.",
            R.drawable.badge_road_ahead, 1) { if (it.roadmapOpened) 1 else 0 },
    )

    fun unlockedCount(state: AchievementState): Int = ALL.count { it.unlocked(state) }
}
