package org.fppuck.community.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.fppuck.community.MainActivity
import org.fppuck.community.data.DevelopmentRoadmap
import org.fppuck.community.data.RoadmapCategory
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DevelopmentRoadmapNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun openDrawer() {
        compose.waitUntil(20_000) {
            compose.onAllNodesWithContentDescription("Open settings").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("FP").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithContentDescription("Open settings").performClick()
    }

    @Test fun actualAppOpensRoadmapRestoresItAndPreservesAdjacentDestinations() {
        openDrawer()
        compose.onNodeWithTag("sidebar-ROADMAP").performScrollTo().performClick()
        compose.onNodeWithTag("menu-title").assertTextEquals("Development Roadmap")
        compose.onNodeWithText(DevelopmentRoadmap.heading).assertIsDisplayed()
        for (category in RoadmapCategory.entries) {
            compose.onNodeWithTag("roadmap-items-${category.name}").assertDoesNotExist()
        }
        compose.onNodeWithTag("roadmap-header-MINOR_ADDITIONS").performClick()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("FP").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("menu-title").assertTextEquals("Development Roadmap")
        compose.onNodeWithTag("roadmap-items-MINOR_ADDITIONS").assertExists()
        for (destination in listOf("PATCH_NOTES" to "Patch Notes", "PRIVACY" to "Privacy Policy")) {
            openDrawer()
            compose.onNodeWithTag("sidebar-${destination.first}").performScrollTo().performClick()
            compose.onNodeWithTag("menu-title").assertTextEquals(destination.second)
        }
        openDrawer()
        compose.onNodeWithTag("sidebar-ROADMAP").performScrollTo().performClick()
        compose.onNodeWithText(DevelopmentRoadmap.heading).assertIsDisplayed()
        compose.onNodeWithTag("roadmap-items-MINOR_ADDITIONS").assertDoesNotExist()
    }
}
