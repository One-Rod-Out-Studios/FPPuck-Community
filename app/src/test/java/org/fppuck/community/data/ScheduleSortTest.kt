package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleSortTest {
    @Test
    fun sortChronologicallyWithOutOfOrderInput() {
        val table = """<table><tbody ng-init='ctrl.schedule=[
    {"type":"game","number":"1","date":"2026-12-30","time":"12:00","time_zone":"UTC","away_team":"A","home_team":"B"},
    {"type":"game","number":"2","date":"2026-12-31","time":"10:00","time_zone":"UTC","away_team":"C","home_team":"D"},
    {"type":"game","number":"3","date":"2027-01-01","away_team":"E","home_team":"F"},
    {"type":"game","number":"4","date":"2027-01-01","time":"00:00","time_zone":"UTC","away_team":"G","home_team":"H"}
]'></tbody></table>"""
        val games = DigitalShiftApi.parseScheduleFragment(table)
        val order = games.map { it.gameNumber }
        assertEquals(listOf(1, 2, 4, 3), order)
    }
}
