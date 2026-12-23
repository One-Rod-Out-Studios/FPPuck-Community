package org.fppuck.community.ui.theme

import androidx.compose.ui.graphics.Color

/** Primary club colours used for the stripe on each game card. */
object TeamColors {
    private val colors = mapOf(
        "BBB" to Color(0xFF1E9E55), // Binghamton Black Bears green
        "DHT" to Color(0xFFF08A1C), // Danbury Hat Tricks orange
        "BRB" to Color(0xFF2E63C8), // Blue Ridge Bobcats blue
        "TCT" to Color(0xFFC8102E), // Twin City Thunderbirds red
        "IND" to Color(0xFFC9A227), // Indiana Sentinels gold
        "MCR" to Color(0xFF7B2FA6), // Motor City Rockers purple
        "PHP" to Color(0xFFD7263D), // Port Huron Prowlers red
        "WTW" to Color(0xFF8C9AB0), // Watertown Wolves silver
        "MSM" to Color(0xFF6A3FB5), // Mid-South Monarchs royal purple
        "MRM" to Color(0xFF0F8A7E), // Monroe Moccasins teal
        "BKF" to Color(0xFF1C9AD6), // Baton Rouge Kingfish blue
        "CRD" to Color(0xFFD9481C), // Columbus River Dragons orange-red
        "MNL" to Color(0xFF2BB673), // Minnesota Northern Lights green
        "TOP" to Color(0xFFE0A100), // Topeka Scarecrows harvest gold
        "SCK" to Color(0xFF1F4FA3), // Stockton Thunder blue
        "FRF" to Color(0xFFB5121B), // Fresno Falcons red
        "OCS" to Color(0xFF00A3AD), // Oceanside Shock aqua
    )

    fun of(abbreviation: String?): Color = colors[abbreviation?.uppercase()] ?: Color(0xFF3A4A68)
}
