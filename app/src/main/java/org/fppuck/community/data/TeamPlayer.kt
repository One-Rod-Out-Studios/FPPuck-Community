package org.fppuck.community.data

data class TeamPlayer(
    val number: String?,
    val name: String,
    val position: String,
    val rookie: Boolean,

    /**
     * Stable provider (HockeyShift) player id. Present when
     * the roster came from the DigitalShift API; null on
     * scraper-fallback rows, which navigate by name.
     */
    val playerId: String? = null
)