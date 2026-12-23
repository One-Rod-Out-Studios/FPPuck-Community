package org.fppuck.community.notifications

import org.junit.Assert.*
import org.junit.Test

class NotificationEventOrderTest {
    private val now = 1795919040000L

    @Test fun delayedOlderPushCannotAppearAsANewGoalAfterNewerScore() {
        assertTrue(NotificationEventOrder.shouldDisplay(now - 1000, now - 2000))
        assertFalse(NotificationEventOrder.shouldDisplay(now - 2000, now - 1000))
        assertFalse(NotificationEventOrder.shouldDisplay(now - 1000, now - 1000))
    }

    @Test fun legacyMessagesAndNewGamesRemainCompatible() {
        assertNull(NotificationEventOrder.sourceTime(null, now))
        assertNull(NotificationEventOrder.sourceTime("", now))
        assertTrue(NotificationEventOrder.shouldDisplay(null, now))
        assertTrue(NotificationEventOrder.shouldDisplay(now - 2000, null))
    }

    @Test fun timestampComesFromSourceRatherThanPhoneArrival() {
        assertEquals(1795919040000L, NotificationEventOrder.sourceTime("2026-11-29T02:24:00Z", now))
    }

    @Test fun malformedAndFarFutureTimestampsCannotPoisonTheCheckpoint() {
        for (raw in listOf("not-a-time", "2027-11-29T02:24:00Z", "1969-01-01T00:00:00Z")) {
            try {
                NotificationEventOrder.sourceTime(raw, now)
                fail("Accepted invalid timestamp $raw")
            } catch (_: IllegalArgumentException) { }
        }
    }
}
