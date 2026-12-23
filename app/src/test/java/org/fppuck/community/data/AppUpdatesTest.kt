package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppUpdatesTest {
    @Test fun stateFollowsThePolicy() {
        assertEquals(UpdateState.CURRENT, AppUpdates.state(19, null))
        assertEquals(UpdateState.CURRENT, AppUpdates.state(19, VersionPolicy(0, 0)))
        assertEquals(UpdateState.CURRENT, AppUpdates.state(19, VersionPolicy(0, 19)))
        assertEquals(UpdateState.AVAILABLE, AppUpdates.state(19, VersionPolicy(19, 21)))
        assertEquals(UpdateState.REQUIRED, AppUpdates.state(18, VersionPolicy(19, 21)))
        assertEquals(UpdateState.CURRENT, AppUpdates.state(22, VersionPolicy(19, 21)))
    }

    @Test fun parseRejectsBadBodies() {
        assertNull(AppUpdates.parse("nope"))
        assertNull(AppUpdates.parse("{\"minimumVersionCode\":-1,\"latestVersionCode\":3}"))
        assertNull(AppUpdates.parse("{\"latestVersionCode\":3}"))
    }
}
