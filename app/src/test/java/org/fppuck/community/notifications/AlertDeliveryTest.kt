package org.fppuck.community.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AlertDeliveryTest {

    private val now = Instant.parse("2024-01-15T12:50:00Z")
    private val scheduledStart = Instant.parse("2024-01-15T13:00:00Z")
    private val scheduledStartStr = "2024-01-15T13:00:00Z"

    @Test
    fun pregameBeforeScheduledStartAccepted() {
        val choices = mapOf("pregame_reminder" to true)
        assertTrue(AlertPreferences.shouldDeliver(choices, "pregame_reminder", enabled = true, scheduledStartUtc = scheduledStartStr, now = now))
    }

    @Test
    fun pregameAtExactStartRejected() {
        val choices = mapOf("pregame_reminder" to true)
        assertFalse(AlertPreferences.shouldDeliver(choices, "pregame_reminder", enabled = true, scheduledStartUtc = scheduledStartStr, now = scheduledStart))
    }

    @Test
    fun pregameAfterStartRejected() {
        val choices = mapOf("pregame_reminder" to true)
        assertFalse(AlertPreferences.shouldDeliver(choices, "pregame_reminder", enabled = true, scheduledStartUtc = scheduledStartStr, now = Instant.parse("2024-01-15T13:01:00Z")))
    }

    @Test
    fun pregameInvalidTimestampRejected() {
        val choices = mapOf("pregame_reminder" to true)
        assertFalse(AlertPreferences.shouldDeliver(choices, "pregame_reminder", enabled = true, scheduledStartUtc = "invalid", now = now))
    }

    @Test
    fun pregameMissingTimestampRejected() {
        val choices = mapOf("pregame_reminder" to true)
        assertFalse(AlertPreferences.shouldDeliver(choices, "pregame_reminder", enabled = true, scheduledStartUtc = null, now = now))
    }

    @Test
    fun gameLiveOptOutSuppressesPregameUntilExplicitTrue() {
        val choicesLegacy = mapOf("game_live" to false)
        assertFalse(AlertPreferences.shouldDeliver(choicesLegacy, "pregame_reminder", enabled = true, scheduledStartUtc = scheduledStartStr, now = now))

        val choicesExplicit = mapOf("game_live" to false, "pregame_reminder" to true)
        assertTrue(AlertPreferences.shouldDeliver(choicesExplicit, "pregame_reminder", enabled = true, scheduledStartUtc = scheduledStartStr, now = now))
    }

    @Test
    fun explicitPregameOptOutBeatsLegacyTrue() {
        val choices = mapOf("game_live" to true, "pregame_reminder" to false)
        assertFalse(AlertPreferences.shouldDeliver(choices, "pregame_reminder", enabled = true, scheduledStartUtc = scheduledStartStr, now = now))
    }

    @Test
    fun masterDisabledSuppressesNormalAndDiagnostic() {
        val choices = mapOf("game_live" to true, "backend_test" to true)
        assertFalse(AlertPreferences.shouldDeliver(choices, "game_live", enabled = false, scheduledStartUtc = null, now = now))
        assertFalse(AlertPreferences.shouldDeliver(choices, "backend_test", enabled = false, scheduledStartUtc = null, now = now))
    }

    @Test
    fun independentCategoryChoicesPersistAcrossTogglingEnabled() {
        val choices = mapOf("game_live" to true, "goal" to false)
        assertTrue(AlertPreferences.shouldDeliver(choices, "game_live", enabled = true, scheduledStartUtc = null, now = now))
        assertFalse(AlertPreferences.shouldDeliver(choices, "goal", enabled = true, scheduledStartUtc = null, now = now))

        // Toggle enabled off then on; choices remain independent
        assertFalse(AlertPreferences.shouldDeliver(choices, "game_live", enabled = false, scheduledStartUtc = null, now = now))
        assertTrue(AlertPreferences.shouldDeliver(choices, "game_live", enabled = true, scheduledStartUtc = null, now = now))
    }

    @Test
    fun legacyCompatibilityPersistAcrossTogglingEnabled() {
        val choicesLegacy = mapOf("game_live" to true)
        assertTrue(AlertPreferences.shouldDeliver(choicesLegacy, "pregame_reminder", enabled = true, scheduledStartUtc = scheduledStartStr, now = now))
        assertFalse(AlertPreferences.shouldDeliver(choicesLegacy, "pregame_reminder", enabled = false, scheduledStartUtc = scheduledStartStr, now = now))
    }

    @Test
    fun unknownEventReturnsFalse() {
        val choices = mapOf("game_live" to true)
        assertFalse(AlertPreferences.shouldDeliver(choices, "unknown_event", enabled = true, scheduledStartUtc = null, now = now))
    }

    @Test
    fun nullEventReturnsFalse() {
        val choices = mapOf("game_live" to true)
        assertFalse(AlertPreferences.shouldDeliver(choices, null, enabled = true, scheduledStartUtc = null, now = now))
    }
}
