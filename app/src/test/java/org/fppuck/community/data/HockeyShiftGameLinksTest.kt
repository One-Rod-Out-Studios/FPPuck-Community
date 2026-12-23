package org.fppuck.community.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoreboardGameTest {
    private val incident = ScoreboardGame(LocalDate.of(2026, 11, 28), "BKF", "MSM", 1, 3, "3RD")

    @Test fun resolvesExactDatedScheduleRowWithoutStaticGameNumber() {
        assertEquals("1309210", chooseHockeyShiftGameId(emptyList(),
            "MATCH|||1309210|||2026-11-28|||BKF|||MSM", incident))
    }

    @Test fun scoreChangesWhileLoadingDoNotChangeGameIdentity() {
        assertEquals("1309210", chooseHockeyShiftGameId(emptyList(),
            "TICKER|||1309210|||SAT NOV 28|||BKF 2 MSM 3 3RD", incident))
    }

    @Test fun dateTeamsAndHomeAwayOrientationRemainStrict() {
        for (line in listOf("MATCH|||1309210|||2026-11-27|||BKF|||MSM",
            "MATCH|||1309210|||2026-11-28|||MSM|||BKF",
            "MATCH|||1309210|||2026-11-28|||MRM|||TOP",
            "TICKER|||1309210|||FRI NOV 27|||BKF 1 MSM 3 FINAL")) {
            assertNull(chooseHockeyShiftGameId(emptyList(), line, incident))
        }
    }

    @Test fun conflictingSourcesOrDuplicateMatchupsCannotSelectTheWrongGame() {
        val dated = "MATCH|||1309210|||2026-11-28|||BKF|||MSM"
        assertNull(chooseHockeyShiftGameId(listOf("1309211"), dated, incident))
        assertNull(chooseHockeyShiftGameId(emptyList(), dated + "\nMATCH|||1309211|||2026-11-28|||BKF|||MSM", incident))
        assertEquals("1309210", chooseHockeyShiftGameId(listOf("1309210", "1309210"), dated, incident))
    }

    @Test fun malformedOrMissingMatchIdsAreNotUsableUrls() {
        for (id in listOf("", "0", "01309210", "+1309210", " 1309210", "../1309210", "1309210/boxscore", "999999999999999999")) {
            assertNull(chooseHockeyShiftGameId(emptyList(), "MATCH|||$id|||2026-11-28|||BKF|||MSM", incident))
        }
    }

    @Test
    fun resolvesHockeyShiftTickerId() {
        val game = ScoreboardGame(LocalDate.of(2026, 11, 7), "BRB", "TCT", 3, 4, "FINAL")
        val id = resolveHockeyShiftTickerId("TICKER|||1309148|||SAT NOV 7|||BRB 3 TCT 4 FINAL", game)
        assertEquals("1309148", id)
    }

    @Test
    fun parsesShotsOnGoalTotals() {
        val rows = listOf(
            "SHOTS",
            "Team\t1st\t2nd\t3rd\tT",
            "BRB\t2\t2\t2\t6",
            "TCT\t3\t3\t3\t9"
        )
        val shots = parseShotsOnGoal(rows)
        assertEquals(listOf(6, 9), shots.map { it.total })

        val more = listOf(
            "SHOTS",
            "Team\t1st\t2nd\t3rd\tT",
            "BRB\t4\t4\t3\t11",
            "TCT\t5\t4\t5\t14"
        )
        assertEquals(listOf(11, 14), parseShotsOnGoal(more).map { it.total })
    }
}
