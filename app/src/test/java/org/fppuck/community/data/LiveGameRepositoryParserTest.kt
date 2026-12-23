package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Characterization tests for the parse stage of the live-state
 * pipeline.
 *
 * They document WHY the refresh data-loss bug existed: a healthy
 * feed parses into a complete state, but a partially degraded
 * feed (DigitalShift partials missing the status line or the
 * play-by-play table, or a WebView render missing those sections)
 * still yields a NON-NULL state with null fields. Before the merge
 * fix, such a state overwrote the complete state on screen.
 *
 * The fixtures mirror the selectors and formats the parsers
 * actually consume: ".title.center.score" elements, a
 * "MM:SS | PERIOD" status line, and a PLAY/TEAM/TIME table.
 */
class LiveGameRepositoryParserTest {

    private val healthyGameHtml =
        """
        <div class="game">
          <div class="title center score">3</div>
          <div class="title center score">1</div>
          <div class="status">12:34 | 1ST</div>
        </div>
        """.trimIndent()

    private val healthyPlayByPlayHtml =
        """
        <table>
          <tr>
            <th>Play</th><th>Team</th><th>Time</th><th>Description</th>
          </tr>
          <tr>
            <td>Goal</td><td>MSM</td><td>12:34</td>
            <td>Goal by 17 (Assist: 9, 8)</td>
          </tr>
          <tr>
            <td>Shot</td><td>MRM</td><td>08:10</td>
            <td>Shot on goal</td>
          </tr>
        </table>
        """.trimIndent()

    /*
     * Status line gone (intermission text the clock regex cannot
     * match) and the play-by-play table replaced by a boxscore
     * table the PLAY/TIME header filter rejects.
     */
    private val degradedGameHtml =
        """
        <div class="game">
          <div class="title center score">3</div>
          <div class="title center score">1</div>
          <div class="status">INTERMISSION</div>
        </div>
        """.trimIndent()

    private val degradedPlayByPlayHtml =
        """
        <table>
          <tr>
            <th>Period</th><th>Team</th><th>Score</th>
          </tr>
          <tr>
            <td>1</td><td>MSM</td><td>3</td>
          </tr>
        </table>
        """.trimIndent()

    private val healthyRenderedText =
        """
        Away
        MSM
        3
        Home
        MRM
        1
        12:34 | 1ST
        PLAY TEAM TIME
        Goal
        MSM 12:34
        Goal by 17 (Assist: 9, 8)
        """.trimIndent()

    /*
     * Scoreboard section rendered, but no status line and no
     * play-by-play feed yet.
     */
    private val degradedRenderedText =
        """
        Away
        MSM
        3
        Home
        MRM
        1
        """.trimIndent()

    @Test
    fun directApiParserProducesCompleteStateFromHealthyPartials() {
        val state =
            LiveGameRepository.parseDirectApiState(
                gameHtml = healthyGameHtml,
                playByPlayHtml = healthyPlayByPlayHtml
            )

        assertNotNull(state)
        assertEquals(3, state?.awayScore)
        assertEquals(1, state?.homeScore)
        assertEquals("1ST", state?.period)
        /*
         * 12:34 elapsed of a 20:00 period -> 7:26 remaining.
         */
        assertEquals("7:26", state?.clock)
        assertEquals("Goal", state?.lastPlay?.type)
        assertEquals("MSM", state?.lastPlay?.teamAbbreviation)
        assertEquals("7:26", state?.lastPlay?.time)
    }

    @Test
    fun directApiParserProducesIncompleteNonNullStateWhenFeedPartiallyDegrades() {
        val state =
            LiveGameRepository.parseDirectApiState(
                gameHtml = degradedGameHtml,
                playByPlayHtml = degradedPlayByPlayHtml
            )

        /*
         * Non-null overall (the scores parsed), yet clock, period
         * and lastPlay are null. This is the exact shape that used
         * to erase the previously complete state on screen.
         */
        assertNotNull(state)
        assertEquals(3, state?.awayScore)
        assertEquals(1, state?.homeScore)
        assertNull(state?.clock)
        assertNull(state?.period)
        assertNull(state?.lastPlay)
    }

    @Test
    fun directApiParserRejectsCompletelyEmptyFeed() {
        val state =
            LiveGameRepository.parseDirectApiState(
                gameHtml = "<div class=\"game\"></div>",
                playByPlayHtml = "<div></div>"
            )

        assertNull(state)
    }

    @Test
    fun webViewParserProducesCompleteStateFromHealthyRender() {
        val state =
            LiveGameRepository.parseLiveState(healthyRenderedText)

        assertNotNull(state)
        assertEquals(3, state?.awayScore)
        assertEquals(1, state?.homeScore)
        assertEquals("1ST", state?.period)
        assertEquals("7:26", state?.clock)
        assertEquals("Goal", state?.lastPlay?.type)
        assertEquals("MSM", state?.lastPlay?.teamAbbreviation)
    }

    @Test
    fun webViewParserProducesIncompleteNonNullStateWhenSectionsMissing() {
        val state =
            LiveGameRepository.parseLiveState(degradedRenderedText)

        /*
         * Away/Home markers present, so the parse succeeds — but
         * without a status line or play feed, clock, period and
         * lastPlay are null. Non-null, incomplete, and (before the
         * merge fix) destructive when it replaced a full state.
         */
        assertNotNull(state)
        assertEquals(3, state?.awayScore)
        assertEquals(1, state?.homeScore)
        assertNull(state?.clock)
        assertNull(state?.period)
        assertNull(state?.lastPlay)
    }

    @Test
    fun webViewParserRejectsRenderWithoutScoreboard() {
        val state =
            LiveGameRepository.parseLiveState(
                """
                PLAY TEAM TIME
                Goal
                MSM 12:34
                """.trimIndent()
            )

        assertNull(state)
    }
}