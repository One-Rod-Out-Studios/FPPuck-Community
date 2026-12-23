package org.fppuck.community.data

import java.time.format.DateTimeFormatter
import java.util.Locale

private val TICKER_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE MMM d", Locale.US)

private fun tickerMatches(rendered: String, game: ScoreboardGame): Set<String> {
    val ids = mutableSetOf<String>()
    for (line in rendered.split("\n")) {
        val parts = line.split("|||")
        if (parts.size != 4) continue
        if (parts[0] != "TICKER") continue
        val id = parts[1]
        val date = parts[2]
        val text = parts[3]
        if (!id.all { it in '0'..'9' } || id.isEmpty()) continue
        if (id.toIntOrNull() == null) continue
        if (id.startsWith("0")) continue
        val tokens = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.size < 4) continue
        val awayAbbrev = tokens[0]
        val awayScoreText = tokens[1]
        val homeAbbrev = tokens[2]
        val homeScoreText = tokens[3]
        val awayScore = awayScoreText.toIntOrNull() ?: continue
        val homeScore = homeScoreText.toIntOrNull() ?: continue
        if (awayScore < 0 || homeScore < 0) continue
        // Scores change while the schedule loads; they are not game identity.
        if (!awayAbbrev.equals(game.awayAbbreviation, ignoreCase = true)) continue
        if (!homeAbbrev.equals(game.homeAbbreviation, ignoreCase = true)) continue
        val expectedDate = game.date.format(TICKER_DATE_FORMAT)
        if (!date.equals(expectedDate, true)) continue
        ids.add(id)
    }
    return ids
}

internal fun resolveHockeyShiftTickerId(rendered: String, game: ScoreboardGame): String? {
    return tickerMatches(rendered, game).singleOrNull()
}

private fun validGameId(id: String): Boolean =
    id.isNotEmpty() && id.all { it in '0'..'9' } && !id.startsWith("0") && (id.toIntOrNull() ?: 0) > 0

internal fun chooseHockeyShiftGameId(official: List<String>, rendered: String, game: ScoreboardGame): String? {
    val officialIds = official.filter(::validGameId).toSet()
    val tickerIds = tickerMatches(rendered, game)
    val datedIds = rendered.lineSequence().mapNotNull { line ->
        val parts = line.split("|||")
        if (parts.size != 5 || parts[0] != "MATCH" || parts[2] != game.date.toString() ||
            parts[3] != game.awayAbbreviation || parts[4] != game.homeAbbreviation) return@mapNotNull null
        parts[1].takeIf(::validGameId)
    }.toSet()
    // Never let one source silently override a contradictory matchup ID.
    return (officialIds + tickerIds + datedIds).singleOrNull()
}
