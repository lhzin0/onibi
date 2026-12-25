package eu.kanade.tachiyomi.data.backup.create.creators

import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import eu.kanade.tachiyomi.data.library.CustomMangaManager
import eu.kanade.tachiyomi.domain.manga.models.Manga
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.data.DatabaseHandler
import yokai.domain.category.interactor.GetCategories
import yokai.domain.manga.interactor.GetExcludedScanlators
import yokai.domain.manga.interactor.GetMangaNotes
import yokai.domain.track.interactor.GetTrack

class MangaBackupCreator(
    private val customMangaManager: CustomMangaManager = Injekt.get(),
    private val handler: DatabaseHandler = Injekt.get(),
    private val getCategories: GetCategories = Injekt.get(),
    private val getTrack: GetTrack = Injekt.get(),
    private val getExcludedScanlators: GetExcludedScanlators = Injekt.get(),
    private val getMangaNotes: GetMangaNotes = Injekt.get(),
) {
    /**
     * Builds the entries a chunk at a time, so only one chunk's chapters are held at once.
     */
    operator fun invoke(
        mangas: List<Manga>,
        options: BackupOptions,
        categories: List<BackupCategory>,
    ): Flow<BackupManga> = flow {
        val categoriesByManga = if (options.categories) getCategories.awaitIdsByManga() else emptyMap()
        // The same ones that go in the file, or the titles would point to others if the user moves one in the meantime
        val categoryOrders = categories.associate { it.id.toInt() to it.order }

        // Wrapping each chunk in a transaction keeps every query in it on the same transaction
        // thread instead of dispatching (and context-switching) to the query dispatcher one
        // query at a time, which otherwise dominates backup creation time for large libraries.
        mangas.chunked(BACKUP_CHUNK_SIZE).forEach { chunk ->
            val entries = handler.await(inTransaction = true) {
                chunk.map { manga ->
                    backupManga(manga, options, categoriesByManga[manga.id].orEmpty().mapNotNull(categoryOrders::get))
                }
            }
            entries.forEach { emit(it) }
        }
    }

    private companion object {
        private const val BACKUP_CHUNK_SIZE = 100
    }

    /**
     * Convert a manga to Json
     *
     * @param manga manga that gets converted
     * @param options options for the backup
     * @param categories the order of each one of its categories
     * @return [BackupManga] containing manga in a serializable form
     */
    private suspend fun backupManga(manga: Manga, options: BackupOptions, categories: List<Int>): BackupManga {
        // Entry for this manga
        val mangaObject = BackupManga.copyFrom(manga, if (options.customInfo) customMangaManager else null)

        mangaObject.excludedScanlators = manga.id?.let { getExcludedScanlators.await(it) }
            ?.toList()
            .orEmpty()

        mangaObject.notes = manga.id?.let { getMangaNotes.await(it) }.orEmpty()

        // Check if user wants chapter information in backup
        if (options.chapters) {
            // Backup all the chapters. Uses getAllChaptersByMangaId instead of
            // getChaptersByMangaId(..., apply_filter = 0, ...) to skip the excluded_scanlators
            // join entirely, since we always want every chapter regardless of the scanlator
            // filter here.
            val chapters = manga.id?.let {
                handler.awaitList {
                    chaptersQueries.getAllChaptersByMangaId(it, BackupChapter::mapper)
                }
            }.orEmpty()
            if (chapters.isNotEmpty()) {
                mangaObject.chapters = chapters
            }
        }

        if (categories.isNotEmpty()) {
            mangaObject.categories = categories
        }

        // Check if user wants track information in backup
        if (options.tracking) {
            val tracks = manga.id?.let {
                getTrack.awaitAllByMangaId(it)
            }.orEmpty()
            if (tracks.isNotEmpty()) {
                mangaObject.tracking = tracks.map { BackupTracking.copyFrom(it) }
            }
        }

        // Check if user wants history information in backup
        if (options.history) {
            // Along with the url of each chapter, instead of reading all of the chapters again for it.
            val history = manga.id?.let {
                handler.awaitList {
                    historyQueries.getWithUrlByMangaId(it) { url, lastRead, timeRead ->
                        BackupHistory(url, lastRead ?: 0L, timeRead ?: 0L)
                    }
                }
            }.orEmpty()
            if (history.isNotEmpty()) {
                mangaObject.history = history
            }
        }

        return mangaObject
    }
}
