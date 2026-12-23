package org.fppuck.community.ui.screens

enum class AppScreen(val sidebarLabel: String? = null) {
    HOME,
    SCHEDULE,
    TEAMS,
    TEAM_DETAILS,
    GAME_DETAILS,
    STANDINGS,
    MORE("Glossary"),
    PLAYER_DETAILS,
    ACCOUNT("Account & Badges"),
    APPEARANCE("Appearance"),
    FAVORITES("Manage Favorites"),
    NOTIFICATIONS("Notifications"),
    ACHIEVEMENTS("Achievements"),
    PATCH_NOTES("Patch Notes"),
    ROADMAP("Development Roadmap"),
    SUPPORT("Support & Contact"),
    ABOUT("About FPPuck"),
    PRIVACY("Privacy Policy"),
}
