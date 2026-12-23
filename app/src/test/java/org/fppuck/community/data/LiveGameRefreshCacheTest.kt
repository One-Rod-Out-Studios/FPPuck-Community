package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for the live-fetch cache core.
 *
 * Two failure modes of the original pipeline live here:
 *
 * 1. OUT-OF-ORDER RESPONSES. Two fetches can overlap (the
 *    15-second loop and a manual REFRESH, or two screens). The
 *    mutex serializes them, but completion order can invert
 *    relative to start order. A response that began before the
 *    newest fetch must never overwrite the newer result.
 *
 * 2. FAILURE STORMS. With a fixed poll interval and no backoff,
 *    a provider outage turns every tick into a full fetch
 *    attempt (WebView render + direct API). Consecutive
 *    failures must open an exponentially growing retry window.
 */
class LiveGameRefreshCacheTest {

    private var nowMillis =
        1_000_000L

    private fun newCache() =
        LiveGameRefreshCache {
            nowMillis
        }

    private val firstPeriodState =
        LiveGameState(
            awayScore = 2,
            homeScore = 1,
            clock = "12:00",
            period = "1ST"
        )

    @Test
    fun committedStateBecomesLastKnownState() {

        val cache =
            newCache()

        val sequence =
            cache.beginFetch("g1")

        assertTrue(
            cache.commit(
                "g1",
                firstPeriodState,
                sequence
            )
        )

        assertEquals(
            firstPeriodState,
            cache.lastKnownState("g1")
        )
    }

    @Test
    fun cachedStateIsServedWhileFreshAndHiddenWhenAged() {

        val cache =
            newCache()

        cache.commit(
            "g1",
            firstPeriodState,
            cache.beginFetch("g1")
        )

        nowMillis += 7_999

        assertEquals(
            firstPeriodState,
            cache.cachedState(
                "g1",
                maxAgeMillis = 8_000
            )
        )

        nowMillis += 1

        assertNull(
            cache.cachedState(
                "g1",
                maxAgeMillis = 8_000
            )
        )

        assertEquals(
            "An aged cache entry is still the " +
                "last known state for failure fallbacks",
            firstPeriodState,
            cache.lastKnownState("g1")
        )
    }

    @Test
    fun staleResponseCannotOverwriteNewerCommit() {

        val cache =
            newCache()

        /*
         * Request A begins, then request B begins while A is
         * still in flight. B completes first and commits; A's
         * older result must then be rejected.
         */
        val aSequence =
            cache.beginFetch("g1")

        nowMillis += 100

        val bSequence =
            cache.beginFetch("g1")

        val newerState =
            firstPeriodState.copy(
                awayScore = 3
            )

        assertTrue(
            cache.commit(
                "g1",
                newerState,
                bSequence
            )
        )

        val olderState =
            firstPeriodState.copy(
                awayScore = 1
            )

        assertFalse(
            "A response that began before the newest fetch " +
                "must not overwrite it",
            cache.commit(
                "g1",
                olderState,
                aSequence
            )
        )

        assertEquals(
            newerState,
            cache.lastKnownState("g1")
        )
    }

    @Test
    fun inOrderFetchesCommitNormally() {

        val cache =
            newCache()

        val first =
            cache.beginFetch("g1")

        assertTrue(
            cache.commit(
                "g1",
                firstPeriodState,
                first
            )
        )

        val second =
            cache.beginFetch("g1")

        val updated =
            firstPeriodState.copy(
                homeScore = 2
            )

        assertTrue(
            cache.commit(
                "g1",
                updated,
                second
            )
        )

        assertEquals(
            updated,
            cache.lastKnownState("g1")
        )
    }

    @Test
    fun failureOpensBackoffWindowAndSuccessClearsIt() {

        val cache =
            newCache()

        assertFalse(
            cache.isBackedOff("g1")
        )

        cache.recordFailure("g1")

        val window =
            LiveGameRefreshPolicy.backoffDelayMs(1)

        assertTrue(
            cache.isBackedOff("g1")
        )

        nowMillis += window - 1

        assertTrue(
            cache.isBackedOff("g1")
        )

        nowMillis += 1

        assertFalse(
            cache.isBackedOff("g1")
        )

        /*
         * A second failure re-opens the window; a successful
         * commit closes it again.
         */
        cache.recordFailure("g1")

        assertTrue(
            cache.isBackedOff("g1")
        )

        cache.commit(
            "g1",
            firstPeriodState,
            cache.beginFetch("g1")
        )

        assertFalse(
            cache.isBackedOff("g1")
        )
    }

    @Test
    fun consecutiveFailuresExtendTheBackoffWindow() {

        val cache =
            newCache()

        cache.recordFailure("g1")
        cache.recordFailure("g1")

        val twoFailures =
            LiveGameRefreshPolicy.backoffDelayMs(2)

        val oneFailure =
            LiveGameRefreshPolicy.backoffDelayMs(1)

        assertTrue(
            twoFailures > oneFailure
        )

        nowMillis += twoFailures - 1

        assertTrue(
            cache.isBackedOff("g1")
        )
    }

    @Test
    fun gamesTrackBackoffIndependently() {

        val cache =
            newCache()

        cache.recordFailure("g1")

        assertTrue(
            cache.isBackedOff("g1")
        )

        assertFalse(
            cache.isBackedOff("g2")
        )
    }
}