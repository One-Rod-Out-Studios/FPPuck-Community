package org.fppuck.community.data

import org.junit.Assert.*
import org.junit.Test
import org.jsoup.Jsoup

/**
 * Verifies the DigitalShift roster parser (FPPuck #006/#008)
 * against live-captured team stats partials captured from
 * web.api.digitalshift.ca on 2026-12-09.
 */
class DigitalShiftRosterParserTest {

    private fun fixture(name: String): String =
        javaClass.getResourceAsStream("/digitalshift/$name")
            ?.use { it.readBytes() }
            ?.toString(Charsets.UTF_8)
            ?: error("Missing fixture $name")

    private val corruptionTerms = listOf(
        "arrow_drop_down", "Terms", "Privacy", "Admin Login",
        "Copyright", "window", "material", "icons"
    )

    private fun assertClean(roster: List<TeamPlayer>, label: String) {
        assertFalse("$label: empty roster", roster.isEmpty())
        assertEquals(
            "$label: duplicate player ids",
            roster.size,
            roster.map { it.playerId }.toSet().size
        )
        roster.forEach { player ->
            val id = player.playerId
            assertNotNull("$label: missing player id", id)
            assertTrue(
                "$label: non-numeric id $id",
                id!!.all(Char::isDigit)
            )
            assertTrue("$label: blank name", player.name.isNotBlank())
            assertTrue(
                "$label: suspicious name '${player.name}'",
                player.name.matches(Regex("""[\p{L}'.\- ()]+"""))
            )
            corruptionTerms.forEach { term ->
                assertFalse(
                    "$label: name contains '$term'",
                    player.name.contains(term)
                )
            }
            assertTrue(
                "$label: missing jersey number",
                player.number?.isNotEmpty() == true
            )
            assertTrue(
                "$label: jersey not numeric",
                player.number!!.all(Char::isDigit)
            )
            assertTrue("$label: missing position", player.position.isNotBlank())
            assertFalse(
                "$label: position fused with icon text",
                player.position.contains("_")
            )
        }
    }

    @Test fun indianaRosterParsesCleanStructuredRows() {
        val html = fixture("team_stats_IND_684211.html")
        val roster = DigitalShiftApi.parseRosterFragment(html)

        // The live API served 18 primary roster rows for Indiana.
        // (The table also carries hidden tr.secondary transfer
        // template rows with no player links; the parser skips them.)
        assertEquals(18, roster.size)
        assertClean(roster, "IND")

        // Independent cross-check: ids must equal the primary-row
        // anchors of the first table, regex-extracted without Jsoup.
        val tableStart =
            html.indexOf("id=\"stats-players-active\"")
        val firstTable = html.substring(
            tableStart,
            html.indexOf("</table>", tableStart)
        )
        val expectedIds = Regex("""class="person-inline"[^>]*href="stats\#/player/(\d+)"""")
            .findAll(firstTable)
            .map { it.groupValues[1] }
            .toList()

        assertEquals(expectedIds, roster.map { it.playerId })
    }

    @Test fun maineRosterParsesCleanStructuredRows() {
        val html = fixture("team_stats_MRM_684200.html")
        val roster = DigitalShiftApi.parseRosterFragment(html)

        // The live API served 18 primary roster rows for Maine.
        assertEquals(18, roster.size)
        assertClean(roster, "MRM")
    }

    @Test fun oceansideRosterParsesCleanStructuredRows() {
        val html = fixture("team_stats_OCS_684287.html")
        val roster = DigitalShiftApi.parseRosterFragment(html)

        // The live API served 18 primary roster rows for Oceanside.
        assertEquals(18, roster.size)
        assertClean(roster, "OCS")
    }

    @Test fun duplicateProviderTablesAreDeduplicatedByPlayerId() {
        val html = fixture("team_stats_IND_684211.html")
        val tables = Regex("""id="stats-players-active""").findAll(html).count()

        assertTrue("fixture should contain the duplicated table", tables >= 2)
        assertEquals(18, DigitalShiftApi.parseRosterFragment(html).size)
    }

    @Test fun rookieFlagMatchesStructuredRookieMarker() {
        val html = fixture("team_stats_IND_684211.html")
        val roster = DigitalShiftApi.parseRosterFragment(html)

        val firstTable = Jsoup.parseBodyFragment(html)
            .selectFirst("table#stats-players-active")!!
        val expectedRookies = firstTable.select("tbody tr").count { row ->
            row.selectFirst("td.main-column-name span[tooltip='Rookie']") != null
        }

        assertEquals(expectedRookies, roster.count { it.rookie })
    }

    @Test fun lastCommaFirstNamesBecomeFirstLast() {
        assertEquals("Brady Estabrook", DigitalShiftApi.formatPlayerName("Estabrook, Brady"))
        assertEquals("Noah Hippolyte-Smith", DigitalShiftApi.formatPlayerName("Hippolyte-Smith, Noah"))
        assertEquals("SingleWord", DigitalShiftApi.formatPlayerName("SingleWord"))
    }

    @Test(expected = IllegalStateException::class)
    fun emptyFragmentFailsSoScraperFallbackEngages() {
        DigitalShiftApi.parseRosterFragment("")
    }

    @Test(expected = IllegalStateException::class)
    fun fragmentWithoutRosterTableFails() {
        DigitalShiftApi.parseRosterFragment(
            "<div>TermsPrivacyAdmin Login</div>"
        )
    }

    @Test fun playerCareerRowsStayAlignedAcrossDuplicateMobileTables() {
        fun cells(text: String, tag: String) = text.split('|').joinToString("") { "<$tag>$it</$tag>" }
        val headers = cells("Season|Team|Division|Pos|GP|G|A|Pts|PPGA|PIM|S%|PPG|SHG|GWG|+/-|SOG", "th")
        val row = cells("FPHL 2026-2027|Example|East|F|17|12|31|43|2.5|28|.171|6|0|2|+6|70", "td")
        val total = cells("|130|82|144|226|1.7|209|.165|28|7|17|+101|496", "td")
        val table = """<table id="career_players_Regular_Season"><thead><tr>$headers</tr></thead>
            <tbody><tr>$row</tr></tbody><tfoot><tr>$total</tr></tfoot></table>"""
        val html = """<div class="player-title"><h1 class="title">Test Player</h1>
            <div class="subtitle">#23 Forward</div><div class="team">Example</div></div>$table$table"""
        val player = requireNotNull(PlayerRepository.parsePlayerFragment("123", html))
        assertEquals("23", player.number)
        assertEquals("43", player.seasons.single().points)
        assertEquals("496", player.careerTotals?.shotsOnGoal)
        assertNull(PlayerRepository.parsePlayerFragment("123", html.replace("PPGA", "unknown")))
    }
}
