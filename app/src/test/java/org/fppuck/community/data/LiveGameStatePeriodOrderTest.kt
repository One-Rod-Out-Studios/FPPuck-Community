package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Regression tests for out-of-order and stale live updates.
 *
 * The field-wise merge in [LiveGameState.mergedWith] protects
 * against INCOMPLETE updates, but a response from an OLDER
 * moment in the game (a slow request that completes after a
 * newer one) carries fields that are all non-null yet wrong:
 * the old score, the old clock, the old period. Applied
 * field-wise, such a response rolls the display backwards.
 *
 * A game state only moves forward in time, so an update whose
 * period ranks strictly older than the displayed period is
 * rejected wholesale. Updates from the same period (including
 * corrections) and from newer periods still merge field-wise.
 */
class LiveGameStatePeriodOrderTest {

    private val secondPeriodState =
        LiveGameState(
            awayScore = 3,
            homeScore = 1,
            clock = "12:00",
            period = "2ND",
            lastPlay =
                LivePlay(
                    type = "Goal",
                    teamAbbreviation = "MSM",
                    time = "7:26",
                    description = "Goal by 17"
                )
        )

    @Test
    fun staleFirstPeriodUpdateDoesNotRollBackSecondPeriodState() {
        /*
         * A slow first-period response that completes after the
         * second-period update: every field parses, but the whole
         * response belongs to an earlier moment. None of it may
         * overwrite the newer state.
         */
        val staleUpdate =
            LiveGameState(
                awayScore = 2,
                homeScore = 0,
                clock = "19:30",
                period = "1ST",
                lastPlay = null
            )

        val merged =
            staleUpdate.mergedWith(secondPeriodState)

        assertEquals(secondPeriodState, merged)
    }

    @Test
    fun staleUpdateWithoutPeriodIsStillMergedFieldWise() {
        /*
         * A degraded update with no period at all cannot be
         * ordered against the previous state; it must fall back
         * to the field-wise merge, not be discarded.
         */
        val noPeriodUpdate =
            LiveGameState(
                awayScore = 4,
                homeScore = 1,
                clock = null,
                period = null,
                lastPlay = null
            )

        val merged =
            noPeriodUpdate.mergedWith(secondPeriodState)

        assertEquals(4, merged.awayScore)
        assertEquals(1, merged.homeScore)
        assertEquals("12:00", merged.clock)
        assertEquals("2ND", merged.period)
    }

    @Test
    fun samePeriodUpdateStillMergesFieldWise() {
        /*
         * Corrections and refinements within one period arrive
         * with the same period label and must merge normally.
         */
        val correction =
            LiveGameState(
                awayScore = 3,
                homeScore = 2,
                clock = null,
                period = "2ND",
                lastPlay = null
            )

        val merged =
            correction.mergedWith(secondPeriodState)

        assertEquals(2, merged.homeScore)
        assertEquals("12:00", merged.clock)
        assertEquals(secondPeriodState.lastPlay, merged.lastPlay)
    }

    @Test
    fun newerPeriodUpdateIsAccepted() {
        val thirdPeriodOpening =
            LiveGameState(
                awayScore = 3,
                homeScore = 1,
                clock = "19:58",
                period = "3RD",
                lastPlay = null
            )

        val merged =
            thirdPeriodOpening.mergedWith(secondPeriodState)

        assertEquals("3RD", merged.period)
        assertEquals("19:58", merged.clock)
    }

    @Test
    fun overtimeRanksAfterRegulationPeriods() {
        val overtime =
            LiveGameState(
                awayScore = 3,
                homeScore = 2,
                clock = "4:12",
                period = "OT",
                lastPlay = null
            )

        val merged =
            overtime.mergedWith(thirdPeriodState())

        assertEquals("OT", merged.period)
    }

    @Test
    fun staleOvertimeUpdateDoesNotRollBackToRegulation() {
        val staleOvertime =
            LiveGameState(
                awayScore = 3,
                homeScore = 2,
                clock = "18:00",
                period = "OT",
                lastPlay = null
            )

        val merged =
            staleOvertime.mergedWith(
                thirdPeriodState().copy(period = "OT2")
            )

        assertEquals("OT2", merged.period)
        assertEquals(
            "The rejected stale response must not supply its clock",
            "11:45",
            merged.clock
        )
    }

    @Test
    fun finalUpdateIsAlwaysAcceptedOverAnyEarlierPeriod() {
        val finalUpdate =
            LiveGameState(
                awayScore = 5,
                homeScore = 4,
                clock = null,
                period = "FINAL",
                lastPlay = null
            )

        val merged =
            finalUpdate.mergedWith(secondPeriodState)

        assertEquals("FINAL", merged.period)
        assertNull(merged.clock)
        assertEquals(5, merged.awayScore)
    }

    @Test
    fun intermissionUpdateIsAcceptedAndRemovesUnrunningClock() {
        /*
         * Intermission follows a regulation period: it is a
         * forward transition, so it is accepted. The game clock
         * is not running during intermission; when the provider's
         * intermission report carries no clock, the stale
         * countdown must not survive (same rule as FINAL).
         */
        val intermission =
            LiveGameState(
                awayScore = 3,
                homeScore = 1,
                clock = null,
                period = "INTERMISSION",
                lastPlay = null
            )

        val merged =
            intermission.mergedWith(
                secondPeriodState.copy(period = "1ST")
            )

        assertEquals("INTERMISSION", merged.period)
        assertNull(
            "Intermission must not retain a stale running clock",
            merged.clock
        )
        assertEquals(3, merged.awayScore)
    }

    @Test
    fun intermissionUpdateWithProviderClockKeepsThatClock() {
        val intermission =
            LiveGameState(
                awayScore = 3,
                homeScore = 1,
                clock = "5:00",
                period = "INTERMISSION",
                lastPlay = null
            )

        val merged =
            intermission.mergedWith(secondPeriodState)

        assertEquals("5:00", merged.clock)
        assertEquals("INTERMISSION", merged.period)
    }

    private fun thirdPeriodState() =
        secondPeriodState.copy(
            clock = "11:45",
            period = "3RD"
        )
}