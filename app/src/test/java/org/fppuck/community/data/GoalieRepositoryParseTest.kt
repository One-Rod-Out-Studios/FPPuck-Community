package org.fppuck.community.data

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.lang.reflect.Method

class GoalieRepositoryParseTest {
    @Test
    fun testParseGoaliesRobust() {
        val sampleText = "#\tName\tGP\tW\tL\tT\tOTL\tSA\tGA\tGAA\tSv\tSv%\tSO\tMP\tPIM\tG\tA\n" +
                "1\tGorbitz, Logan\t14\t5\t4\t0\t1\t449\t34\t3.35\t415\t.924\t1\t609:22\t0\t0\t0\n" +
                "31\tO'Shaughnessy, Christopher\t19\t1\t7\t0\t1\t364\t49\t5.14\t315\t.865\t0\t572:17\t0\t0\t0\n" +
                "Admin Login"
        val method: Method = GoalieRepository::class.java.getDeclaredMethod("parseGoaliesRobust", String::class.java)
        method.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val result = method.invoke(GoalieRepository, sampleText) as List<TeamGoalieStat>
        assertEquals(2, result.size)
        val first = result[0]
        assertEquals("1", first.number)
        assertEquals("Rookie flag mismatch: ${first.name}", false, first.rookie)
        assertEquals(false, first.rookie)
        assertEquals("14", first.gamesPlayed)
        assertEquals("5", first.wins)
        assertEquals("4", first.losses)
        assertEquals("0", first.ties)
        assertEquals("1", first.overtimeLosses)
        assertEquals("449", first.shotsAgainst)
        assertEquals("34", first.goalsAgainst)
        assertEquals("3.35", first.goalsAgainstAverage)
        assertEquals("415", first.saves)
        assertEquals(".924", first.savePercent)
        assertEquals("1", first.shutouts)
        assertEquals("609:22", first.minutesPlayed)
        val second = result[1]
        assertEquals("31", second.number)
        assertEquals("Christopher O'Shaughnessy", second.name)
    }
}
