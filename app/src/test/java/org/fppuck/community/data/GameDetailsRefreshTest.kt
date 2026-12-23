package org.fppuck.community.data

import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class GameDetailsRefreshTest {
    private val shell = GameDetailsData("42", "Landers Center", emptyList(), emptyList(),
        emptyList(), emptyList(), emptyList(), emptyList(), null, null, null)
    private val rows = listOf("Shock", "Monarchs").map { GamePeriodBreakdown(it, 0, 0, 0, 0) }
    private val populated = shell.copy(periodScores = rows, shots = rows)

    @Test fun partialRefreshPreservesLastGameSnapshot() {
        assertSame(populated, shell.withPreviousBoxscore(populated))
        assertSame(populated, populated.copy(shots = rows.take(1)).withPreviousBoxscore(populated))
        assertNull(shell.withPreviousBoxscore(null))
        assertNull(shell.copy(gameId = "43").withPreviousBoxscore(populated))
    }

    @Test fun completeUpdatesIncludingCorrectionsAreAccepted() {
        val earlier = populated.copy(periodScores = rows.map { it.copy(first = 1, total = 1) })
        assertSame(populated, populated.withPreviousBoxscore(earlier))
    }
}
