package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Regression tests for the live-game refresh data-loss bug.
 *
 * When a live-game update arrives with fields the provider did
 * not (yet) include — a missed score selector, a status line the
 * regex cannot match, a play-by-play table that has not rendered —
 * the partially-null state used to replace the previously complete
 * state outright, erasing information already on screen.
 *
 * [LiveGameState.mergedWith] must therefore keep every field the
 * fresh update is missing, while still honouring fields the fresh
 * update does carry — including the one removal the provider makes
 * explicit: a FINAL period carries no clock, and a stale countdown
 * must not survive that transition.
 */
class LiveGameStateMergeTest {

    private val lastPlay =
        LivePlay(
            type = "Goal",
            teamAbbreviation = "MSM",
            time = "7:26",
            description = "Goal by 17 (Assist: 9, 8)"
        )

    private val completeState =
        LiveGameState(
            awayScore = 3,
            homeScore = 1,
            clock = "7:26",
            period = "1ST",
            lastPlay = lastPlay
        )

    @Test
    fun incompleteUpdatePreservesPreviouslyDisplayedInformation() {
        /*
         * Degraded direct-API shape: scores parsed, but the status
         * line and play-by-play table came back empty.
         */
        val degradedUpdate =
            LiveGameState(
                awayScore = 3,
                homeScore = 1,
                clock = null,
                period = null,
                lastPlay = null
            )

        val merged =
            degradedUpdate.mergedWith(completeState)

        assertEquals(3, merged.awayScore)
        assertEquals(1, merged.homeScore)
        assertEquals("7:26", merged.clock)
        assertEquals("1ST", merged.period)
        assertEquals(lastPlay, merged.lastPlay)
    }

    @Test
    fun updateWithMissingScoresPreservesPreviouslyDisplayedScores() {
        val updateWithoutScores =
            LiveGameState(
                awayScore = null,
                homeScore = null,
                clock = "19:58",
                period = "2ND",
                lastPlay = null
            )

        val merged =
            updateWithoutScores.mergedWith(completeState)

        assertEquals(3, merged.awayScore)
        assertEquals(1, merged.homeScore)
        assertEquals("19:58", merged.clock)
        assertEquals("2ND", merged.period)
        assertEquals(lastPlay, merged.lastPlay)
    }

    @Test
    fun periodAdvanceWithoutNewPlayRetainsLastRecordedPlay() {
        val secondPeriodOpening =
            LiveGameState(
                awayScore = 3,
                homeScore = 1,
                clock = "19:58",
                period = "2ND",
                lastPlay = null
            )

        val merged =
            secondPeriodOpening.mergedWith(completeState)

        assertEquals("19:58", merged.clock)
        assertEquals("2ND", merged.period)
        assertEquals(
            "The last recorded play of the previous period is " +
                "still the last recorded play until a new event " +
                "arrives.",
            lastPlay,
            merged.lastPlay
        )
    }

    @Test
    fun emptyUpdatePreservesEntirePreviousState() {
        val merged =
            LiveGameState().mergedWith(completeState)

        assertEquals(completeState, merged)
    }

    @Test
    fun completeUpdateOverridesEveryPreviouslyDisplayedField() {
        val freshUpdate =
            LiveGameState(
                awayScore = 4,
                homeScore = 2,
                clock = "12:00",
                period = "2ND",
                lastPlay =
                    LivePlay(
                        type = "Shot",
                        teamAbbreviation = "MRM",
                        time = "3:31",
                        description = "Shot on goal"
                    )
            )

        val merged =
            freshUpdate.mergedWith(completeState)

        assertEquals(freshUpdate, merged)
    }

    @Test
    fun finalUpdateDoesNotRetainClockTheProviderRemoved() {
        /*
         * HockeyShift's FINAL status line carries no clock. The
         * provider explicitly removed it: the merged state must
         * not resurrect the stale countdown, while everything the
         * FINAL update does carry (and the last recorded play)
         * survives.
         */
        val finalUpdate =
            LiveGameState(
                awayScore = 3,
                homeScore = 1,
                clock = null,
                period = "FINAL",
                lastPlay = null
            )

        val merged =
            finalUpdate.mergedWith(completeState)

        assertNull(
            "A FINAL period must not retain the removed clock",
            merged.clock
        )
        assertEquals("FINAL", merged.period)
        assertEquals(3, merged.awayScore)
        assertEquals(1, merged.homeScore)
        assertEquals(lastPlay, merged.lastPlay)
        assertEquals("FINAL", merged.statusLabel())
    }

    @Test
    fun finalUpdateWithProviderSuppliedClockKeepsThatClock() {
        /*
         * The direct-API status format can pair a clock with
         * FINAL ("0:00 | FINAL"). That clock belongs to the
         * update itself, so it is kept rather than removed.
         */
        val finalUpdate =
            LiveGameState(
                awayScore = 3,
                homeScore = 1,
                clock = "0:00",
                period = "FINAL",
                lastPlay = lastPlay
            )

        val merged =
            finalUpdate.mergedWith(completeState)

        assertEquals("0:00", merged.clock)
        assertEquals("FINAL", merged.period)
    }

    @Test
    fun mergeWithoutPreviousStateReturnsTheUpdateAsIs() {
        assertSame(
            completeState,
            completeState.mergedWith(null)
        )

        val loneUpdate =
            LiveGameState(awayScore = 1)

        assertSame(
            loneUpdate,
            loneUpdate.mergedWith(null)
        )
    }
}