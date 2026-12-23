package org.fppuck.community.data

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.fppuck.community.ui.screens.*
import org.fppuck.community.ui.theme.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class NewsUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun opensOriginalAndSharesStateOnThreeLiveScreens() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        val args = InstrumentationRegistry.getArguments()
        org.junit.Assume.assumeTrue("Live news qualification requires a roster selection", args.containsKey("player"))
        val pid = requireNotNull(args.getString("player"))
        val team = sampleTeams.single { it.abbreviation == args.getString("team") }
        val name = requireNotNull(args.getString("name")).replace('_',' ')
        val rows = if (args.getString("cachedQualification") == "true") {
            News.cached(ctx)
        } else {
            runBlocking { News.refresh(ctx) }
        }
        val previous = News.opened(ctx, "guest")
        val row = rows.first { pid in it.players && team.abbreviation in it.teams && !it.wasOpened(previous) }
        var screen by mutableStateOf("Home")
        var intentUrl: String? = null
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != Intent.ACTION_VIEW) return null
                assertTrue(intent.hasCategory(Intent.CATEGORY_BROWSABLE))
                intentUrl = intent.dataString
                return Instrumentation.ActivityResult(Activity.RESULT_OK,null)
            }
        }
        inst.addMonitor(monitor)
        try {
            ui.setContent {
                FPHLTheme(if (screen=="Team") FppuckAppearance.LIGHT else FppuckAppearance.DARK) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        when (screen) {
                            "Home" -> HomeScreen(onScreenSelected={},onTeamSelected={},onGameSelected={})
                            "Team" -> TeamDetailsScreen(team=team,backLabel="Teams",selectedTabName="OVERVIEW",
                                onSelectedTabNameChange={},onBack={},onGameSelected={},onPlayerSelected={})
                            else -> PlayerDetailsScreen(playerName=name,teamAbbreviation=team.abbreviation,playerId=pid,onBack={})
                        }
                    }
                }
            }
            for (page in listOf("Home","Team","Player")) {
                ui.runOnUiThread { screen=page }
                ui.waitUntil(90000) { ui.onAllNodesWithText("News").fetchSemanticsNodes().isNotEmpty() }
                ui.waitUntil(45000) {
                    ui.onAllNodes(hasStateDescription("Opened") or hasStateDescription("Unopened")).fetchSemanticsNodes().isNotEmpty()
                }
                while (ui.onAllNodesWithText(row.title).fetchSemanticsNodes().isEmpty()) {
                    ui.onNodeWithText("Show more news").performScrollTo().performClick()
                }
                assertTrue(ui.onAllNodesWithText("Source: ${row.source}").fetchSemanticsNodes().isNotEmpty())
                if (page == "Player") ui.onNodeWithText("SEASON HISTORY").assertExists()
                val node = ui.onNodeWithText(row.title).performScrollTo()
                if (page=="Home") {
                    node.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Unopened"))
                    node.performClick()
                    ui.waitUntil { intentUrl==row.url }
                    assertFalse(row.id in News.opened(ctx,"uid/fixture-independent"))
                }
                node.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Opened"))
                ui.onNodeWithText("News").performScrollTo()
                ui.waitForIdle()
                File(ctx.filesDir,"news-$page.png").outputStream().use {
                    assertTrue(inst.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,it))
                }
            }
        } finally { inst.removeMonitor(monitor) }
    }
}
