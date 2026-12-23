package yokai.domain.recents

import eu.kanade.tachiyomi.core.preference.PreferenceStore
import eu.kanade.tachiyomi.core.preference.getEnum
import eu.kanade.tachiyomi.data.preference.PreferenceKeys
import eu.kanade.tachiyomi.ui.recents.RecentMangaAdapter

class RecentsPreferences(private val preferenceStore: PreferenceStore) {
    /** False to have a single list by date in the first tab, in place of one section for each type */
    fun groupRecentsByType() = preferenceStore.getBoolean("group_recents_by_type", true)

    fun showRecentsDownloads() =
        preferenceStore.getEnum(PreferenceKeys.showDLsInRecents, RecentMangaAdapter.ShowRecentsDLs.All)

    fun showRecentsRemHistory() = preferenceStore.getBoolean(PreferenceKeys.showRemHistoryInRecents, true)

    fun showReadInAllRecents() = preferenceStore.getBoolean(PreferenceKeys.showReadInAllRecents, false)

    fun showTitleFirstInRecents() =
        preferenceStore.getBoolean(PreferenceKeys.showTitleFirstInRecents, true)

    fun filterUpdatesCategories() =
        preferenceStore.getStringSet("filter_updates_categories", emptySet())
}
