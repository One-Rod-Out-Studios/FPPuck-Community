package org.fppuck.community.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationAccessTest {
    @Test fun enabledNeedsNothing() {
        assertEquals(AccessAction.NONE, NotificationAccess.action(36, true, true, true, false))
    }

    @Test fun firstTimeAndAfterOneNoTheAppAsks() {
        assertEquals(AccessAction.REQUEST, NotificationAccess.action(36, false, false, false, false))
        assertEquals(AccessAction.REQUEST, NotificationAccess.action(36, false, false, true, true))
    }

    @Test fun whenAndroidWontAskItOpensSettings() {
        // Said no twice, or switched off in Settings: Android won't show the prompt again.
        assertEquals(AccessAction.OPEN_SETTINGS, NotificationAccess.action(36, false, false, true, false))
        // Permission granted but notifications or the alert channel switched off.
        assertEquals(AccessAction.OPEN_SETTINGS, NotificationAccess.action(36, false, true, true, false))
        // Android 12 and older have no runtime prompt.
        assertEquals(AccessAction.OPEN_SETTINGS, NotificationAccess.action(31, false, true, false, false))
    }

    @Test fun retriesBackOff() {
        assertEquals(listOf(15_000L, 60_000L, 300_000L, 900_000L, 900_000L), (0..4).map(PushTopics::retryDelayMs))
    }
}
