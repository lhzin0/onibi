package yokai.domain.backup

import eu.kanade.tachiyomi.core.preference.Preference
import eu.kanade.tachiyomi.core.preference.PreferenceStore

/** All of it is about this device alone, so none goes into backups */
class SyncPreferences(private val preferenceStore: PreferenceStore) {

    /** Uri of the file shared by the devices, empty while not syncing */
    fun file() = preferenceStore.getString(Preference.appStateKey("sync_file"), "")

    /** In hours, 0 to only do it when asked to */
    fun interval() = preferenceStore.getInt(Preference.appStateKey("sync_interval"), 12)

    fun whenOpening() = preferenceStore.getBoolean(Preference.appStateKey("sync_when_opening"), true)

    fun lastSync() = preferenceStore.getLong(Preference.appStateKey("last_sync"), 0L)

    /** Name of the [eu.kanade.tachiyomi.data.sync.SyncError] of the last time, empty if it went well */
    fun lastError() = preferenceStore.getString(Preference.appStateKey("last_sync_error"), "")
}
