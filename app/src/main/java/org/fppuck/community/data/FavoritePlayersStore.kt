package org.fppuck.community.data

import android.content.Context

/** Guest device favorites or a signed-in account cache with offline sync. */
object FavoritePlayersStore {
    fun load(context: Context): Map<String, String> = AccountFavoritesStore.preferences(context).all
        .filter { (key, value) -> key.startsWith("player.") && key.removePrefix("player.").isNotBlank() && value is String && value.isNotBlank() }
        .mapKeys { it.key.removePrefix("player.") }.mapValues { it.value as String }

    fun set(context: Context, id: String, name: String) {
        if (id.isBlank() || name.isBlank()) return
        AccountFavoritesStore.change(context, "player", id, true, name)
    }

    fun remove(context: Context, id: String) {
        if (id.isBlank()) return
        AccountFavoritesStore.change(context, "player", id, false)
    }
}
