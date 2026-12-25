package yokai.presentation.libraryUpdateError

import android.content.Context
import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.tachiyomi.data.database.models.removeCover
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import eu.kanade.tachiyomi.source.SourceManager
import eu.kanade.tachiyomi.util.system.launchIO
import eu.kanade.tachiyomi.util.system.launchNonCancellableIO
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.domain.libraryUpdateError.LibraryUpdateErrorRepository
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorKind
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorWithManga
import yokai.domain.manga.interactor.GetLibraryManga
import yokai.domain.manga.interactor.GetManga
import yokai.domain.manga.interactor.UpdateManga
import yokai.domain.manga.models.MangaUpdate

class LibraryUpdateErrorScreenModel(
    private val libraryUpdateErrorRepository: LibraryUpdateErrorRepository = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val downloadManager: DownloadManager = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
) : StateScreenModel<LibraryUpdateErrorScreenState>(LibraryUpdateErrorScreenState()) {

    init {
        screenModelScope.launchIO {
            libraryUpdateErrorRepository.subscribeAll().collectLatest { errors ->
                val items = errors.map { LibraryUpdateErrorItem(it, sourceManager.getOrStub(it.mangaSource).name) }
                val ids = errors.mapTo(HashSet()) { it.mangaId }
                mutableState.update {
                    // The ones that are gone from the list can't stay selected
                    it.copy(isLoading = false, groups = items.byKind(), selected = it.selected.filterTo(HashSet(), ids::contains))
                }
            }
        }
    }

    fun toggle(mangaIds: Collection<Long>) {
        mutableState.update {
            val areAllSelected = it.selected.containsAll(mangaIds)
            it.copy(selected = if (areAllSelected) it.selected - mangaIds.toSet() else it.selected + mangaIds)
        }
    }

    fun dismissSelected() {
        val ids = takeSelected()
        screenModelScope.launchIO { libraryUpdateErrorRepository.deleteByMangaIds(ids) }
    }

    fun retrySelected(context: Context) = retry(context, takeSelected())

    fun retryAll(context: Context) = retry(context, state.value.failedUpdateIds)

    private fun retry(context: Context, mangaIds: List<Long>) {
        val ids = mangaIds.toSet()
        screenModelScope.launchIO {
            val manga = getLibraryManga.await().filter { it.manga.id in ids }.distinctBy { it.manga.id }
            if (manga.isNotEmpty()) LibraryUpdateJob.startNow(context, mangaToUse = manga, isRetry = true)
        }
    }

    fun removeSelectedFromLibrary(deleteDownloads: Boolean) {
        val ids = takeSelected()
        // Leaving the screen can't leave it half done
        screenModelScope.launchNonCancellableIO {
            val mangas = getManga.awaitByIds(ids)
            updateManga.awaitAll(ids.map { MangaUpdate(it, favorite = false) })
            libraryUpdateErrorRepository.deleteByMangaIds(ids)
            mangas.forEach { manga ->
                manga.removeCover()
                if (deleteDownloads) downloadManager.deleteManga(manga, sourceManager.getOrStub(manga.source))
            }
        }
    }

    private fun takeSelected(): List<Long> {
        val ids = state.value.selected.toList()
        mutableState.update { it.copy(selected = emptySet()) }
        return ids
    }
}

/** The kinds that can be solved for good come first. Within each, the titles of a source stay together */
internal fun List<LibraryUpdateErrorItem>.byKind(): Map<LibraryUpdateErrorKind, List<LibraryUpdateErrorItem>> =
    sortedWith(compareBy({ it.error.kind }, { it.sourceName }, { it.error.mangaTitle })).groupBy { it.error.kind }

@Immutable
data class LibraryUpdateErrorItem(
    val error: LibraryUpdateErrorWithManga,
    val sourceName: String,
)

@Immutable
data class LibraryUpdateErrorScreenState(
    val isLoading: Boolean = true,
    val groups: Map<LibraryUpdateErrorKind, List<LibraryUpdateErrorItem>> = emptyMap(),
    /** Ids of the titles */
    val selected: Set<Long> = emptySet(),
) {
    val allIds: List<Long>
        get() = groups.values.flatten().map { it.error.mangaId }

    /** The other ones failed to migrate, which an update doesn't solve */
    val failedUpdateIds: List<Long>
        get() = (groups - LibraryUpdateErrorKind.NO_MATCH).values.flatten().map { it.error.mangaId }
}
