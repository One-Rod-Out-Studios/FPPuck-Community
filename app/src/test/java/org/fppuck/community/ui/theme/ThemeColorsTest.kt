package org.fppuck.community.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ThemeColorsTest {
    @Test
    fun rinkAtNightTokens() {
        assertEquals(Color(0xFF07101F), FppuckBackground)
        assertEquals(Color(0xFF2F7BFF), FppuckAccent)
        assertEquals(Color(0xFFF2F6FC), RinkIce)
        assertEquals(Color(0xFF0B1630), RinkInk)
    }

    @Test
    fun everyClubHasItsOwnStripeColor() {
        val codes = listOf("BBB","DHT","BRB","TCT","IND","MCR","PHP","WTW","MSM","MRM","BKF","CRD","MNL","TOP","SCK","FRF","OCS")
        assertEquals(17, codes.map { TeamColors.of(it) }.toSet().size)
        assertNotEquals(TeamColors.of("BBB"), TeamColors.of("unknown"))
    }
}
