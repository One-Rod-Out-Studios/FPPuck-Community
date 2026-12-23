package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementsTest {
    private fun byId(id: String) = Achievements.ALL.single { it.id == id }

    @Test
    fun tenDistinctAchievementsWithDistinctArtwork() {
        assertEquals(10, Achievements.ALL.size)
        assertEquals(10, Achievements.ALL.map { it.id }.toSet().size)
        assertEquals(10, Achievements.ALL.map { it.icon }.toSet().size)
    }

    @Test
    fun emptyStateUnlocksNothing() {
        assertEquals(0, Achievements.unlockedCount(AchievementState()))
    }

    @Test
    fun thresholdsUnlockAtGoal() {
        assertFalse(byId("bench_boss").unlocked(AchievementState(favoriteTeams = 4)))
        assertTrue(byId("bench_boss").unlocked(AchievementState(favoriteTeams = 5)))
        assertFalse(byId("film_room").unlocked(AchievementState(gameDetailsOpened = 9)))
        assertTrue(byId("film_room").unlocked(AchievementState(gameDetailsOpened = 10)))
        assertTrue(byId("league_tour").unlocked(AchievementState(teamsViewed = Achievements.LEAGUE_TEAMS)))
        assertTrue(byId("iron_man").unlocked(AchievementState(streakDays = 7)))
        assertTrue(byId("puck_drop_pro").unlocked(AchievementState(allPuckDropsOn = true)))
        assertTrue(byId("road_ahead").unlocked(AchievementState(roadmapOpened = true)))
    }

    @Test
    fun progressIsClampedToGoal() {
        assertEquals(5, byId("press_box").current(AchievementState(newsRead = 40)))
    }

    @Test
    fun everythingUnlocked() {
        val all = AchievementState(5, 1, 10, 17, 3, 5, 7, true, true)
        assertEquals(10, Achievements.unlockedCount(all))
    }
}
