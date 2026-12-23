package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Tests for the public Development Roadmap model: category grouping, public-page filtering
 * (visibility, completed, cancelled), deterministic displayOrder/id ordering that never mutates
 * the caller's list, verified/approved status labels, the seven status labels and four category
 * titles, and construction validation of blank identifiers/titles and negative ordering.
 */
class RoadmapModelTest {

    private fun entry(
        id: String,
        category: RoadmapCategory = RoadmapCategory.MINOR_ADDITIONS,
        status: RoadmapStatus? = RoadmapStatus.PLANNED,
        displayOrder: Int = 0,
        visible: Boolean = true,
        verified: Boolean = false,
        approved: Boolean = false,
        description: String? = null,
    ) = RoadmapEntry(
        id = id,
        title = "Title $id",
        category = category,
        description = description,
        status = status,
        displayOrder = displayOrder,
        visible = visible,
        statusVerified = verified,
        statusApproved = approved,
    )

    @Test
    fun keepsOnlyTheRequestedCategory() {
        val entries = listOf(
            entry("minor-a", RoadmapCategory.MINOR_ADDITIONS),
            entry("major-b", RoadmapCategory.MAJOR_EXPANSIONS),
            entry("minor-c", RoadmapCategory.MINOR_ADDITIONS),
            entry("major-d", RoadmapCategory.MAJOR_ADDITIONS),
        )

        val result = publicRoadmapEntries(entries, RoadmapCategory.MINOR_ADDITIONS)

        assertEquals(listOf("minor-a", "minor-c"), result.map { it.id })
        assertTrue(result.all { it.category == RoadmapCategory.MINOR_ADDITIONS })
        assertEquals(
            emptyList<String>(),
            publicRoadmapEntries(entries, RoadmapCategory.MINOR_EXPANSIONS).map { it.id },
        )
    }

    @Test
    fun dropsInvisibleCompletedAndCancelled() {
        val entries = listOf(
            entry("kept"),
            entry("hidden", visible = false, status = RoadmapStatus.IN_DEVELOPMENT),
            entry("done", status = RoadmapStatus.COMPLETED),
            entry("gone", status = RoadmapStatus.CANCELLED),
        )

        assertEquals(
            listOf("kept"),
            publicRoadmapEntries(entries, RoadmapCategory.MINOR_ADDITIONS).map { it.id },
        )
    }

    @Test
    fun deferredUnderConsiderationUnassignedPlannedDevelopingAndTestingSurvive() {
        val entries = listOf(
            entry("deferred", status = RoadmapStatus.DEFERRED),
            entry("consideration", status = RoadmapStatus.UNDER_CONSIDERATION),
            entry("unassigned", status = null),
            entry("planned", status = RoadmapStatus.PLANNED),
            entry("developing", status = RoadmapStatus.IN_DEVELOPMENT),
            entry("testing", status = RoadmapStatus.IN_TESTING),
        )

        val result = publicRoadmapEntries(entries, RoadmapCategory.MINOR_ADDITIONS)

        assertEquals(6, result.size)
        assertEquals(
            listOf("consideration", "deferred", "developing", "planned", "testing", "unassigned"),
            result.map { it.id },
        )
    }

    @Test
    fun sortsByDisplayOrderThenIdAndDoesNotMutateInput() {
        val entries = listOf(
            entry("second-b", displayOrder = 2),
            entry("first-a", displayOrder = 1),
            entry("first-b", displayOrder = 1),
            entry("zero", displayOrder = 0),
        )
        val snapshot = entries.map { Triple(it.id, it.displayOrder, it.status) }

        val result = publicRoadmapEntries(entries, RoadmapCategory.MINOR_ADDITIONS)

        assertEquals(listOf("zero", "first-a", "first-b", "second-b"), result.map { it.id })
        assertNotSame(entries, result)
        assertEquals(4, entries.size)
        assertEquals(snapshot, entries.map { Triple(it.id, it.displayOrder, it.status) })
        assertEquals(listOf("second-b", "first-a", "first-b", "zero"), entries.map { it.id })
    }

    @Test
    fun stableWhenDisplayOrderAndIdMatch() {
        val first = entry("tie", description = "first")
        val second = entry("tie", description = "second")

        val result = publicRoadmapEntries(listOf(first, second), RoadmapCategory.MINOR_ADDITIONS)

        assertEquals(2, result.size)
        assertSame(first, result[0])
        assertSame(second, result[1])
    }

    @Test
    fun verifiedAndApprovedStatusesExposeTheirLabel() {
        assertEquals("Planned", entry("v", status = RoadmapStatus.PLANNED, verified = true).publicStatusLabel)
        assertEquals("In Development", entry("a", status = RoadmapStatus.IN_DEVELOPMENT, approved = true).publicStatusLabel)
        assertEquals(
            "In Testing",
            entry("both", status = RoadmapStatus.IN_TESTING, verified = true, approved = true).publicStatusLabel,
        )
        assertEquals("Completed", entry("c", status = RoadmapStatus.COMPLETED, approved = true).publicStatusLabel)
    }

    @Test
    fun unverifiedAndMissingStatusesHaveNoPublicLabel() {
        assertNull(entry("plain", status = RoadmapStatus.DEFERRED).publicStatusLabel)
        assertNull(entry("done", status = RoadmapStatus.COMPLETED).publicStatusLabel)
        assertNull(entry("none", status = null).publicStatusLabel)
        assertNull(entry("flagged-no-status", status = null, verified = true, approved = true).publicStatusLabel)
    }

    @Test
    fun sevenStatusLabelsInDeclaredOrder() {
        assertEquals(
            listOf(
                "Under Consideration", "Planned", "In Development", "In Testing",
                "Completed", "Deferred", "Cancelled",
            ),
            RoadmapStatus.values().map { it.label },
        )
        assertEquals(7, RoadmapStatus.values().size)
        assertEquals(RoadmapStatus.UNDER_CONSIDERATION, RoadmapStatus.values()[0])
        assertEquals(RoadmapStatus.CANCELLED, RoadmapStatus.values()[6])
    }

    @Test
    fun fourCategoryTitlesInDeclaredOrder() {
        assertEquals(
            listOf("Minor Additions", "Minor Expansions", "Major Additions", "Major Expansions"),
            RoadmapCategory.values().map { it.title },
        )
        assertEquals(4, RoadmapCategory.values().size)
        assertTrue(RoadmapCategory.MAJOR_EXPANSIONS.description.contains("free-to-play"))
        assertTrue(RoadmapCategory.MAJOR_EXPANSIONS.description.contains("fictional"))
        assertTrue(RoadmapCategory.MAJOR_EXPANSIONS.description.contains("no real-money wagering", ignoreCase = true))
        assertTrue(RoadmapCategory.MAJOR_EXPANSIONS.description.contains("cash payouts"))
    }

    @Test
    fun rejectsBlankIdentifierBlankTitleAndNegativeOrder() {
        try {
            RoadmapEntry(id = "  ", title = "ok", category = RoadmapCategory.MINOR_ADDITIONS)
            fail("blank id was accepted")
        } catch (expected: IllegalArgumentException) {
            // expected
        }

        try {
            RoadmapEntry(id = "ok", title = "   ", category = RoadmapCategory.MINOR_ADDITIONS)
            fail("blank title was accepted")
        } catch (expected: IllegalArgumentException) {
            // expected
        }

        try {
            RoadmapEntry(id = "ok", title = "ok", category = RoadmapCategory.MINOR_ADDITIONS, displayOrder = -1)
            fail("negative displayOrder was accepted")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun acceptsZeroOrderSpacedTitleAndCopySemantics() {
        val item = RoadmapEntry(
            id = "ok",
            title = "  spaced title  ",
            category = RoadmapCategory.MAJOR_ADDITIONS,
            displayOrder = 0,
        )

        assertEquals(0, item.displayOrder)
        assertEquals("  spaced title  ", item.title)
        assertNull(item.status)
        assertTrue(item.visible)
        assertFalse(item.statusVerified)
        assertFalse(item.statusApproved)

        val copy = item.copy(status = RoadmapStatus.IN_TESTING, statusApproved = true)
        assertEquals("ok", copy.id)
        assertEquals(RoadmapCategory.MAJOR_ADDITIONS, copy.category)
        assertEquals("In Testing", copy.publicStatusLabel)
        assertEquals(item, item.copy())
    }
}
