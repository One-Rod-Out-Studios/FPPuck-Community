package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Fixture tests for the HockeyShift scoreboard parser.
 *
 * The fixtures mirror the rendered-page line shapes the parser
 * actually consumes: date headers ("THU / DEC / 10"), scored
 * game blocks (away / score / home / score / status [/ clock]),
 * and scheduled blocks (away / home / start time). They are
 * synthesized from those documented shapes, not captured from a
 * live feed.
 *
 * Two behaviours matter for live-game refresh:
 *
 * - a live game's period AND clock must both survive parsing
 *   (overtime periods like "OT2" were dropped by the old
 *   period-only regex, losing the clock line);
 * - a partially rendered block must be skipped cleanly rather
 *   than garbling the games around it.
 */
class ScoresRepositoryParserTest {

    private val thisYear =
        LocalDate.now().year

    @Test
    fun liveGameKeepsPeriodAndClock() {

        val games =
            ScoresRepository.parseScoreboard(
                """
                THU
                DEC
                10
                MSM
                2
                MRM
                4
                2ND
                8:15
                """.trimIndent()
            )

        assertEquals(1, games.size)

        val game = games[0]

        assertEquals(
            LocalDate.of(thisYear, 12, 10),
            game.date
        )
        assertEquals("MSM", game.awayAbbreviation)
        assertEquals("MRM", game.homeAbbreviation)
        assertEquals(2, game.awayScore)
        assertEquals(4, game.homeScore)
        assertEquals(
            "2ND 8:15",
            game.status
        )
    }

    @Test
    fun overtimePeriodKeepsItsClock() {

        val games =
            ScoresRepository.parseScoreboard(
                """
                THU
                DEC
                10
                IND
                1
                MSM
                2
                OT2
                5:32
                """.trimIndent()
            )

        assertEquals(1, games.size)
        assertEquals(
            "An overtime period must not lose its clock",
            "OT2 5:32",
            games[0].status
        )
    }

    @Test
    fun intermissionStatusIsPreserved() {

        val games =
            ScoresRepository.parseScoreboard(
                """
                THU
                DEC
                10
                WTW
                3
                BBB
                3
                INTERMISSION
                FRI
                DEC
                11
                """.trimIndent()
            )

        assertEquals(1, games.size)
        assertEquals(
            "INTERMISSION",
            games[0].status
        )
    }

    @Test
    fun finalGameParsesWithoutClock() {

        val games =
            ScoresRepository.parseScoreboard(
                """
                THU
                DEC
                10
                MSM
                2
                MRM
                4
                FINAL
                """.trimIndent()
            )

        assertEquals(1, games.size)
        assertEquals(
            "FINAL",
            games[0].status
        )
    }

    @Test
    fun scheduledGameKeepsItsStartTime() {

        val games =
            ScoresRepository.parseScoreboard(
                """
                FRI
                DEC
                11
                WTW
                BBB
                7:00PM EDT
                """.trimIndent()
            )

        assertEquals(1, games.size)
        assertEquals(
            "7:00PM EDT",
            games[0].status
        )
        assertEquals(
            null,
            games[0].awayScore
        )
    }

    @Test
    fun incompleteLiveBlockIsSkippedWithoutGarbling() {

        val games =
            ScoresRepository.parseScoreboard(
                """
                THU
                DEC
                10
                MSM
                2
                IND
                """.trimIndent()
            )

        assertTrue(
            "A half-rendered block must be skipped, " +
                "not parsed into a broken game",
            games.isEmpty()
        )
    }

    @Test
    fun multiDayScoreboardParsesEveryDay() {

        val games =
            ScoresRepository.parseScoreboard(
                """
                THU
                DEC
                10
                MSM
                2
                MRM
                4
                FINAL
                FRI
                DEC
                11
                WTW
                BBB
                7:00PM EDT
                """.trimIndent()
            )

        assertEquals(2, games.size)
        assertEquals(
            LocalDate.of(thisYear, 12, 10),
            games[0].date
        )
        assertEquals(
            LocalDate.of(thisYear, 12, 11),
            games[1].date
        )
        assertEquals(
            "FINAL",
            games[0].status
        )
        assertEquals(
            "7:00PM EDT",
            games[1].status
        )
    }
}