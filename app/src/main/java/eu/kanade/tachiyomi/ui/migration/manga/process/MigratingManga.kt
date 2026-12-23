package eu.kanade.tachiyomi.ui.migration.manga.process

import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceManager
import eu.kanade.tachiyomi.util.view.DeferredField
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import uy.kohesive.injekt.injectLazy
import yokai.domain.chapter.interactor.GetChapter
import yokai.domain.manga.interactor.GetManga
import kotlin.coroutines.CoroutineContext

class MigratingManga(
    private val sourceManager: SourceManager,
    val mangaId: Long,
    parentContext: CoroutineContext,
) {
    private val getManga: GetManga by injectLazy()
    private val getChapter: GetChapter by injectLazy()
    val searchResult = DeferredField<Long?>()

    /** Sources to look in and how many already were, or null until its turn comes */
    val progress = MutableStateFlow<Pair<Int, Int>?>(null)

    // A proper CoroutineScope (not just a CoroutineContext) so it can be
    // cleanly cancelled and its children are tracked. SupervisorJob means
    // one failing source search doesn't cancel sibling searches.
    val migrationScope = CoroutineScope(parentContext + SupervisorJob(parentContext[Job]) + Dispatchers.Default)

    // Keep a context reference for call sites that need CoroutineContext directly.
    val migrationJob: CoroutineContext get() = migrationScope.coroutineContext

    var migrationStatus: Int = MigrationStatus.RUNNUNG

    /** The title as it is now, there once [load] ends */
    @Volatile
    var current: Entry? = null
        private set

    /** What it would be migrated to */
    @Volatile
    var target: Entry? = null
        private set

    /** Reads what the list shows ahead of time, so that its rows never have to wait for it */
    suspend fun load() {
        if (current == null) current = entry(mangaId)
    }

    /** Ends its search with the title of [targetId], or without any */
    suspend fun setTarget(targetId: Long?) {
        target = targetId?.let { entry(it) }
        migrationStatus = if (target == null) MigrationStatus.MANGA_NOT_FOUND else MigrationStatus.MANGA_FOUND
        searchResult.set(target?.manga?.id)
    }

    suspend fun manga(): Manga? {
        load()
        return current?.manga
    }

    private suspend fun entry(id: Long): Entry? {
        val manga = getManga.awaitById(id) ?: return null
        val latestChapter = getChapter.awaitAll(manga, false).maxOfOrNull { it.chapter_number } ?: -1f
        return Entry(manga, sourceManager.getOrStub(manga.source), latestChapter)
    }

    class Entry(val manga: Manga, val source: Source, val latestChapter: Float)

    /** Cancel all in-flight coroutines for this manga entry. */
    fun cancel() {
        migrationScope.cancel()
    }

    fun toModal(): MigrationProcessItem {
        // Create the model object.
        return MigrationProcessItem(this)
    }
}

class MigrationStatus {
    companion object {
        val RUNNUNG = 0
        val MANGA_FOUND = 1
        val MANGA_NOT_FOUND = 2
    }
}
