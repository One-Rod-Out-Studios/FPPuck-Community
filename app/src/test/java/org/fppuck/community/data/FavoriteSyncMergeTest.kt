package org.fppuck.community.data
import org.junit.Assert.*
import org.junit.Test
class FavoriteSyncMergeTest {
    private fun op(id: String, present: Boolean, name: String = "Tyson Kirkby") = FavoriteChange(id, "player", "p", present, if (present) name else null)
    @Test fun pendingRemovalBeatsStaleServerSnapshot() {
        assertTrue(FavoriteSyncMerge.apply(FavoriteSnapshot(setOf("CAR"), mapOf("p" to "Tyson Kirkby")), listOf(op("remove", false))).players.isEmpty())
    }
    @Test fun acknowledgedBatchDoesNotDropEditsMadeDuringRequest() {
        val sent = op("old", true); val later = op("new", false)
        val remaining = FavoriteSyncMerge.acknowledge(listOf(sent, later), listOf(sent), setOf("old"))
        assertEquals(listOf(later), remaining)
        assertTrue(FavoriteSyncMerge.apply(FavoriteSnapshot(emptySet(), mapOf("p" to "Tyson Kirkby")), remaining).players.isEmpty())
    }
    @Test fun remoteItemsMergeWithUnsentLocalChanges() {
        val result = FavoriteSyncMerge.apply(FavoriteSnapshot(setOf("CAR"), mapOf("remote" to "Other")), listOf(op("local", true), FavoriteChange("team", "team", "DHT", true)))
        assertEquals(setOf("CAR", "DHT"), result.teams); assertEquals(setOf("remote", "p"), result.players.keys)
    }
    @Test fun removeThenAddPreservesTheLatestLocalIntent() {
        val result = FavoriteSyncMerge.apply(FavoriteSnapshot(emptySet(), emptyMap()), listOf(op("remove", false), op("add", true, "Updated name")))
        assertEquals(mapOf("p" to "Updated name"), result.players)
    }
    @Test(expected = IllegalStateException::class) fun serverCannotAcknowledgeAnUnsentOperation() {
        FavoriteSyncMerge.acknowledge(listOf(op("new", false)), listOf(op("old", true)), setOf("new"))
    }
}
