package org.fppuck.community.ui.screens

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class TeamStatLoaderTest {
    @Test fun loadsBothTablesConcurrently() = runBlocking {
        val playersStarted = CompletableDeferred<Unit>()
        val goaliesStarted = CompletableDeferred<Unit>()
        val result = loadTeamStatTables(
            players = { playersStarted.complete(Unit); goaliesStarted.await(); listOf("skater") },
            goalies = { goaliesStarted.complete(Unit); playersStarted.await(); listOf("goalie") }
        )
        assertEquals(listOf("skater") to listOf("goalie"), result)
    }

    @Test fun leavingScreenCancelsBothRequestsWithoutPublishing() = runBlocking {
        val playersStarted = CompletableDeferred<Unit>()
        val goaliesStarted = CompletableDeferred<Unit>()
        var playersStopped = false
        var goaliesStopped = false
        var published = false
        val load = launch {
            loadTeamStatTables(
                players = { playersStarted.complete(Unit); try { awaitCancellation() } finally { playersStopped = true } },
                goalies = { goaliesStarted.complete(Unit); try { awaitCancellation() } finally { goaliesStopped = true } }
            )
            published = true
        }
        playersStarted.await()
        goaliesStarted.await()
        load.cancelAndJoin()
        assertTrue(playersStopped)
        assertTrue(goaliesStopped)
        assertFalse(published)
        assertEquals("players" to "goalies", loadTeamStatTables({ "players" }, { "goalies" }))
    }

    @Test fun providerFailureIsCatchableAndDoesNotCancelCaller() = runBlocking {
        val goaliesStarted = CompletableDeferred<Unit>()
        var goaliesStopped = false
        try {
            loadTeamStatTables(
                players = { goaliesStarted.await(); throw IllegalStateException("provider unavailable") },
                goalies = { goaliesStarted.complete(Unit); try { awaitCancellation() } finally { goaliesStopped = true } }
            )
            fail("Expected provider failure")
        } catch (exception: IllegalStateException) {
            assertEquals("provider unavailable", exception.message)
        }
        assertTrue(goaliesStopped)
        assertEquals(1 to 2, loadTeamStatTables({ 1 }, { 2 }))
    }

    @Test fun cancellationPropagatesToCaller() = runBlocking {
        try {
            loadTeamStatTables({ throw CancellationException("left screen") }, { emptyList<String>() })
            fail("Expected cancellation")
        } catch (exception: CancellationException) {
            assertEquals("left screen", exception.message)
        }
    }
}
