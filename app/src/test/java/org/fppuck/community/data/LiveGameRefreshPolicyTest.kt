package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Tests for the pure polling decisions: which games are live,
 * how fast the scoreboard should poll, when the live-state
 * fetch may run, and how failure backoff grows.
 */
class LiveGameRefreshPolicyTest {

    private val today =
        LocalDate.of(2026, 12, 10)

    private fun game(
        date: LocalDate = today,
        status: String,
        awayScore: Int? = null,
        homeScore: Int? = null
    ) =
        ScoreboardGame(
            date = date,
            awayAbbreviation = "MSM",
            homeAbbreviation = "MRM",
            awayScore = awayScore,
            homeScore = homeScore,
            status = status
        )

    @Test
    fun liveStatusesCountAsActiveGames() {

        assertTrue(
            LiveGameRefreshPolicy.isActiveGame(
                game(status = "LIVE"),
                today
            )
        )

        assertTrue(
            LiveGameRefreshPolicy.isActiveGame(
                game(status = "1ST 12:48"),
                today
            )
        )

        assertTrue(
            LiveGameRefreshPolicy.isActiveGame(
                game(status = "2ND"),
                today
            )
        )

        assertTrue(
            LiveGameRefreshPolicy.isActiveGame(
                game(status = "OT 5:32"),
                today
            )
        )

        assertTrue(
            LiveGameRefreshPolicy.isActiveGame(
                game(status = "INTERMISSION"),
                today
            )
        )
    }

    @Test
    fun finalScheduledAndOffDayGamesAreNotActive() {

        assertFalse(
            LiveGameRefreshPolicy.isActiveGame(
                game(status = "FINAL"),
                today
            )
        )

        assertFalse(
            LiveGameRefreshPolicy.isActiveGame(
                game(status = "7:00PM CST"),
                today
            )
        )

        assertFalse(
            LiveGameRefreshPolicy.isActiveGame(
                game(
                    date = today.minusDays(1),
                    status = "FINAL"
                ),
                today
            )
        )

        assertFalse(
            LiveGameRefreshPolicy.isActiveGame(
                game(
                    date = today.plusDays(1),
                    status = "LIVE"
                ),
                today
            )
        )

        assertFalse(
            LiveGameRefreshPolicy.isActiveGame(
                game(status = ""),
                today
            )
        )
    }

    @Test
    fun scoreboardPollsFastWhileAnyGameIsLive() {

        val games =
            listOf(
                game(status = "FINAL"),
                game(status = "1ST 12:48")
            )

        assertEquals(
            30_000L,
            LiveGameRefreshPolicy.scoreboardPollIntervalMs(
                games,
                today
            )
        )
    }

    @Test
    fun scoreboardKeepsModeratePaceForScheduledGamesToday() {

        val games =
            listOf(
                game(status = "7:00PM CST")
            )

        assertEquals(
            120_000L,
            LiveGameRefreshPolicy.scoreboardPollIntervalMs(
                games,
                today
            )
        )
    }

    @Test
    fun scoreboardSlowsDownWhenNothingRemainsToday() {

        val games =
            listOf(
                game(
                    date = today.minusDays(1),
                    status = "FINAL"
                ),
                game(status = "FINAL")
            )

        assertEquals(
            300_000L,
            LiveGameRefreshPolicy.scoreboardPollIntervalMs(
                games,
                today
            )
        )
    }

    @Test
    fun emptyScoreboardKeepsFastPaceForColdStartAndRetries() {

        assertEquals(
            30_000L,
            LiveGameRefreshPolicy.scoreboardPollIntervalMs(
                emptyList(),
                today
            )
        )
    }

    @Test
    fun liveStateIsOnlyFetchedForActiveGames() {

        assertTrue(
            LiveGameRefreshPolicy.shouldFetchLiveState(
                game(status = "1ST 12:48"),
                today
            )
        )

        assertFalse(
            "A scheduled game must not trigger live-state " +
                "WebView renders before puck drop",
            LiveGameRefreshPolicy.shouldFetchLiveState(
                game(status = "7:00PM CST"),
                today
            )
        )

        assertFalse(
            LiveGameRefreshPolicy.shouldFetchLiveState(
                game(status = "FINAL"),
                today
            )
        )
    }

    @Test
    fun backoffDoublesFromTheBaseIntervalAndCaps() {

        assertEquals(
            0L,
            LiveGameRefreshPolicy.backoffDelayMs(0)
        )

        assertEquals(
            30_000L,
            LiveGameRefreshPolicy.backoffDelayMs(1)
        )

        assertEquals(
            60_000L,
            LiveGameRefreshPolicy.backoffDelayMs(2)
        )

        assertEquals(
            120_000L,
            LiveGameRefreshPolicy.backoffDelayMs(3)
        )

        assertEquals(
            "Backoff must stay capped during long outages",
            120_000L,
            LiveGameRefreshPolicy.backoffDelayMs(9)
        )
    }
}