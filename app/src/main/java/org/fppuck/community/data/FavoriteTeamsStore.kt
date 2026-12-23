package org.fppuck.community.data

import android.content.Context
import org.fppuck.community.BuildConfig

object FavoriteTeamsStore {

    fun load(context: Context): Set<String> {
        return AccountFavoritesStore.preferences(context)
            .getStringSet("teams", emptySet())
            ?.toSet()
            ?: emptySet()
    }

    fun toggle(
        context: Context,
        currentFavorites: Set<String>,
        abbreviation: String
    ): Set<String> {
        val normalized = abbreviation.trim().uppercase(java.util.Locale.ROOT)
        if (normalized.isBlank()) return currentFavorites

        val stored = AccountFavoritesStore.preferences(context)
            .getStringSet("teams", emptySet())
            ?.toSet()
            ?: emptySet()

        val updated = stored.toMutableSet()
        if (normalized in updated) {
            updated.remove(normalized)
        } else {
            updated.add(normalized)
        }

        AccountFavoritesStore.change(context, "team", normalized, normalized in updated)

        reconcileTopics(context, stored, updated)
        return updated.toSet()
    }

    /** Each changed team's topic follows its alert switch (see [TeamNotificationStore]). */
    internal fun reconcileTopics(
        context: Context,
        oldTeams: Set<String>,
        newTeams: Set<String>
    ) {
        if (!BuildConfig.PUSH_ENABLED) return
        ((newTeams - oldTeams) + (oldTeams - newTeams)).forEach { TeamNotificationStore.refresh(context, it) }
    }

    fun syncNotificationTopics(context: Context) {
        TeamNotificationStore.sync(context)
    }
}
