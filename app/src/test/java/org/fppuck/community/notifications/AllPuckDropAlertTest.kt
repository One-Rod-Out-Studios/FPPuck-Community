package org.fppuck.community.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AllPuckDropAlertTest {
    private val now = Instant.parse("2024-01-15T12:50:00Z")

    @Test
    fun optInDeliversGameLive() {
        val choices = mapOf("game_live" to true)
        assertTrue(AlertPreferences.shouldDeliver(choices, AlertPreferences.AlertEvent.GAME_LIVE, enabled = true, now = now))
    }

    @Test
    fun optOutSuppressesGameLive() {
        val choices = emptyMap<String, Boolean>()
        assertFalse(AlertPreferences.shouldDeliver(choices, AlertPreferences.AlertEvent.GAME_LIVE, enabled = true, now = now))
    }
}
