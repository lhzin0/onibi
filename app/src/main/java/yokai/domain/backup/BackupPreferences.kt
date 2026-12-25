package yokai.domain.backup

import eu.kanade.tachiyomi.core.preference.Preference
import eu.kanade.tachiyomi.core.preference.PreferenceStore
import eu.kanade.tachiyomi.data.preference.PreferenceKeys

class BackupPreferences(private val preferenceStore: PreferenceStore) {

    fun numberOfBackups() = preferenceStore.getInt(PreferenceKeys.numberOfBackups, 5)

    fun backupInterval() = preferenceStore.getInt(PreferenceKeys.backupInterval, 0)

    /** Name of the file of an automatic backup, from when it starts until it's done */
    fun unfinishedAutoBackup() = preferenceStore.getString(Preference.appStateKey("unfinished_auto_backup"), "")

    fun lastAutoBackupTimestamp() = preferenceStore.getLong(Preference.appStateKey("last_auto_backup_timestamp"), 0L)
}
