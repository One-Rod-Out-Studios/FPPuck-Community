package org.fppuck.community.data

import org.fppuck.community.notifications.AlertPreferences
import org.junit.Assert.*
import org.junit.Test

class FppuckFeatureTest {
    @Test
    fun alertFilterUsesIndividualChoicesAndDefaults() {
        val choices = mapOf("goal" to false, "game_live" to true, "all_puck_drops" to true)
        assertFalse(AlertPreferences.shouldDeliver(choices, "goal"))
        assertTrue(AlertPreferences.shouldDeliver(choices, "game_live"))
        assertTrue(AlertPreferences.shouldDeliver(choices, "final"))
        assertTrue(AlertPreferences.shouldDeliver(choices, "score_update"))
        assertFalse(AlertPreferences.shouldDeliver(choices, null))
    }
}
