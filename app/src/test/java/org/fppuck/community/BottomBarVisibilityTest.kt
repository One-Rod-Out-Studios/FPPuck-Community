package org.fppuck.community

import org.fppuck.community.ui.isBottomBarVisible
import org.fppuck.community.ui.screens.AppScreen
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomBarVisibilityTest {
    @Test
    fun bottomBarVisibleOnAllScreens() {
        AppScreen.entries.forEach { screen ->
            assertTrue("Bottom bar should be visible for $screen", isBottomBarVisible(screen))
        }
    }
}
