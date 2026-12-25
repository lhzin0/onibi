package eu.kanade.tachiyomi.ui.migration.manga.process

import android.view.MenuItem
import androidx.recyclerview.widget.RecyclerView
import co.touchlab.kermit.Logger
import eu.davidea.flexibleadapter.FlexibleAdapter
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.History
import eu.kanade.tachiyomi.data.database.models.updateCoverLastModified
import eu.kanade.tachiyomi.data.library.CustomMangaManager
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.data.track.EnhancedTrackService
import eu.kanade.tachiyomi.data.track.TrackManager
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceManager
import eu.kanade.tachiyomi.ui.migration.MigrationFlags
import eu.kanade.tachiyomi.util.system.launchUI
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy
import yokai.domain.category.interactor.GetCategories
import yokai.domain.category.interactor.SetMangaCategories
import yokai.domain.chapter.interactor.GetChapter
import yokai.domain.chapter.interactor.UpdateChapter
import yokai.domain.chapter.models.ChapterUpdate
import yokai.domain.history.interactor.GetHistory
import yokai.domain.history.interactor.UpsertHistory
import yokai.domain.library.custom.model.CustomMangaInfo.Companion.getMangaInfo
import yokai.domain.libraryUpdateError.LibraryUpdateErrorRepository
import yokai.domain.manga.interactor.GetManga
import yokai.domain.manga.interactor.GetMangaNotes
import yokai.domain.manga.interactor.SetMangaNotes
import yokai.domain.manga.interactor.UpdateManga
import yokai.domain.manga.models.MangaUpdate
import yokai.domain.track.interactor.GetTrack
import yokai.domain.track.interactor.InsertTrack
import yokai.domain.ui.UiPreferences
import java.util.Date

class MigrationProcessAdapter(
    val controller: MigrationListController,
) : FlexibleAdapter<MigrationProcessItem>(null, controller, true) {

    private val getCategories: GetCategories by injectLazy()
    private val getManga: GetManga by injectLazy()

    /** Every title, no matter the [filter] */
    var items: List<MigrationProcessItem> = emptyList()
        private set

    /** Status of the titles to show, or null for all of them */
    var filter: Int? = null
        private set
    val preferences: PreferencesHelper by injectLazy()
    val uiPreferences: UiPreferences by injectLazy()
    val sourceManager: SourceManager by injectLazy()
    val coverCache: CoverCache by injectLazy()
    val customMangaManager: CustomMangaManager by injectLazy()

    var showOutline = uiPreferences.outlineOnCovers().get()
    val menuItemListener: MigrationProcessInterface = controller

    private val enhancedServices by lazy {
        Injekt.get<TrackManager>().services.filterIsInstance<EnhancedTrackService>()
    }

    fun setItems(items: List<MigrationProcessItem>) {
        this.items = items
        show(filter)
    }

    fun show(filter: Int?) {
        this.filter = filter
        updateDataSet(items.filter(::isShown))
    }

    /** Shows the new state of [item] and leaves the other rows as they are */
    fun update(item: MigrationProcessItem) {
        val index = items.indexOf(item)
        if (index < 0) return
        val position = getGlobalPositionOf(item)
        val isShown = isShown(item)
        when {
            position >= 0 && isShown -> notifyItemChanged(position)
            position >= 0 -> removeItem(position)
            isShown -> addItem(items.take(index).count(::isShown), item)
        }
    }

    private fun isShown(item: MigrationProcessItem) = filter.let { it == null || item.manga.migrationStatus == it }

    fun count(status: Int) = items.count { it.manga.migrationStatus == status }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        (holder as? MigrationProcessHolder)?.onRecycled()
    }

    interface MigrationProcessInterface {
        fun onMenuItemClick(item: MigrationProcessItem, menuItem: MenuItem)
        fun searchManually(item: MigrationProcessItem)
        fun removeManga(item: MigrationProcessItem)
        fun noMigration()
        fun updateCount()
    }

    fun readyItems() = items.filter { it.manga.migrationStatus == MigrationStatus.MANGA_FOUND }

    /** @return the ones that were migrated */
    suspend fun performMigrations(
        batch: List<MigrationProcessItem>,
        copy: Boolean,
        onProgress: (current: Int, total: Int) -> Unit,
    ): List<MigrationProcessItem> {
        val total = batch.size
        // Counts mangas actually migrated, not just processed - a manga whose search never
        // completed/matched is skipped below without migrating, but the loop still needs to
        // move on to the next one. Reporting the loop position as "current" made the dialog
        // claim e.g. "4/4" even when only 3 of 4 mangas had actually been migrated.
        val migrated = mutableListOf<MigrationProcessItem>()

        withContext(Dispatchers.IO) {
            batch.forEach { migratingManga ->
                val manga = migratingManga.manga
                if (manga.searchResult.initialized) {
                    val toMangaObj = manga.searchResult.get()?.let { getManga.awaitById(it) }
                    val prevManga = manga.manga()
                    val source = toMangaObj?.let { sourceManager.get(it.source) }
                    if (toMangaObj != null && prevManga != null && source != null) {
                        val prevSource = sourceManager.get(prevManga.source)
                        try {
                            migrateMangaInternal(
                                prevSource,
                                source,
                                prevManga,
                                toMangaObj,
                                !copy,
                            )
                            migrated += migratingManga
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // The others can still go
                            Logger.e(e) { "Failed to migrate ${prevManga.title}" }
                        }
                    }
                }
                withContext(Dispatchers.Main) {
                    onProgress(migrated.size, total)
                }
            }
        }
        return migrated
    }

    fun migrateManga(item: MigrationProcessItem, copy: Boolean) {
        val current = item.manga.current ?: return
        val target = item.manga.target ?: return
        launchUI {
            try {
                migrateMangaInternal(
                    current.source,
                    target.source,
                    current.manga,
                    target.manga,
                    !copy,
                )
                removeManga(item)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e(e) { "Failed to migrate ${current.manga.title}" }
                controller.activity?.toast(e.message)
            }
        }
    }

    fun removeManga(item: MigrationProcessItem) {
        if (item !in items) return
        menuItemListener.removeManga(item)
        item.manga.cancel()
        items = items - item
        getGlobalPositionOf(item).takeIf { it >= 0 }?.let(::removeItem)
        menuItemListener.updateCount()
        if (items.isEmpty()) menuItemListener.noMigration()
    }

    private suspend fun migrateMangaInternal(
        prevSource: Source?,
        source: Source,
        prevManga: Manga,
        manga: Manga,
        replace: Boolean,
    ) {
        if (controller.config == null) return
        val flags = preferences.migrateFlags().get()
        migrateMangaInternal(
            flags,
            enhancedServices,
            coverCache,
            customMangaManager,
            prevSource,
            source,
            prevManga,
            manga,
            replace,
        )
    }

    companion object {

        /** One for each number. More than one group may have the same chapter, and the one that was read is what counts. */
        internal fun chaptersToCopy(chapters: List<Chapter>, idsWithHistory: Set<Long?>): Map<Float, Chapter> =
            chapters.filter { it.isRecognizedNumber }
                .sortedWith(compareByDescending<Chapter> { it.read }.thenByDescending { it.id in idsWithHistory })
                .distinctBy { it.chapter_number }
                .associateBy { it.chapter_number }

        suspend fun migrateMangaInternal(
            flags: Int,
            enhancedServices: List<EnhancedTrackService>,
            coverCache: CoverCache,
            customMangaManager: CustomMangaManager,
            prevSource: Source?,
            source: Source,
            prevManga: Manga,
            manga: Manga,
            replace: Boolean,
        ): Unit = withContext(Dispatchers.IO) {
            // Found again in its own source, which was already refreshed. There's nothing to move, and taking the old
            // one out of the library would take out this one.
            if (prevManga.id == manga.id) {
                Injekt.get<LibraryUpdateErrorRepository>().deleteByMangaIds(listOf(manga.id!!))
                return@withContext
            }
            // Update chapters read
            if (MigrationFlags.hasChapters(flags)) {
                val getChapter: GetChapter = Injekt.get()
                val updateChapter: UpdateChapter = Injekt.get()
                val getHistory: GetHistory = Injekt.get()
                val upsertHistory: UpsertHistory = Injekt.get()

                val prevMangaChapters = getChapter.awaitAll(prevManga, false)
                val maxChapterRead =
                    prevMangaChapters.filter { it.read }.maxOfOrNull { it.chapter_number } ?: -1f
                val dbChapters = getChapter.awaitAll(manga, false)
                val prevHistoryList = getHistory.awaitAllByMangaId(prevManga.id!!)
                val historyByChapter = getHistory.awaitAllByMangaId(manga.id!!).associateBy { it.chapter_id }
                val prevHistoryByChapter = HashMap<Long?, History>()
                prevHistoryList.forEach { prevHistoryByChapter.putIfAbsent(it.chapter_id, it) }
                val prevChapterByNumber = chaptersToCopy(prevMangaChapters, prevHistoryByChapter.keys)
                val bookmarkedNumbers = prevMangaChapters.filter { it.bookmark }.mapTo(HashSet()) { it.chapter_number }
                val historyList = mutableListOf<History>()
                val chapterUpdates = mutableListOf<ChapterUpdate>()
                for (chapter in dbChapters) {
                    if (chapter.isRecognizedNumber) {
                        var update: ChapterUpdate? = null
                        val prevChapter = prevChapterByNumber[chapter.chapter_number]

                        if (prevChapter != null) {
                            // copy data from prevChapter -> chapter, without taking away what this one already has
                            update = ChapterUpdate(
                                id = chapter.id!!,
                                bookmark = true.takeIf { chapter.chapter_number in bookmarkedNumbers },
                                read = true.takeIf { prevChapter.read },
                                dateFetch = prevChapter.date_fetch,
                            )
                            prevHistoryByChapter[prevChapter.id]?.let { prevHistory ->
                                val history = History.create(chapter).apply {
                                    last_read = maxOf(prevHistory.last_read, historyByChapter[chapter.id]?.last_read ?: 0L)
                                    time_read = prevHistory.time_read
                                }
                                historyList.add(history)
                            }
                        } else if (chapter.chapter_number <= maxChapterRead) {
                            update = ChapterUpdate(
                                id = chapter.id!!,
                                read = true,
                            )
                        }
                        update?.let { chapterUpdates.add(it) }
                    }
                }
                updateChapter.awaitAll(chapterUpdates)
                upsertHistory.awaitBulk(historyList)
            }
            // Update categories
            if (MigrationFlags.hasCategories(flags)) {
                val getCategories: GetCategories = Injekt.get()
                val categories = getCategories.awaitByMangaId(prevManga.id) +
                    if (manga.favorite) getCategories.awaitByMangaId(manga.id) else emptyList()
                Injekt.get<SetMangaCategories>().await(
                    manga.id,
                    categories.mapNotNull { it.id?.toLong() }.distinct(),
                )
            }
            // Update track
            if (MigrationFlags.hasTracks(flags)) {
                val getTrack: GetTrack = Injekt.get()
                val currentTracks = getTrack.awaitAllByMangaId(manga.id).associateBy { it.sync_id }
                val tracksToUpdate =
                    getTrack.awaitAllByMangaId(prevManga.id).mapNotNull { track ->
                        // There's only one for each service
                        val current = currentTracks[track.sync_id]
                        if (current != null && current.last_chapter_read >= track.last_chapter_read) return@mapNotNull null
                        track.id = null
                        track.manga_id = manga.id!!

                        val service = enhancedServices
                            .firstOrNull { it.isTrackFrom(track, prevManga, prevSource) }
                        if (service != null) {
                            service.migrateTrack(track, manga, source)
                        } else {
                            track
                        }
                    }
                Injekt.get<InsertTrack>().awaitBulk(tracksToUpdate)
            }
            val updateManga: UpdateManga = Injekt.get()
            Injekt.get<LibraryUpdateErrorRepository>().deleteByMangaIds(listOf(prevManga.id!!))

            Injekt.get<SetMangaNotes>().awaitIfEmpty(manga.id!!, Injekt.get<GetMangaNotes>().await(prevManga.id!!))

            manga.favorite = true
            // Update custom cover & info
            manga.date_added =
                if (replace) prevManga.date_added else Date().time

            if (MigrationFlags.hasCustomMangaInfo(flags)) {
                if (coverCache.getCustomCoverFile(prevManga).exists()) {
                    coverCache.setCustomCoverToCache(
                        manga,
                        coverCache.getCustomCoverFile(prevManga).inputStream(),
                    )
                    manga.updateCoverLastModified()
                }

                customMangaManager.getManga(prevManga)?.let { customManga ->
                    customMangaManager.updateMangaInfo(
                        prevManga.id,
                        manga.id,
                        customManga.getMangaInfo(),
                        isMoved = replace,
                    )
                }
            }

            updateManga.await(
                MangaUpdate(
                    id = manga.id!!,
                    title = manga.ogTitle,
                    favorite = manga.favorite,
                    dateAdded = manga.date_added,
                ),
            )
            // Only after the other one is in the library, so that a failure never leaves the user without both
            if (replace) {
                prevManga.favorite = false
                updateManga.await(
                    MangaUpdate(
                        id = prevManga.id!!,
                        favorite = false,
                    ),
                )
            }
        }
    }
}
