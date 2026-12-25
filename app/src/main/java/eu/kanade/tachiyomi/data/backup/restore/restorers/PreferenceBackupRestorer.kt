package eu.kanade.tachiyomi.data.backup.restore.restorers

import android.content.Context
import eu.kanade.tachiyomi.core.preference.AndroidPreferenceStore
import eu.kanade.tachiyomi.core.preference.PreferenceStore
import eu.kanade.tachiyomi.core.preference.getEnum
import eu.kanade.tachiyomi.data.backup.create.BackupCreatorJob
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.BooleanPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.FloatPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.IntPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.LongPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import eu.kanade.tachiyomi.data.preference.PreferenceKeys
import eu.kanade.tachiyomi.extension.ExtensionUpdateJob
import eu.kanade.tachiyomi.source.sourcePreferences
import eu.kanade.tachiyomi.ui.library.LibrarySort
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.core.migration.migrations.convertLegacyNsfwPreference
import yokai.domain.base.BasePreferences
import yokai.domain.ui.settings.ReaderPreferences

class PreferenceBackupRestorer(
    private val context: Context,
    private val preferenceStore: PreferenceStore = Injekt.get(),
) {
    /** @param categoryIds the id that each category has here, by the one that it had where the backup was made */
    fun restoreAppPreferences(
        preferences: List<BackupPreference>,
        categoryIds: Map<Long, Long>?,
        onComplete: () -> Unit,
    ) {
        val stored = preferenceStore.getAll()
        fun BackupPreference.isUnsetHere() = stored[key].let { it == null || (it is Set<*> && it.isEmpty()) }
        // One made by hand here is not given up for an automatic one
        val hasOrderHere = preferenceStore.getString(DEFAULT_MANGA_ORDER).get().toMangaIds().isNotEmpty()
        val toRestore = preferences
            .filterNot { it.key == DEFAULT_MANGA_ORDER && (hasOrderHere || it.isDefaultMangaOrder()) }
            .mapNotNull {
                // Backups of older versions don't tell the ids, and the categories may not have been restored. Without
                // the old ids the app would download and update everything, instead of a few categories
                it.withCategoriesOf(categoryIds) ?: it.takeIf { it.isUnsetHere() && (categoryIds == null || it.value is StringSetPreferenceValue) }
            }
        restorePreferences(toRestore, preferenceStore)
        convertLegacyNsfwPreference(preferenceStore)

        ExtensionUpdateJob.setupTask(context)
        LibraryUpdateJob.setupTask(context)
        BackupCreatorJob.setupTask(context)

        onComplete()
    }

    /** The order of the titles without a category, which is made of ids too */
    fun restoreDefaultMangaOrder(preferences: List<BackupPreference>, ids: Map<Long, Long>) {
        val backupOrder = preferences.find { it.isDefaultMangaOrder() }?.value as? StringPreferenceValue ?: return
        val restored = backupOrder.value.toMangaIds().mapNotNull(ids::get)
        if (restored.isEmpty()) return
        val order = preferenceStore.getString(DEFAULT_MANGA_ORDER)
        // The titles that only are here go after the ones of the backup
        order.set((restored + order.get().toMangaIds()).distinct().joinToString("/"))
    }

    /** It may also be a letter, for one of the automatic orders */
    private fun BackupPreference.isDefaultMangaOrder() =
        key == DEFAULT_MANGA_ORDER && (value as? StringPreferenceValue)?.value?.toMangaIds()?.isNotEmpty() == true

    private fun String.toMangaIds() = split("/").mapNotNull { it.toLongOrNull() }

    fun restoreSourcePreferences(preferences: List<BackupSourcePreferences>, onComplete: () -> Unit) {
        preferences.forEach {
            val sourcePrefs = AndroidPreferenceStore(context, sourcePreferences(it.sourceKey))
            restorePreferences(it.prefs, sourcePrefs)
        }
    }

    /** Null for what would point to another category, so what's here stays as it is */
    private fun BackupPreference.withCategoriesOf(ids: Map<Long, Long>?): BackupPreference? {
        if (key !in CATEGORY_KEYS) return this
        // The ones that aren't above 0 mean something else, such as asking every time
        fun Long.here() = if (this <= 0) this else ids?.get(this)
        return when (value) {
            is IntPreferenceValue -> value.value.toLong().here()?.let { copy(value = IntPreferenceValue(it.toInt())) }

            is StringSetPreferenceValue -> {
                val old = value.value.mapNotNull { it.toLongOrNull() }
                if (ids == null && old.any { it > 0 }) return null
                val new = old.mapNotNull { it.here()?.toString() }.toSet()
                // With none left it would go from a few categories to all of them
                if (new.isEmpty() && old.isNotEmpty()) null else copy(value = StringSetPreferenceValue(new))
            }

            else -> this
        }
    }

    private companion object {
        const val DEFAULT_MANGA_ORDER = "default_manga_order"

        /** Settings made of ids of categories, which are others wherever the backup is restored */
        val CATEGORY_KEYS = setOf(
            "default_category",
            "library_update_categories",
            "library_update_categories_exclude",
            "download_new_categories",
            "download_new_categories_exclude",
            "remove_exclude_categories",
            "collapsed_categories",
            "filter_updates_categories",
            "discord_rpc_incognito_categories",
        )
    }

    private fun restorePreferences(
        toRestore: List<BackupPreference>,
        preferenceStore: PreferenceStore,
    ) {
        val prefs = preferenceStore.getAll()
        toRestore.forEach { (key, value) ->
            // j2k fork differences
            if (key == "library_sorting_mode" && value is StringPreferenceValue &&
                prefs[key] is Int?
            ) {
                val intValue = LibrarySort.deserialize(value.value)
                preferenceStore.getInt(key).set(intValue.mainValue)
                return@forEach
            }
            // end j2k fork differences

            // << Yokai-J2K compat
            if (key == "extension_installer" && value is IntPreferenceValue) {
                val enum = BasePreferences.ExtensionInstaller.migrate(value.value)
                preferenceStore.getEnum(key, enum).set(enum)
                return@forEach
            }

            if (key == PreferenceKeys.pagerCutoutBehavior && value is IntPreferenceValue) {
                val enum = ReaderPreferences.CutoutBehaviour.migrate(value.value)
                preferenceStore.getEnum(key, enum).set(enum)
                return@forEach
            }

            if (key == "landscape_cutout_behavior" && value is IntPreferenceValue) {
                val enum = ReaderPreferences.LandscapeCutoutBehaviour.migrate(value.value)
                preferenceStore.getEnum(key, enum).set(enum)
                return@forEach
            }
            // >> Yokai-J2K compat

            when (value) {
                is IntPreferenceValue -> {
                    if (prefs[key] is Int?) {
                        preferenceStore.getInt(key).set(value.value)
                    }
                }

                is LongPreferenceValue -> {
                    if (prefs[key] is Long?) {
                        preferenceStore.getLong(key).set(value.value)
                    }
                }

                is FloatPreferenceValue -> {
                    if (prefs[key] is Float?) {
                        preferenceStore.getFloat(key).set(value.value)
                    }
                }

                is StringPreferenceValue -> {
                    if (prefs[key] is String?) {
                        preferenceStore.getString(key).set(value.value)
                    }
                }

                is BooleanPreferenceValue -> {
                    if (prefs[key] is Boolean?) {
                        preferenceStore.getBoolean(key).set(value.value)
                    }
                }

                is StringSetPreferenceValue -> {
                    if (prefs[key] is Set<*>?) {
                        preferenceStore.getStringSet(key).set(value.value)
                    }
                }
            }
        }
    }
}
