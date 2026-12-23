package org.fppuck.community.notifications

import org.fppuck.community.data.TeamNotificationStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TeamAlertFilterTest {
    private val now = Instant.parse("2026-12-21T23:50:00Z")
    private val start = "2026-12-22T00:05:00Z"
    private val defaults = AlertPreferences.AlertEvent.ALL.associateWith { true }

    @Test
    fun savedChoiceBeatsFavoriteDefault() {
        assertTrue(TeamNotificationStore.effective(null, isFavorite = true))
        assertFalse(TeamNotificationStore.effective(null, isFavorite = false))
        assertFalse(TeamNotificationStore.effective(false, isFavorite = true))
        assertTrue(TeamNotificationStore.effective(true, isFavorite = false))
    }

    @Test
    fun goalNeedsOneTeamSwitchedOn() {
        assertTrue(AlertPreferences.teamAllowed("goal", "BBB", "DHT", setOf("DHT"), false))
        assertFalse(AlertPreferences.teamAllowed("goal", "BBB", "DHT", setOf("MSM"), false))
        assertFalse(AlertPreferences.teamAllowed("goal", "BBB", "DHT", setOf("MSM"), true))
    }

    @Test
    fun allPuckDropsOpensRemindersForEveryGame() {
        assertTrue(AlertPreferences.teamAllowed("pregame_reminder", "BBB", "DHT", emptySet(), true))
        assertFalse(AlertPreferences.teamAllowed("pregame_reminder", "BBB", "DHT", emptySet(), false))
    }

    @Test
    fun alertsWithoutTeamsAndDiagnosticsPass() {
        assertTrue(AlertPreferences.teamAllowed("goal", null, "", emptySet(), false))
        assertTrue(AlertPreferences.teamAllowed("backend_test", "BBB", "DHT", emptySet(), false))
    }

    @Test
    fun mutedTeamDropsItsAlerts() {
        assertFalse(AlertPreferences.shouldDeliverGameAlert(defaults, "final", true, null, "BBB", "DHT", emptySet(), false, now))
        assertTrue(AlertPreferences.shouldDeliverGameAlert(defaults, "final", true, null, "BBB", "DHT", setOf("bbb".uppercase()), false, now))
    }

    @Test
    fun allPuckDropsWorksEvenWithReminderSwitchOff() {
        val noReminders = defaults + ("pregame_reminder" to false)
        assertTrue(AlertPreferences.shouldDeliverGameAlert(noReminders, "pregame_reminder", true, start, "BBB", "DHT", emptySet(), true, now))
        assertFalse(AlertPreferences.shouldDeliverGameAlert(noReminders, "pregame_reminder", true, start, "BBB", "DHT", setOf("BBB"), false, now))
    }

    @Test
    fun masterSwitchAndExpiryStillApply() {
        assertFalse(AlertPreferences.shouldDeliverGameAlert(defaults, "pregame_reminder", false, start, "BBB", "DHT", setOf("BBB"), true, now))
        assertFalse(AlertPreferences.shouldDeliverGameAlert(defaults, "pregame_reminder", true, start, "BBB", "DHT", setOf("BBB"), true,
            Instant.parse("2026-12-22T00:06:00Z")))
    }
}
