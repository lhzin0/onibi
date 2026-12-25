package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import android.net.Uri
import co.touchlab.kermit.Logger
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.backup.BackupFileValidator
import eu.kanade.tachiyomi.data.backup.BackupWriter
import eu.kanade.tachiyomi.data.backup.create.creators.CategoriesBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.ExtensionReposBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.MangaBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.PreferenceBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.SourcesBackupCreator
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionRepo
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.BackupSource
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.domain.manga.models.Manga
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.protobuf.ProtoBuf
import okio.buffer
import okio.gzip
import okio.sink
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.domain.backup.BackupPreferences
import yokai.domain.manga.interactor.GetManga
import yokai.domain.source.browse.filter.interactor.GetSavedSearch
import yokai.i18n.MR
import yokai.util.lang.getString
import java.io.FileOutputStream
import java.io.IOException
import java.time.Instant

class BackupCreator(
    val context: Context,
    private val categoriesBackupCreator: CategoriesBackupCreator = CategoriesBackupCreator(),
    private val mangaBackupCreator: MangaBackupCreator = MangaBackupCreator(),
    private val preferenceBackupCreator: PreferenceBackupCreator = PreferenceBackupCreator(),
    private val sourcesBackupCreator: SourcesBackupCreator = SourcesBackupCreator(),
    private val extensionReposBackupCreator: ExtensionReposBackupCreator = ExtensionReposBackupCreator(),
    private val getManga: GetManga = Injekt.get(),
    private val getSavedSearch: GetSavedSearch = Injekt.get(),
) {

    val parser = ProtoBuf
    private val backupPreferences: BackupPreferences = Injekt.get()

    /**
     * Create backup Json file from database
     *
     * @param uri path of Uri
     * @param isAutoBackup backup called from scheduled backup job
     */
    suspend fun createBackup(uri: Uri, options: BackupOptions, isAutoBackup: Boolean): String {
        var file: UniFile? = null
        val dir = if (isAutoBackup) UniFile.fromUri(context, uri) else null
        val unfinishedBackup = backupPreferences.unfinishedAutoBackup()
        try {
            file = if (isAutoBackup) {
                // Get dir of file and create
                // The last one was cut off if the system closed the app in the middle of it, so it's of no use
                unfinishedBackup.get().takeIf { it.isNotEmpty() }?.let { dir?.findFile(it)?.delete() }

                // Create new file to place backup
                dir?.createFile(Backup.getBackupFilename())?.also { unfinishedBackup.set(it.name.orEmpty()) }
            } else {
                UniFile.fromUri(context, uri)
            } ?: throw BackupCreateException(context.getString(MR.strings.backup_location_unavailable))

            if (!file.isFile) {
                throw BackupCreateException(context.getString(MR.strings.backup_location_unavailable))
            }

            val readNotFavorites = if (options.readManga) getManga.awaitReadNotFavorites() else emptyList()
            val backupCategories = backupCategories(options)
            val backupManga = backupMangas(getManga.awaitFavorites() + readNotFavorites, options, backupCategories)

            try {
                file.openOutputStream().also {
                    // Force overwrite old file
                    (it as? FileOutputStream)?.channel?.truncate(0)
                }.sink().gzip().buffer().use {
                    val writer = BackupWriter(it, parser)
                    val sourceIds = mutableSetOf<Long>()
                    backupManga.collect { manga ->
                        writer.writeEntry(manga)
                        sourceIds += manga.source
                    }
                    writer.writeMetadata(
                        Backup(
                            backupManga = emptyList(),
                            backupCategories = backupCategories,
                            backupSources = backupSources(sourceIds),
                            backupPreferences = backupAppPreferences(options),
                            backupSourcePreferences = backupSourcePreferences(options),
                            backupExtensionRepo = backupExtensionRepos(options),
                            backupSavedSearches = backupSavedSearches(options),
                        ),
                    )
                    if (writer.isEmpty) {
                        throw IllegalStateException(context.getString(MR.strings.empty_backup_error))
                    }
                }
            } catch (e: IOException) {
                throw BackupCreateException(context.getString(MR.strings.backup_location_unavailable), e)
            }
            val fileUri = file.uri

            // Make sure it's a valid backup file
            BackupFileValidator().validate(context, fileUri)

            if (isAutoBackup) {
                unfinishedBackup.delete()
                dir?.deleteBackupsOlderThan(file)
                backupPreferences.lastAutoBackupTimestamp().set(Instant.now().toEpochMilli())
            }

            return fileUri.toString()
        } catch (e: Exception) {
            Logger.e(e) { "Backup failed: ${e.message}" }
            file?.delete()
            throw e
        }
    }

    /** Only once there's a new one that is fine, or a failure would leave the user with fewer than before */
    private fun UniFile.deleteBackupsOlderThan(newest: UniFile) {
        try {
            listFiles { _, filename -> Backup.filenameRegex.matches(filename) }
                .orEmpty()
                .filter { it.name != newest.name }
                // By the date, which comes after the name of the app that made it
                .sortedByDescending { it.name?.substringAfter('_') }
                .drop(backupPreferences.numberOfBackups().get() - 1)
                .forEach { it.delete() }
        } catch (e: Exception) {
            Logger.w(e) { "Failed to delete older backups" }
        }
    }

    private suspend fun backupCategories(options: BackupOptions): List<BackupCategory> {
        if (!options.categories) return emptyList()

        return categoriesBackupCreator()
    }

    private fun backupMangas(
        mangas: List<Manga>,
        options: BackupOptions,
        categories: List<BackupCategory>,
    ): Flow<BackupManga> {
        if (!options.libraryEntries) return emptyFlow()

        return mangaBackupCreator(mangas, options, categories)
    }

    private fun backupSources(sourceIds: Set<Long>): List<BackupSource> {
        return sourcesBackupCreator(sourceIds)
    }

    private fun backupAppPreferences(options: BackupOptions): List<BackupPreference> {
        if (!options.appPrefs) return emptyList()

        return preferenceBackupCreator.createApp(includePrivatePreferences = options.includePrivate)
    }

    private fun backupSourcePreferences(options: BackupOptions): List<BackupSourcePreferences> {
        if (!options.sourcePrefs) return emptyList()

        return preferenceBackupCreator.createSource(includePrivatePreferences = options.includePrivate)
    }

    private suspend fun backupExtensionRepos(options: BackupOptions): List<BackupExtensionRepo> {
        if (!options.extensionRepos) return emptyList()

        return extensionReposBackupCreator()
    }

    private suspend fun backupSavedSearches(options: BackupOptions): List<BackupSavedSearch> {
        if (!options.sourcePrefs) return emptyList()

        return getSavedSearch.awaitAll().map(BackupSavedSearch::copyFrom)
    }
}
