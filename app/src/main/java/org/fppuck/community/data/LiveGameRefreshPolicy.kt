package org.fppuck.community.data

import java.time.LocalDate

/*
 * Pure polling decisions for live game data.
 *
 * Extracted from the Compose screens so the interval, gating,
 * and backoff choices are unit-testable without Android.
 */
object LiveGameRefreshPolicy {

    /** Poll interval while at least one game is live. */
    const val ACTIVE_GAME_POLL_MS =
        30_000L

    /**
     * Poll interval when today's games are scheduled but none
     * is live yet: puck drop can happen at any moment, so keep
     * a moderate pace without hammering the provider.
     */
    const val WAITING_FOR_PUCK_DROP_POLL_MS =
        120_000L

    /** Poll interval when nothing live or upcoming remains. */
    const val IDLE_POLL_MS =
        300_000L

    /** Live-state poll interval for an active game. */
    const val LIVE_STATE_POLL_MS =
        15_000L

    /** Cap for consecutive-failure backoff. */
    const val BACKOFF_CAP_MS =
        120_000L

    /*
     * A scheduled-game status carries a wall-clock start time
     * ("7:00PM CST"); live statuses carry periods, clocks, or
     * the provider's LIVE/INTERMISSION/FINAL labels.
     */
    private val scheduledTimeRegex =
        Regex(
            """\d{1,2}:\d{2}\s*(AM|PM)\s*[ECMP][DS]T""",
            RegexOption.IGNORE_CASE
        )

    /**
     * True while a game is in progress: today's date, a non-empty
     * status that is neither FINAL nor a scheduled start time.
     */
    fun isActiveGame(
        game: ScoreboardGame,
        today: LocalDate
    ): Boolean {

        if (game.date != today) {

            return false
        }

        val status =
            game.status.trim()

        if (status.isEmpty()) {

            return false
        }

        if (
            status.contains(
                "FINAL",
                ignoreCase = true
            )
        ) {

            return false
        }

        return !scheduledTimeRegex.containsMatchIn(
            status
        )
    }

    /**
     * Scoreboard poll interval: fast while any game is live (or
     * while the scoreboard is still empty — cold start and retry
     * keep the fast pace), moderate while scheduled games remain
     * today, slow once the day is done.
     */
    fun scoreboardPollIntervalMs(
        games: List<ScoreboardGame>,
        today: LocalDate
    ): Long {

        if (games.isEmpty()) {

            return ACTIVE_GAME_POLL_MS
        }

        if (
            games.any {
                isActiveGame(
                    it,
                    today
                )
            }
        ) {

            return ACTIVE_GAME_POLL_MS
        }

        val scheduledToday =
            games.any { game ->
                game.date == today &&
                    !game.status.contains(
                        "FINAL",
                        ignoreCase = true
                    ) &&
                    scheduledTimeRegex.containsMatchIn(
                        game.status
                    )
            }

        return if (scheduledToday) {

            WAITING_FOR_PUCK_DROP_POLL_MS

        } else {

            IDLE_POLL_MS
        }
    }

    /**
     * The live-state pipeline (direct API + WebView bootstrap)
     * is expensive. Only fetch it once the game is actually in
     * progress — scheduled games would otherwise trigger full
     * WebView renders every tick before puck drop.
     */
    fun shouldFetchLiveState(
        game: ScoreboardGame,
        today: LocalDate
    ): Boolean =
        isActiveGame(
            game,
            today
        )

    /**
     * Exponential retry window after consecutive failures:
     * base * 2^n, capped. n=1 skips one poll interval, n=2 two,
     * and long outages settle at the cap instead of hammering.
     */
    fun backoffDelayMs(
        consecutiveFailures: Int,
        baseMs: Long =
            LIVE_STATE_POLL_MS,
        capMs: Long =
            BACKOFF_CAP_MS
    ): Long {

        if (consecutiveFailures <= 0) {

            return 0L
        }

        var delay = baseMs

        repeat(
            consecutiveFailures
        ) {
            delay =
                if (delay >= capMs) {

                    capMs

                } else {

                    delay * 2
                }
        }

        return delay
    }
}