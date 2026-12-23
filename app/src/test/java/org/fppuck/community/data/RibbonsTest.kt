package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RibbonsTest {
    @Test fun starsFollowTheRule() {
        assertEquals(RibbonStars(0, 0), Ribbons.stars(1))
        assertEquals(RibbonStars(1, 0), Ribbons.stars(2))
        assertEquals(RibbonStars(4, 0), Ribbons.stars(5))
        assertEquals(RibbonStars(0, 1), Ribbons.stars(6))
        assertEquals(RibbonStars(0, 1), Ribbons.stars(30))
        assertEquals("Plain ribbon", Ribbons.deviceLabel(1))
        assertEquals("1 silver star", Ribbons.deviceLabel(2))
        assertEquals("3 silver stars", Ribbons.deviceLabel(4))
        assertEquals("Gold star", Ribbons.deviceLabel(9))
    }

    @Test fun rackPutsTheShortRowOnTopWithTheSeniorRibbons() {
        assertEquals(emptyList<List<Int>>(), Ribbons.rackRows(emptyList<Int>()))
        assertEquals(listOf(listOf(1)), Ribbons.rackRows(listOf(1)))
        assertEquals(listOf(listOf(1, 2, 3)), Ribbons.rackRows(listOf(1, 2, 3)))
        assertEquals(listOf(listOf(1), listOf(2, 3, 4)), Ribbons.rackRows(listOf(1, 2, 3, 4)))
        assertEquals(listOf(listOf(1, 2), listOf(3, 4, 5)), Ribbons.rackRows(listOf(1, 2, 3, 4, 5)))
        assertEquals(listOf(listOf(1, 2, 3), listOf(4, 5, 6)), Ribbons.rackRows((1..6).toList()))
    }

    @Test fun orderedUsesPrecedenceAndDropsUnknownCodes() {
        val got = Ribbons.ordered(listOf(
            AccountBadge("season-veteran", "Season Veteran", 2, listOf("2025-26", "2026-27")),
            AccountBadge("future-award", "Future", 1),
            AccountBadge("closed-tester", "Closed Test Team"),
            AccountBadge("founder", "Founder's Badge"),
        ))
        assertEquals(listOf("founder", "closed-tester", "season-veteran"), got.map { it.code })
    }

    @Test fun everyServerBadgeHasARibbon() {
        for (code in listOf("founder", "closed-tester", "contributor", "bug-hunter", "season-veteran")) {
            assertEquals(code, Ribbons.spec(code)?.code)
        }
    }
}
