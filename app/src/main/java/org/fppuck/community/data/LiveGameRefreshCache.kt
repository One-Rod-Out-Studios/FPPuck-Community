package org.fppuck.community.data

/*
 * Ordering, freshness, and backoff bookkeeping for live-game
 * fetches.
 *
 * Pure JVM: no Android, no network — the fetch pipeline in
 * [LiveGameRepository] delegates its cache decisions here so
 * they are unit-testable.
 *
 * Callers must serialize access (LiveGameRepository holds a
 * mutex around fetches); the sequence counter itself is atomic.
 */
internal class LiveGameRefreshCache(
    private val nowMillis: () -> Long =
        { System.currentTimeMillis() }
) {

    private data class Entry(
        val state: LiveGameState,
        val cachedAtMillis: Long
    )

    private data class Failure(
        val consecutiveCount: Int,
        val atMillis: Long
    )

    private val entries =
        mutableMapOf<String, Entry>()

    private val failures =
        mutableMapOf<String, Failure>()

    /*
     * Monotonic fetch counter. Every network attempt takes a
     * token before it starts; a result may only be committed
     * while no newer attempt has begun, so a slow response that
     * completes after a newer one can never overwrite it.
     */
    private val sequence =
        java.util.concurrent.atomic.AtomicLong(0)

    /** Take a commit token before a network attempt. */
    fun beginFetch(
        gameId: String
    ): Long =
        sequence.incrementAndGet()

    /** Fresh cached state, or null once aged out. */
    fun cachedState(
        gameId: String,
        maxAgeMillis: Long
    ): LiveGameState? {

        val entry =
            entries[gameId]
                ?: return null

        return if (
            nowMillis() -
                entry.cachedAtMillis <
            maxAgeMillis
        ) {

            entry.state

        } else {

            null
        }
    }

    /**
     * Last committed state regardless of age — the fallback
     * served while a fetch fails or is backed off.
     */
    fun lastKnownState(
        gameId: String
    ): LiveGameState? =
        entries[gameId]?.state

    /**
     * Store a parsed state. Rejected when a newer fetch has
     * begun since this one started (out-of-order response):
     * the newer fetch owns the cache now.
     */
    fun commit(
        gameId: String,
        state: LiveGameState,
        fetchSequence: Long
    ): Boolean {

        if (
            fetchSequence <
            sequence.get()
        ) {

            return false
        }

        entries[gameId] =
            Entry(
                state = state,
                cachedAtMillis =
                    nowMillis()
            )

        failures.remove(gameId)

        return true
    }

    /** Track a failed fetch for backoff. */
    fun recordFailure(
        gameId: String
    ) {

        val previous =
            failures[gameId]

        failures[gameId] =
            Failure(
                consecutiveCount =
                    (previous?.consecutiveCount
                        ?: 0) +
                        1,
                atMillis =
                    nowMillis()
            )
    }

    /**
     * True while this game's retry window is still open after
     * consecutive failures.
     */
    fun isBackedOff(
        gameId: String
    ): Boolean {

        val failure =
            failures[gameId]
                ?: return false

        val window =
            LiveGameRefreshPolicy.backoffDelayMs(
                failure.consecutiveCount
            )

        return nowMillis() -
            failure.atMillis <
            window
    }
}