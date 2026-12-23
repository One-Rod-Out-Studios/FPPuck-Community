package org.fppuck.community.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.fppuck.community.data.DevelopmentRoadmap
import org.fppuck.community.data.RoadmapCategory
import org.fppuck.community.data.publicRoadmapEntries
import org.fppuck.community.ui.screens.AppScreen
import org.fppuck.community.ui.screens.DevelopmentRoadmapScreen
import org.fppuck.community.ui.screens.FppuckSidebar
import org.fppuck.community.ui.screens.FppuckSidebarPage
import org.fppuck.community.ui.theme.FPHLTheme
import org.fppuck.community.ui.theme.FppuckAppearance
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DevelopmentRoadmapScreenTest {
    @get:Rule val compose = createComposeRule()
    private fun header(category: RoadmapCategory) = compose.onNodeWithTag("roadmap-header-${category.name}")
    private fun items(category: RoadmapCategory) = compose.onNodeWithTag("roadmap-items-${category.name}")

    private fun content(appearance: FppuckAppearance = FppuckAppearance.DARK) {
        compose.setContent { FPHLTheme(appearance) { Surface(Modifier.fillMaxSize()) { DevelopmentRoadmapScreen() } } }
    }

    @Test fun allCategoriesStartCollapsedWithAccurateCountsAndAccessibleHeaders() {
        content()
        compose.onNodeWithText(DevelopmentRoadmap.heading).assertIsDisplayed()
        for (category in RoadmapCategory.entries) {
            header(category).assertExists().assertHasClickAction()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed"))
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Button))
            header(category).performScrollTo().assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("roadmap-count-${category.name}", useUnmergedTree = true)
                .assertTextEquals("${publicRoadmapEntries(DevelopmentRoadmap.entries, category).size} entries")
            items(category).assertDoesNotExist()
        }
        compose.onAllNodes(hasScrollAction()).assertCountEquals(1)
    }

    @Test fun wholeHeadersToggleIndependentlyAndAllEntriesShareThePageScroll() {
        content()
        val first = RoadmapCategory.MINOR_ADDITIONS
        header(first).performTouchInput { click(Offset(4f, height / 2f)) }
        items(first).assertExists()
        val second = RoadmapCategory.MINOR_EXPANSIONS
        header(second).performScrollTo().performClick()
        items(first).assertExists(); items(second).assertExists()
        header(first).performScrollTo().performTouchInput { click(Offset(width - 4f, height / 2f)) }
        items(first).assertDoesNotExist(); items(second).assertExists()
        for (category in RoadmapCategory.entries) {
            if (category != second) header(category).performScrollTo().performClick()
        }
        compose.onNodeWithTag("roadmap-entry-hall-of-fame").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("roadmap-entry-next-game-countdown").assertExists()
        compose.onNodeWithTag("roadmap-entry-favorite-players").assertDoesNotExist()
        compose.onAllNodes(hasScrollAction()).assertCountEquals(1)
    }

    @Test fun stateSurvivesRecompositionAndRecreationButFreshPageResets() {
        val restoration = StateRestorationTester(compose)
        val show = mutableStateOf(true)
        val appearance = mutableStateOf(FppuckAppearance.LIGHT)
        restoration.setContent {
            FPHLTheme(appearance.value) { Surface(Modifier.fillMaxSize()) {
                if (show.value) DevelopmentRoadmapScreen()
            } }
        }
        header(RoadmapCategory.MINOR_ADDITIONS).performClick()
        header(RoadmapCategory.MINOR_EXPANSIONS).performScrollTo().performClick()
        compose.runOnIdle { appearance.value = FppuckAppearance.DARK }
        items(RoadmapCategory.MINOR_ADDITIONS).assertExists()
        restoration.emulateSavedInstanceStateRestore()
        items(RoadmapCategory.MINOR_ADDITIONS).assertExists()
        items(RoadmapCategory.MINOR_EXPANSIONS).assertExists()
        compose.runOnIdle { show.value = false }; compose.waitForIdle()
        compose.runOnIdle { show.value = true }
        for (category in RoadmapCategory.entries) items(category).assertDoesNotExist()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun systemThemeAndFoldSizeChangePreserveExpandedState() {
        val dark = mutableStateOf(false)
        val width = mutableStateOf(360)
        var background = Color.Unspecified
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(width.value.dp, 800.dp)) then
                DeviceConfigurationOverride.DarkMode(dark.value)) {
                FPHLTheme(FppuckAppearance.SYSTEM) {
                    val color = MaterialTheme.colorScheme.background
                    SideEffect { background = color }
                    Surface(Modifier.fillMaxSize()) { DevelopmentRoadmapScreen() }
                }
            }
        }
        compose.runOnIdle { assertTrue(background.luminance() > 0.5f) }
        header(RoadmapCategory.MINOR_ADDITIONS).performClick()
        compose.runOnIdle { width.value = 840; dark.value = true }
        compose.runOnIdle { assertTrue(background.luminance() < 0.5f) }
        items(RoadmapCategory.MINOR_ADDITIONS).assertExists()
        header(RoadmapCategory.MINOR_ADDITIONS).performScrollTo().assertIsDisplayed()
    }

    @Test fun actualSidebarKeepsOrderAndRoutesToAllThreeAdjacentPages() {
        val destination = mutableStateOf(AppScreen.PATCH_NOTES)
        val drawer = mutableStateOf(true)
        compose.setContent {
            FPHLTheme(FppuckAppearance.LIGHT) { Surface(Modifier.fillMaxSize()) {
                if (drawer.value) FppuckSidebar(destination.value) { destination.value = it; drawer.value = false }
                else FppuckSidebarPage(destination.value, appearance = FppuckAppearance.LIGHT,
                    onAppearanceChange = {}, onBrowseTeams = {})
            } }
        }
        val tags = listOf("sidebar-PATCH_NOTES", "sidebar-ROADMAP", "sidebar-PRIVACY")
        // Document order remains reliable even when the scroll container moves.
        val tree = compose.onRoot().fetchSemanticsNode()
        fun flatten(node: androidx.compose.ui.semantics.SemanticsNode): List<String> =
            listOfNotNull(node.config.getOrNull(SemanticsProperties.TestTag)) + node.children.flatMap(::flatten)
        val actual = flatten(tree)
        assertTrue(tags.all { it in actual })
        assertTrue(actual.indexOf(tags[0]) < actual.indexOf(tags[1]))
        assertTrue(actual.indexOf(tags[1]) < actual.indexOf(tags[2]))
        compose.onNodeWithTag("sidebar-ROADMAP").performScrollTo().performClick()
        compose.onNodeWithText(DevelopmentRoadmap.heading).assertIsDisplayed()
        for (target in listOf(AppScreen.PATCH_NOTES, AppScreen.PRIVACY)) {
            compose.runOnIdle { drawer.value = true }
            compose.onNodeWithTag("sidebar-${target.name}").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText(DevelopmentRoadmap.heading).assertDoesNotExist()
        }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun layoutCase(width: Int, height: Int, appearance: FppuckAppearance, scale: Float = 1f) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, height.dp)) then
                DeviceConfigurationOverride.FontScale(scale)) {
                FPHLTheme(appearance) { Surface(Modifier.fillMaxSize()) { DevelopmentRoadmapScreen() } }
            }
        }
        for (category in RoadmapCategory.entries) {
            header(category).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithText(DevelopmentRoadmap.heading).performScrollTo()
        screenshot("${width}x${height}-${appearance.name}-$scale-collapsed")
        for (category in RoadmapCategory.entries) header(category).performScrollTo().performClick()
        compose.onNodeWithTag("roadmap-entry-hall-of-fame").performScrollTo().assertIsDisplayed()
        compose.onAllNodes(hasScrollAction()).assertCountEquals(1)
        screenshot("${width}x${height}-${appearance.name}-$scale-expanded")
    }

    private fun screenshot(name: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = File(context.getExternalFilesDir(null), "roadmap-screenshots").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use {
            assertTrue(compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun foldedPhoneLight() = layoutCase(360, 800, FppuckAppearance.LIGHT)
    @Test fun foldedPhoneDark() = layoutCase(360, 800, FppuckAppearance.DARK)
    @Test fun unfoldedFoldableLight() = layoutCase(840, 900, FppuckAppearance.LIGHT)
    @Test fun unfoldedFoldableDark() = layoutCase(840, 900, FppuckAppearance.DARK)
    @Test fun tabletLight() = layoutCase(1280, 800, FppuckAppearance.LIGHT)
    @Test fun tabletDark() = layoutCase(1280, 800, FppuckAppearance.DARK)
    @Test fun narrowPhoneLargeText() = layoutCase(320, 800, FppuckAppearance.LIGHT, 1.5f)
    @Test fun landscapeSystemTheme() = layoutCase(640, 360, FppuckAppearance.SYSTEM)
}
