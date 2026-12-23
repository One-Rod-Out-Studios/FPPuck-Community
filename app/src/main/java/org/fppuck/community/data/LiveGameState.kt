package org.fppuck.community.data

data class LiveGameState(
    val awayScore: Int? = null,
    val homeScore: Int? = null,
    val clock: String? = null,
    val period: String? = null,
    val lastPlay: LivePlay? = null
) {
    /*
     * Field-wise merge for live updates.
     *
     * A transient parse can come back missing fields the last
     * known state already had (missed selectors, absent tables),
     * and replacing the state outright used to erase information
     * already on screen. Each field therefore falls back to the
     * previous state when the fresh update lacks it.
     *
     * The one exception is data the provider explicitly removes:
     * a FINAL period report carries no game clock (HockeyShift's
     * finished-game status line has no clock), so a FINAL update
     * without its own clock drops the clock instead of letting a
     * stale countdown survive the transition.
     */
    fun mergedWith(
        previous: LiveGameState?
    ): LiveGameState {

        if (previous == null) {

            return this
        }

        /*
         * A game state only moves forward in time. An update
         * whose period ranks strictly older than the displayed
         * period is a stale response — a slow request that
         * completed after a newer one — and must not roll the
         * display backwards, even though every one of its
         * fields parses.
         */
        if (
            isOlderPeriod(
                period,
                previous.period
            )
        ) {

            return previous
        }

        val cleanPeriod =
            period
                ?.trim()
                ?.uppercase()

        /*
         * Data the provider explicitly removes: a FINAL or
         * INTERMISSION report carries no game clock (the clock
         * is not running), so such an update without its own
         * clock drops the clock instead of letting a stale
         * countdown survive the transition.
         */
        val providerRemovedClock =
            clock == null &&
                cleanPeriod != null &&
                (
                    cleanPeriod.contains(
                        "FINAL"
                    ) ||
                        cleanPeriod.contains(
                            "INTERMISSION"
                        )
                )

        return LiveGameState(
            awayScore =
                awayScore
                    ?: previous.awayScore,

            homeScore =
                homeScore
                    ?: previous.homeScore,

            clock =
                if (providerRemovedClock) {
                    null
                } else {
                    clock
                        ?: previous.clock
                },

            period =
                period
                    ?: previous.period,

            lastPlay =
                lastPlay
                    ?: previous.lastPlay
        )
    }

    fun statusLabel(): String? {

        val cleanPeriod =
            period
                ?.trim()
                ?.takeIf {
                    it.isNotEmpty()
                }
                ?.uppercase()

        val cleanClock =
            clock
                ?.trim()
                ?.takeIf {
                    it.isNotEmpty()
                }

        return when {

            cleanPeriod == null ->
                null

            cleanPeriod.contains(
                "FINAL",
                ignoreCase = true
            ) ->
                "FINAL"

            cleanClock != null ->
                "$cleanPeriod $cleanClock"

            else ->
                cleanPeriod
        }
    }

    /*
     * Forward-time ranking of provider period labels. Unknown
     * labels (INTERMISSION, unparsed status lines) cannot be
     * ordered against each other and rank as -1, so they never
     * count as "older" and fall through to the field-wise merge.
     */
    private fun periodOrderRank(
        period: String?
    ): Int =
        when (
            period
                ?.trim()
                ?.uppercase()
        ) {
            "1ST" -> 1
            "2ND" -> 2
            "3RD" -> 3
            "OT",
            "OT1" -> 4
            "OT2" -> 5
            "OT3" -> 6
            "SO" -> 7
            "FINAL" -> 8
            else -> -1
        }

    private fun isOlderPeriod(
        incoming: String?,
        previous: String?
    ): Boolean {

        val incomingRank =
            periodOrderRank(
                incoming
            )

        val previousRank =
            periodOrderRank(
                previous
            )

        return incomingRank > 0 &&
            previousRank > 0 &&
            incomingRank < previousRank
    }
}

data class LivePlay(
    val type: String,
    val teamAbbreviation: String? = null,
    val time: String? = null,
    val description: String = ""
)
