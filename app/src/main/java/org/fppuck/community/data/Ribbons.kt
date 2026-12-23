package org.fppuck.community.data

import androidx.annotation.DrawableRes
import org.fppuck.community.R

/** One award ribbon. [precedence] orders the rack: lower is more senior. */
data class RibbonSpec(val code: String, val title: String, @DrawableRes val art: Int, val precedence: Int)

/** Stars worn on a ribbon: 1 award = plain, 2 to 5 = one silver star per repeat, 6 or more = one gold star. */
data class RibbonStars(val silver: Int, val gold: Int)

object Ribbons {
    const val SEASON_VETERAN = "season-veteran"

    /** Order of precedence, senior first. Season Veteran is last because every signed-in account earns it. */
    val ALL = listOf(
        RibbonSpec("founder", "Founder's Badge", R.drawable.ribbon_founder, 0),
        RibbonSpec("bug-hunter", "Bug Hunter", R.drawable.ribbon_bug_hunter, 1),
        RibbonSpec("contributor", "Community Contributor", R.drawable.ribbon_contributor, 2),
        RibbonSpec("closed-tester", "Closed Test Team", R.drawable.ribbon_closed_tester, 3),
        RibbonSpec(SEASON_VETERAN, "Season Veteran", R.drawable.ribbon_season_veteran, 4),
    )
    private val byCode = ALL.associateBy { it.code }

    fun spec(code: String): RibbonSpec? = byCode[code]

    fun stars(count: Int): RibbonStars = when {
        count < 2 -> RibbonStars(0, 0)
        count >= 6 -> RibbonStars(0, 1)
        else -> RibbonStars(count - 1, 0)
    }

    fun deviceLabel(count: Int): String {
        val s = stars(count)
        return when {
            s.gold > 0 -> "Gold star"
            s.silver == 1 -> "1 silver star"
            s.silver > 1 -> "${s.silver} silver stars"
            else -> "Plain ribbon"
        }
    }

    /** Badges this app can draw, senior first. Unknown codes from a newer server are left out. */
    fun ordered(badges: List<AccountBadge>): List<AccountBadge> =
        badges.filter { byCode.containsKey(it.code) }.sortedBy { byCode.getValue(it.code).precedence }

    /**
     * Navy ribbon rack: rows of three, read top to bottom and left to right in order of
     * precedence. When the count is not a multiple of three, the short row is the top row
     * (centered by the caller), so it holds the most senior ribbons.
     */
    fun <T> rackRows(ordered: List<T>): List<List<T>> {
        if (ordered.isEmpty()) return emptyList()
        val short = ordered.size % 3
        val rows = mutableListOf<List<T>>()
        if (short > 0) rows += ordered.take(short)
        rows += ordered.drop(short).chunked(3)
        return rows
    }
}
