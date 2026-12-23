package org.fppuck.community.ui.screens

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Publish both tables together; cancellation never becomes a partial success. */
internal suspend fun <P, G> loadTeamStatTables(
    players: suspend () -> P,
    goalies: suspend () -> G
): Pair<P, G> = coroutineScope {
    val playerRequest = async { players() }
    val goalieRequest = async { goalies() }
    playerRequest.await() to goalieRequest.await()
}
