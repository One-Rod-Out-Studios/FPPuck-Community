package org.fppuck.community.data

/** Public descriptions distinguish future possibilities from existing FPPuck capabilities. */
enum class RoadmapCategory(val title: String, val description: String) {
    MINOR_ADDITIONS("Minor Additions", "Smaller features, quality-of-life improvements, and interface enhancements."),
    MINOR_EXPANSIONS("Minor Expansions", "Enhancements that expand existing FPPuck functionality without fundamentally changing the purpose of the application."),
    MAJOR_ADDITIONS("Major Additions", "Substantial new functionality within the primary FPPuck hockey information experience."),
    MAJOR_EXPANSIONS("Major Expansions", "Large-scale initiatives introducing new capabilities, platforms, and competitive experiences. Fantasy expansions are completely free-to-play, using fictional currency only. No real-money wagering or cash payouts. Virtual currency has no monetary value."),
}

/**
 * Where a roadmap entry stands today. `null` on a [RoadmapEntry] means no commitment has been
 * assigned; it is not a hidden default status.
 */
enum class RoadmapStatus(val label: String) {
    UNDER_CONSIDERATION("Under Consideration"),
    PLANNED("Planned"),
    IN_DEVELOPMENT("In Development"),
    IN_TESTING("In Testing"),
    COMPLETED("Completed"),
    DEFERRED("Deferred"),
    CANCELLED("Cancelled"),
}

/**
 * One informational roadmap item. Immutable: every field is read-only, so a caller can share an
 * entry safely and derive a new one with `copy(...)`.
 *
 * @param statusVerified and @param statusApproved record that a status has been checked and signed
 * off. They do not create a status, and a status is never inferred from ordering or visibility.
 */
data class RoadmapEntry(
    val id: String,
    val title: String,
    val category: RoadmapCategory,
    val description: String? = null,
    val status: RoadmapStatus? = null,
    val displayOrder: Int = 0,
    val visible: Boolean = true,
    val statusVerified: Boolean = false,
    val statusApproved: Boolean = false,
) {
    init {
        require(id.isNotBlank()) { "Roadmap entry id must not be blank" }
        require(title.isNotBlank()) { "Roadmap entry title must not be blank" }
        require(displayOrder >= 0) { "Roadmap entry displayOrder must not be negative" }
    }
}

/**
 * The entries that belong on the public Development Roadmap page for one category.
 *
 * Kept: the requested [category], `visible == true`, and every status that still represents an
 * open commitment — including `null` (no assigned commitment), `UNDER_CONSIDERATION`, `PLANNED`,
 * `IN_DEVELOPMENT`, `IN_TESTING`, and `DEFERRED`.
 *
 * Removed: `visible == false`, `COMPLETED`, and `CANCELLED`.
 *
 * Ordering is ascending `displayOrder`, then ascending `id` for deterministic ties. Sorting is
 * stable, so entries that match on both keep their input order. The caller's [entries] list is
 * never mutated; the filtered and ordered result is returned.
 */
fun publicRoadmapEntries(entries: List<RoadmapEntry>, category: RoadmapCategory): List<RoadmapEntry> {
    return entries
        .filter { it.category == category }
        .filter { it.visible }
        .filter { it.status != RoadmapStatus.COMPLETED && it.status != RoadmapStatus.CANCELLED }
        .sortedWith(compareBy(RoadmapEntry::displayOrder, RoadmapEntry::id))
}

/**
 * The public label for an entry's status, shown only when the status has been verified or
 * approved. Returns `null` when there is no status, and when a status has been assigned but is
 * neither verified nor approved.
 */
val RoadmapEntry.publicStatusLabel: String?
    get() = status?.label?.takeIf { statusVerified || statusApproved }
