package org.fppuck.community.data

internal data class FavoriteChange(val operationId: String, val kind: String, val itemId: String, val present: Boolean, val name: String? = null)
internal data class FavoriteSnapshot(val teams: Set<String>, val players: Map<String, String>)
internal object FavoriteSyncMerge {
    fun acknowledge(pending: List<FavoriteChange>, sent: List<FavoriteChange>, acknowledged: Set<String>): List<FavoriteChange> {
        check(acknowledged == sent.map { it.operationId }.toSet()) { "Invalid favorites acknowledgement." }
        return pending.filterNot { it.operationId in acknowledged }
    }
    /** Reapply only unacknowledged edits over the server snapshot, never a stale whole-device list. */
    fun apply(snapshot: FavoriteSnapshot, pending: List<FavoriteChange>): FavoriteSnapshot {
        val teams = snapshot.teams.toMutableSet()
        val players = snapshot.players.toMutableMap()
        pending.forEach { op ->
            when (op.kind) {
                "team" -> if (op.present) teams.add(op.itemId) else teams.remove(op.itemId)
                "player" -> if (op.present) players[op.itemId] = checkNotNull(op.name) else players.remove(op.itemId)
                else -> error("Unknown favorite kind")
            }
        }
        return FavoriteSnapshot(teams, players)
    }
}
