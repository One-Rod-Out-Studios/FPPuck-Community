package org.fppuck.community.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.google.firebase.auth.FirebaseAuth
import org.fppuck.community.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/** Account caches and a durable operation outbox. Guest favorites remain independent. */
object AccountFavoritesStore {
    private val lock = Any()
    private val syncMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val revision = mutableIntStateOf(0)
    val status = mutableStateOf("Sign in to sync favorites.")
    private var observedUid: String? = null

    private fun uid(): String? = if (BuildConfig.PUSH_ENABLED) FirebaseAuth.getInstance().currentUser?.uid else null
    private fun changed() { revision.intValue++ }
    private fun rawCache(context: Context, accountId: String) =
        context.applicationContext.getSharedPreferences(cacheName(accountId), Context.MODE_PRIVATE)
    private fun currentAccount(context: Context): String? = uid()?.takeUnless {
        rawCache(context, it).getBoolean("retired", false)
    }
    internal fun cacheName(uid: String): String = "fppuck_account_favorites_" +
        MessageDigest.getInstance("SHA-256").digest(uid.toByteArray()).joinToString("") { "%02x".format(it) }

    internal fun pending(p: SharedPreferences): List<FavoriteChange> {
        val array = JSONArray(p.getString("pending", "[]"))
        return (0 until array.length()).map { i -> array.getJSONObject(i).let { o ->
            FavoriteChange(o.getString("operationId"), o.getString("kind"), o.getString("itemId"), o.getBoolean("present"),
                if (o.isNull("name")) null else o.getString("name"))
        } }
    }
    internal fun encode(operations: List<FavoriteChange>): JSONArray = JSONArray().also { array ->
        operations.forEach { op -> array.put(JSONObject().put("operationId", op.operationId).put("kind", op.kind)
            .put("itemId", op.itemId).put("present", op.present).put("name", op.name ?: JSONObject.NULL)) }
    }
    internal fun snapshot(p: SharedPreferences) = FavoriteSnapshot(
        p.getStringSet("teams", emptySet()).orEmpty().toSet(),
        p.all.filter { (k,v) -> k.startsWith("player.") && v is String && v.isNotBlank() }
            .mapKeys { it.key.removePrefix("player.") }.mapValues { it.value as String })

    internal fun accountPreferences(context: Context, accountId: String): SharedPreferences = synchronized(lock) {
        // Explicit backup allowlists exclude these per-account caches and outboxes.
        val p = rawCache(context, accountId)
        check(!p.getBoolean("retired", false)) { "This FPPuck account was deleted." }
        if (!p.getBoolean("initialized", false)) {
            val guest = snapshot(DeviceFavoritesStore.prefs(context))
            val initial = guest.teams.sorted().map { FavoriteChange(UUID.randomUUID().toString(), "team", it, true) } +
                guest.players.toSortedMap().map { (id,name) -> FavoriteChange(UUID.randomUUID().toString(), "player", id, true, name) }
            val editor = p.edit().putBoolean("initialized", true).putString("pending", encode(initial).toString())
                .putStringSet("teams", guest.teams)
            guest.players.forEach { (id,name) -> editor.putString("player.$id", name) }
            check(editor.commit()) { "Could not save account favorites. Please retry." }
        }
        p
    }
    internal fun preferences(context: Context): SharedPreferences = synchronized(lock) {
        currentAccount(context)?.let { accountPreferences(context, it) } ?: DeviceFavoritesStore.prefs(context)
    }
    internal fun change(context: Context, kind: String, id: String, present: Boolean, name: String? = null) {
        val accountId = currentAccount(context)
        synchronized(lock) {
            val p = accountId?.let { accountPreferences(context, it) } ?: DeviceFavoritesStore.prefs(context)
            val editor = p.edit()
            if (kind == "team") {
                val teams = p.getStringSet("teams", emptySet()).orEmpty().toMutableSet()
                if (present) teams.add(id) else teams.remove(id)
                editor.putStringSet("teams", teams)
            } else if (present) editor.putString("player.$id", checkNotNull(name)) else editor.remove("player.$id")
            if (accountId != null) {
                val queue = pending(p) + FavoriteChange(UUID.randomUUID().toString(), kind, id, present, name)
                editor.putString("pending", encode(queue).toString())
            }
            check(editor.commit()) { "Could not save favorites. Please retry." }
            changed()
            status.value = if (accountId == null) "Guest favorites stay on this device." else "Favorite changes saved; sync pending."
        }
        if (accountId != null) requestSync(context)
    }
    fun accountChanged(context: Context) {
        val before: Set<String>
        val after: Set<String>
        synchronized(lock) {
            before = observedUid?.let { snapshot(rawCache(context, it)).teams }
                ?: snapshot(DeviceFavoritesStore.prefs(context)).teams
            observedUid = currentAccount(context)
            after = snapshot(preferences(context)).teams
            status.value = if (observedUid == null) "Guest favorites stay on this device." else "Syncing favorites…"
            changed()
        }
        FavoriteTeamsStore.reconcileTopics(context, before, after)
        requestSync(context)
    }
    fun requestSync(context: Context) { scope.launch { syncQuietly(context.applicationContext) } }
    suspend fun syncQuietly(context: Context) {
        val syncingUid = currentAccount(context) ?: return
        try { sync(context, syncingUid) }
        catch (e: CancellationException) { throw e }
        catch (error: Exception) {
            synchronized(lock) {
                if (currentAccount(context) == syncingUid) {
                    rawCache(context, syncingUid).edit().putString("last_sync_failure", error.javaClass.simpleName)
                        .putInt("last_sync_http_status", (error as? AccountRequestException)?.status ?: 0).apply()
                    status.value = "Favorites saved here. Sync unavailable; tap Sync favorites to retry."
                }
            }
        }
    }
    private suspend fun sync(context: Context, accountId: String) = syncMutex.withLock {
        if (currentAccount(context) != accountId) return@withLock
        val repository = AccountRepository(context)
        do {
            val sent = synchronized(lock) {
                val p = accountPreferences(context, accountId)
                val queue = pending(p)
                if (queue.isNotEmpty()) {
                    // Retry-safe persistence even after a failed SharedPreferences commit changed memory.
                    check(p.edit().putString("outbox_write_nonce", UUID.randomUUID().toString()).commit())
                }
                queue.take(32)
            }
            if (currentAccount(context) != accountId) return@withLock
            val response = repository.syncFavorites(accountId, encode(sent))
            val teams = response.getJSONArray("teams").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
            val players = response.getJSONArray("players").let { a -> (0 until a.length()).associate { i ->
                a.getJSONObject(i).let { it.getString("id") to it.getString("name") }
            } }
            val acknowledged = response.getJSONArray("acknowledged").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
            val before: Set<String>
            val after: Set<String>
            val hasMore: Boolean
            synchronized(lock) {
                if (currentAccount(context) != accountId) return@withLock
                val p = accountPreferences(context, accountId)
                val previous = snapshot(p)
                val remaining = FavoriteSyncMerge.acknowledge(pending(p), sent, acknowledged)
                val merged = FavoriteSyncMerge.apply(FavoriteSnapshot(teams, players), remaining)
                val editor = p.edit().remove("last_sync_failure").remove("last_sync_http_status").putStringSet("teams", merged.teams)
                    .putString("pending", encode(remaining).toString())
                    .putString("sync_write_nonce", UUID.randomUUID().toString())
                p.all.keys.filter { it.startsWith("player.") }.forEach { editor.remove(it) }
                merged.players.forEach { (id,name) -> editor.putString("player.$id", name) }
                check(editor.commit()) { "Could not save synced favorites. Please retry." }
                before = previous.teams; after = merged.teams
                hasMore = remaining.isNotEmpty()
                if (previous != merged) changed()
                status.value = if (hasMore) "Syncing favorites…" else "Favorites synced with your Google account."
            }
            FavoriteTeamsStore.reconcileTopics(context, before, after)
        } while (hasMore)
    }
    internal fun forgetAccount(context: Context, accountId: String) {
        val before: Set<String>
        val after: Set<String>
        synchronized(lock) {
            before = snapshot(rawCache(context, accountId)).teams
            check(rawCache(context, accountId).edit().clear().putBoolean("retired", true).commit())
            after = snapshot(DeviceFavoritesStore.prefs(context)).teams
            changed()
        }
        FavoriteTeamsStore.reconcileTopics(context, before, after)
    }
}
