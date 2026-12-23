package org.fppuck.community.data
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID
@RunWith(AndroidJUnit4::class)
class AccountFavoritesPersistenceTest {
    @Test fun accountCachesAreIsolatedAndGuestMergeDoesNotResurrectRemovedItems() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "account-favorite-fixture-${UUID.randomUUID()}-"
        val names = mutableSetOf<String>()
        val context = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                names.add(prefix + name); return base.getSharedPreferences(prefix + name, mode)
            }
            override fun getDatabasePath(name: String): File = base.getDatabasePath(prefix + name)
            override fun deleteDatabase(name: String): Boolean = base.deleteDatabase(prefix + name)
        }
        try {
            val guest = DeviceFavoritesStore.prefs(context)
            assertTrue(guest.edit().putString("player.p", "Tyson Kirkby").putStringSet("teams", setOf("CAR")).commit())
            val first = AccountFavoritesStore.accountPreferences(context, "fixture-first")
            assertEquals("Tyson Kirkby", AccountFavoritesStore.snapshot(first).players["p"])
            val initialOps = AccountFavoritesStore.pending(first)
            assertEquals(2, initialOps.size)
            assertEquals(initialOps, AccountFavoritesStore.pending(context.getSharedPreferences(AccountFavoritesStore.cacheName("fixture-first"), Context.MODE_PRIVATE)))
            // Simulate a completed sync and removal in this account, plus an account-only favorite.
            assertTrue(first.edit().remove("player.p").putString("player.private", "First account only").putString("pending", "[]").commit())
            assertFalse(AccountFavoritesStore.snapshot(AccountFavoritesStore.accountPreferences(context, "fixture-first")).players.containsKey("p"))
            val second = AccountFavoritesStore.accountPreferences(context, "fixture-second")
            assertFalse(AccountFavoritesStore.snapshot(second).players.containsKey("private"))
            assertEquals("Tyson Kirkby", AccountFavoritesStore.snapshot(second).players["p"])
            assertFalse(AccountFavoritesStore.snapshot(guest).players.containsKey("private"))
            // Reopening either cache retains its own state and does not reseed the first account.
            assertTrue(AccountFavoritesStore.pending(first).isEmpty())
            assertEquals(2, AccountFavoritesStore.pending(second).size)
            AccountFavoritesStore.forgetAccount(context, "fixture-first")
            assertEquals(setOf("retired"), first.all.keys)
            assertTrue(first.getBoolean("retired", false))
            assertTrue(AccountFavoritesStore.snapshot(first).players.isEmpty())
            try { AccountFavoritesStore.accountPreferences(context, "fixture-first"); fail("Deleted account must not reseed") } catch (_: IllegalStateException) { }
            assertEquals("Tyson Kirkby", AccountFavoritesStore.snapshot(second).players["p"])
            assertEquals("Tyson Kirkby", AccountFavoritesStore.snapshot(guest).players["p"])
        } finally {
            names.forEach { base.deleteSharedPreferences(it) }
            base.deleteDatabase(prefix + "fppuck.db")
        }
    }
}
