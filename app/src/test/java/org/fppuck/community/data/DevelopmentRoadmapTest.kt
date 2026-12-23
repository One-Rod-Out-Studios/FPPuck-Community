package org.fppuck.community.data

import org.junit.Assert.*
import org.junit.Test

class DevelopmentRoadmapTest {
    @Test fun originalIdeasHaveUniqueStableIdsAndNoInventedPublicStatuses() {
        val entries = DevelopmentRoadmap.entries
        assertEquals(49, entries.size)
        assertEquals(entries.size, entries.map { it.id }.toSet().size)
        assertTrue(entries.all { it.id.matches(Regex("[a-z0-9]+(?:-[a-z0-9]+)*")) })
        val visible = RoadmapCategory.entries.flatMap { publicRoadmapEntries(entries, it) }
        assertEquals(44, visible.size)
        assertEquals(setOf("favorite-players", "news-aggregation", "team-news", "notification-customization", "achievement-devices"), (entries - visible.toSet()).map { it.id }.toSet())
        assertTrue(visible.all { it.status == null && it.publicStatusLabel == null })
        assertEquals(listOf(12, 10, 11, 11), RoadmapCategory.entries.map { publicRoadmapEntries(entries, it).size })
    }

    @Test fun implementedFavoritesAreArchivedWhilePartialExpansionsRemain() {
        val archive = DevelopmentRoadmap.entries.single { it.id == "favorite-players" }
        assertEquals(RoadmapStatus.COMPLETED, archive.status)
        assertTrue(archive.statusVerified)
        assertFalse(publicRoadmapEntries(DevelopmentRoadmap.entries, archive.category).contains(archive))
        for (id in listOf("player-profiles", "player-statistics", "cross-device-sync", "offline-caching")) {
            val entry = DevelopmentRoadmap.entries.single { it.id == id }
            assertTrue(publicRoadmapEntries(DevelopmentRoadmap.entries, entry.category).contains(entry))
            assertFalse(entry.description.isNullOrBlank())
        }
    }

    @Test fun publicCopyKeepsNewsAttributionAndFreeFictionalFantasyRestrictions() {
        assertEquals("The Future of FPPuck", DevelopmentRoadmap.heading)
        assertEquals("Explore the features, improvements, and expansions being considered for future versions of FPPuck.", DevelopmentRoadmap.introduction)
        assertEquals("Development plans are subject to change. Features listed here do not represent guaranteed additions or release dates.", DevelopmentRoadmap.disclaimer)
        val news = DevelopmentRoadmap.entries.single { it.id == "news-aggregation" }.description.orEmpty()
        assertTrue(news.contains("headlines")); assertTrue(news.contains("hyperlinks")); assertTrue(news.contains("original publishers"))
        val fantasy = DevelopmentRoadmap.entries.single { it.id == "virtual-sportsbook" }.description.orEmpty()
        for (rule in listOf("free-to-play", "no real-money wagering", "cash payouts", "no monetary value")) assertTrue(rule, fantasy.contains(rule))
        val publicText = (listOf(DevelopmentRoadmap.heading, DevelopmentRoadmap.introduction, DevelopmentRoadmap.disclaimer) +
            DevelopmentRoadmap.entries.flatMap { listOf(it.title, it.description.orEmpty()) }).joinToString("\n")
        for (privateTerm in listOf("github.com", "api/", "beta testing", "credential")) {
            assertFalse(privateTerm, publicText.contains(privateTerm, ignoreCase = true))
        }
    }
}
