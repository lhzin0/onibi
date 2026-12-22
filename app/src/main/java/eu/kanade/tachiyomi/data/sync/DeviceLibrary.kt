package eu.kanade.tachiyomi.data.sync

import android.content.Context
import co.touchlab.kermit.Logger
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.restore.restorers.CategoriesBackupRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaBackupRestorer
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.data.DatabaseHandler
import yokai.domain.category.interactor.DeleteCategories
import yokai.domain.category.interactor.GetCategories
import yokai.domain.category.interactor.SetMangaCategories
import yokai.domain.chapter.interactor.GetChapter
import yokai.domain.chapter.interactor.UpdateChapter
import yokai.domain.chapter.models.ChapterUpdate
import yokai.domain.history.interactor.UpsertHistory
import yokai.domain.manga.interactor.GetManga
import yokai.domain.manga.interactor.SetExcludedScanlators
import yokai.domain.manga.interactor.SetMangaNotes
import yokai.domain.manga.interactor.UpdateManga
import yokai.domain.manga.models.MangaUpdate
import yokai.domain.track.interactor.DeleteTrack

/** The library in the database, read and written as a backup. Settings are left for each device. */
class DeviceLibrary(
    private val context: Context,
    private val handler: DatabaseHandler = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
    private val getChapter: GetChapter = Injekt.get(),
    private val updateChapter: UpdateChapter = Injekt.get(),
    private val getCategories: GetCategories = Injekt.get(),
    private val setMangaCategories: SetMangaCategories = Injekt.get(),
    private val setMangaNotes: SetMangaNotes = Injekt.get(),
    private val upsertHistory: UpsertHistory = Injekt.get(),
    private val deleteTrack: DeleteTrack = Injekt.get(),
    private val deleteCategories: DeleteCategories = Injekt.get(),
    private val setExcludedScanlators: SetExcludedScanlators = Injekt.get(),
) : SyncLibrary {

    override suspend fun read(): Backup = BackupCreator(context).create(
        BackupOptions(appPrefs = false, sourcePrefs = false, extensionRepos = false),
    )

    override suspend fun apply(categories: List<BackupCategory>, changes: List<Pair<BackupManga, BackupManga?>>) {
        CategoriesBackupRestorer().restoreCategories(categories) {}
        val names = categories.associate { it.order to it.name }
        val (kept, deleted) = getCategories.await().partition { it.name in names.values }
        deleted.forEach { category -> category.id?.let { deleteCategories.awaitOne(it.toLong()) } }
        val categoryIds = kept.associate { it.name to it.id }
        val restorer = MangaBackupRestorer()

        changes
            .chunked(CHUNK_SIZE)
            .forEach { chunk ->
                handler.await(inTransaction = true) {
                    chunk.forEach { (manga, before) ->
                        restorer.restoreManga(
                            manga.changesSince(before),
                            categories,
                            onComplete = {},
                            onError = { _, e -> Logger.e(e) { "Failed to sync a series" } },
                        )
                        if (before != null) {
                            try {
                                replace(manga, before, manga.categories.mapNotNull { names[it] }.mapNotNull { categoryIds[it]?.toLong() })
                            } catch (e: Exception) {
                                Logger.e(e) { "Failed to sync a series" }
                            }
                        }
                    }
                }
            }
    }

    /** Restoring looks at every chapter there is, which would take too long for the usual handful */
    private fun BackupManga.changesSince(before: BackupManga?): BackupManga {
        before ?: return this
        val chaptersBefore = before.chapters.associateBy { it.url }
        val historyBefore = before.history.associateBy { it.url }
        val newHistory = history.filter { it != historyBefore[it.url] }
        val urls = newHistory.mapTo(hashSetOf()) { it.url }
        return copy(
            chapters = chapters.filter { it.url in urls || it != chaptersBefore[it.url] },
            history = newHistory,
            // These would only be added
            categories = emptyList(),
            excludedScanlators = emptyList(),
        )
    }

    /** Restoring only ever adds, so what was undone or moved in another device is done here */
    private suspend fun replace(manga: BackupManga, before: BackupManga, categoryIds: List<Long>) {
        val id = getManga.awaitByUrlAndSource(manga.url, manga.source)?.id ?: return
        if (manga.favorite != before.favorite || manga.dateAdded != before.dateAdded) {
            updateManga.await(MangaUpdate(id = id, favorite = manga.favorite, dateAdded = manga.dateAdded))
        }
        if (manga.categories != before.categories) setMangaCategories.await(id, categoryIds)
        if (manga.notes != before.notes) setMangaNotes.await(id, manga.notes)
        if (manga.excludedScanlators != before.excludedScanlators) {
            setExcludedScanlators.await(id, manga.excludedScanlators.toSet())
        }

        val trackers = manga.tracking.mapTo(hashSetOf()) { it.syncId }
        before.tracking.filter { it.syncId !in trackers }.forEach { deleteTrack.awaitForManga(id, it.syncId.toLong()) }

        val chaptersBefore = before.chapters.associateBy { it.url }
        val history = manga.history.associateBy { it.url }
        val erased = before.history.filter { it.lastRead > 0L && (history[it.url]?.lastRead ?: 0L) <= 0L && it.url in chaptersBefore }
        val changed = manga.chapters.filter { chapter ->
            chaptersBefore[chapter.url]?.let { it.progress != chapter.progress } == true
        }
        if (changed.isEmpty() && erased.isEmpty()) return
        val chapterIds = getChapter.awaitAllUnfiltered(id).associate { it.url to it.id }
        erased.forEach { entry ->
            val chapterId = chapterIds[entry.url] ?: return@forEach
            if (entry.url in history) {
                // The time is added to what's there
                upsertHistory.await(chapterId, lastRead = 0L, timeRead = 0L)
            } else {
                handler.await { historyQueries.deleteByChapterId(chapterId) }
            }
        }
        updateChapter.awaitAll(
            changed.mapNotNull { chapter ->
                ChapterUpdate(
                    id = chapterIds[chapter.url] ?: return@mapNotNull null,
                    read = chapter.read,
                    bookmark = chapter.bookmark,
                    lastPageRead = chapter.lastPageRead.toLong(),
                    pagesLeft = chapter.pagesLeft.toLong(),
                )
            },
        )
        LibraryUpdateJob.updateMutableFlow.tryEmit(id)
    }

    private val BackupChapter.progress get() = listOf(read, bookmark, lastPageRead, pagesLeft)

    private companion object {
        const val CHUNK_SIZE = 50
    }
}
