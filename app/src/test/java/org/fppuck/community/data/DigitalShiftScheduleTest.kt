package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class DigitalShiftScheduleTest {
    @Test
    fun rescheduledSeriesKeepsBothDatesAndTheNeighboringPuckDrop() {
        val table = """<table><tbody ng-init='ctrl.schedule=[
            {"type":"game","number":"164","date":"2026-12-10","time":"19:00","time_zone":"US/Central","away_team":"Monroe Moccasins","home_team":"Mid-South Monarchs"},
            {"type":"game","number":"157","date":"2026-12-11","time":"19:05","time_zone":"US/Eastern","away_team":"Binghamton Black Bears","home_team":"Port Huron Prowlers","watch_live_url":"https://example.org/157"},
            {"type":"game","number":"156","date":"2026-12-09","time":null,"away_team":"Monroe Moccasins","home_team":"Mid-South Monarchs"}
        ]'></tbody></table>"""

        val games = DigitalShiftApi.parseScheduleFragment(table + table)
        assertEquals(listOf(156, 164, 157), games.map { it.gameNumber })
        assertEquals(listOf("2026-12-09", "2026-12-10"),
            games.filter { it.awayTeam == "Monroe Moccasins" }.map { it.date.toString() })
        assertNull(games.first().sourceStartDateTime)
        assertEquals(Instant.parse("2026-12-11T01:00:00Z"), games[1].sourceStartDateTime?.toInstant())
        assertEquals(Instant.parse("2026-12-12T00:05:00Z"), games.last().sourceStartDateTime?.toInstant())
        assertEquals("https://example.org/157", games.last().watchUrl)
    }
}
