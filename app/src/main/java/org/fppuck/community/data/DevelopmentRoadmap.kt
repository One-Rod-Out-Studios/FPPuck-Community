package org.fppuck.community.data

/** Local editorial data. A missing status deliberately makes no development commitment. */
object DevelopmentRoadmap {
    const val heading = "The Future of FPPuck"
    const val introduction = "Explore the features, improvements, and expansions being considered for future versions of FPPuck."
    const val disclaimer = "Development plans are subject to change. Features listed here do not represent guaranteed additions or release dates."

    val entries: List<RoadmapEntry> = listOf(
        idea("next-game-countdown", "Favorite-team next-game countdown", RoadmapCategory.MINOR_ADDITIONS, 10),
        idea("spoiler-free-mode", "Spoiler-free mode", RoadmapCategory.MINOR_ADDITIONS, 20),
        idea("data-freshness", "Last-updated and data freshness indicators", RoadmapCategory.MINOR_ADDITIONS, 30),
        idea("share-game-cards", "Shareable game and score cards", RoadmapCategory.MINOR_ADDITIONS, 40),
        idea("schedule-date-navigation", "Improved date-based schedule navigation", RoadmapCategory.MINOR_ADDITIONS, 50),
        idea("live-clock", "Improved live-game clock and stoppage information", RoadmapCategory.MINOR_ADDITIONS, 60),
        idea("period-statistics", "Expanded period-by-period statistics", RoadmapCategory.MINOR_ADDITIONS, 70),
        idea("shots-on-goal", "Improved shots-on-goal statistics", RoadmapCategory.MINOR_ADDITIONS, 80),
        idea("player-fun-facts", "Player fun facts", RoadmapCategory.MINOR_ADDITIONS, 90),
        idea("onboarding-tips", "New-user onboarding tips", RoadmapCategory.MINOR_ADDITIONS, 100),
        idea("navigation-improvements", "Navigation and interface improvements", RoadmapCategory.MINOR_ADDITIONS, 110),
        idea("news-sources", "News source list", RoadmapCategory.MINOR_ADDITIONS, 120,
            "A menu page listing every publisher and team site FPPuck gathers news from."),

        // Shipped in 1.0.0: per-team alert switches and All puck drops.
        RoadmapEntry("notification-customization", "Expanded notification customization", RoadmapCategory.MINOR_EXPANSIONS,
            status = RoadmapStatus.COMPLETED, displayOrder = 10, statusVerified = true),
        idea("notification-history", "Notification history", RoadmapCategory.MINOR_EXPANSIONS, 20),
        idea("favorite-player-notifications", "Favorite player notifications", RoadmapCategory.MINOR_EXPANSIONS, 30),
        idea("calendar-integration", "Calendar integration", RoadmapCategory.MINOR_EXPANSIONS, 40),
        idea("statistical-leaders", "League statistical leaders", RoadmapCategory.MINOR_EXPANSIONS, 50),
        idea("team-comparison", "Team comparison tools", RoadmapCategory.MINOR_EXPANSIONS, 60),
        idea("quick-recaps", "Three-sentence postgame Quick Recaps", RoadmapCategory.MINOR_EXPANSIONS, 70),
        idea("transaction-tracking", "Player and team transaction tracking", RoadmapCategory.MINOR_EXPANSIONS, 80),
        idea("live-play-by-play", "Expanded live-game play-by-play", RoadmapCategory.MINOR_EXPANSIONS, 90),
        idea("offline-caching", "Persistent offline access to previously viewed information", RoadmapCategory.MINOR_EXPANSIONS, 100,
            "Keep previously viewed information available without a connection, including after reopening the app, with clear freshness indicators."),
        idea("home-screen-widgets", "Android home screen widgets", RoadmapCategory.MINOR_EXPANSIONS, 110),

        RoadmapEntry("news-aggregation", "FPHL news aggregation", RoadmapCategory.MAJOR_ADDITIONS,
            "Article headlines and hyperlinks to original publishers. Full articles remain with their original publishers.",
            status = RoadmapStatus.COMPLETED, displayOrder = 10, statusVerified = true),
        idea("news-landing-tab", "Dedicated News tab as the primary navigation landing page", RoadmapCategory.MAJOR_ADDITIONS, 20),
        RoadmapEntry("team-news", "Team-specific news feeds", RoadmapCategory.MAJOR_ADDITIONS,
            status = RoadmapStatus.COMPLETED, displayOrder = 30, statusVerified = true),
        idea("player-profiles", "Expanded player profile coverage", RoadmapCategory.MAJOR_ADDITIONS, 40,
            "Build on existing player detail pages with broader player coverage and richer profile information."),
        idea("player-headshots", "Player headshots", RoadmapCategory.MAJOR_ADDITIONS, 50),
        idea("player-biographies", "Player biographies and background information", RoadmapCategory.MAJOR_ADDITIONS, 60),
        idea("player-statistics", "Expanded player career and season statistics", RoadmapCategory.MAJOR_ADDITIONS, 70,
            "Extend existing skater statistics with broader coverage, including goalie-specific career and season information."),
        RoadmapEntry(id = "favorite-players", title = "Favorite players", category = RoadmapCategory.MAJOR_ADDITIONS,
            status = RoadmapStatus.COMPLETED, displayOrder = 80, statusVerified = true),
        idea("youtube-integration", "Official YouTube video integration", RoadmapCategory.MAJOR_ADDITIONS, 90),
        idea("team-videos", "Dedicated team video sections", RoadmapCategory.MAJOR_ADDITIONS, 100),
        idea("global-search", "Global team and player search", RoadmapCategory.MAJOR_ADDITIONS, 110),
        idea("personalized-home", "Personalized home screen", RoadmapCategory.MAJOR_ADDITIONS, 120),
        idea("expanded-achievements", "Expanded user achievement system", RoadmapCategory.MAJOR_ADDITIONS, 130),
        idea("cross-device-sync", "Expanded cross-device profile synchronization", RoadmapCategory.MAJOR_ADDITIONS, 140,
            "Extend existing account-linked favorites synchronization to additional profile details and preferences."),

        idea("web-pwa", "FPPuck Web / Progressive Web Application", RoadmapCategory.MAJOR_EXPANSIONS, 10),
        idea("iphone-browser", "iPhone browser support and Home Screen installation", RoadmapCategory.MAJOR_EXPANSIONS, 20),
        idea("native-ios", "Native iOS application", RoadmapCategory.MAJOR_EXPANSIONS, 30),
        idea("fantasy-gm", "FPPuck Fantasy Draft / General Manager", RoadmapCategory.MAJOR_EXPANSIONS, 40),
        idea("virtual-sportsbook", "FPPuck Virtual Sportsbook using fictional currency only", RoadmapCategory.MAJOR_EXPANSIONS, 50,
            "Completely free-to-play, with no real-money wagering or cash payouts. Virtual currency has no monetary value."),
        idea("fantasy-franchises", "Persistent user-owned fantasy franchises", RoadmapCategory.MAJOR_EXPANSIONS, 60),
        idea("fantasy-competitions", "Competitive weekly and seasonal fantasy competitions", RoadmapCategory.MAJOR_EXPANSIONS, 70),
        idea("fantasy-leaderboards", "Separate fantasy competition leaderboards", RoadmapCategory.MAJOR_EXPANSIONS, 80),
        idea("franchise-history", "Persistent franchise histories and championship records", RoadmapCategory.MAJOR_EXPANSIONS, 90),
        idea("fantasy-ribbons", "Military-inspired fantasy achievement ribbons", RoadmapCategory.MAJOR_EXPANSIONS, 100),
        RoadmapEntry("achievement-devices", "Award ribbons with silver and gold stars", RoadmapCategory.MAJOR_EXPANSIONS,
            "Delivered in 1.0: account ribbons on a Navy-style rack, with silver stars for repeat awards and a gold star at six.",
            status = RoadmapStatus.COMPLETED, displayOrder = 110, statusVerified = true),
        idea("hall-of-fame", "FPPuck Hall of Fame", RoadmapCategory.MAJOR_EXPANSIONS, 120),
    )

    private fun idea(id: String, title: String, category: RoadmapCategory, order: Int, description: String? = null) =
        RoadmapEntry(id = id, title = title, category = category, description = description, displayOrder = order)
}
