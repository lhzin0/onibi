package yokai.data.libraryUpdateError

import eu.kanade.tachiyomi.domain.manga.models.Manga
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import yokai.data.DatabaseHandler
import yokai.domain.libraryUpdateError.LibraryUpdateErrorRepository
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorKind
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorWithManga
import yokai.domain.libraryUpdateError.model.LibraryUpdateFailure

class LibraryUpdateErrorRepositoryImpl(private val handler: DatabaseHandler) : LibraryUpdateErrorRepository {
    override fun subscribeAll(): Flow<List<LibraryUpdateErrorWithManga>> =
        handler.subscribeToList { library_update_errorsQueries.selectAll(::mapLibraryUpdateErrorWithManga) }

    override fun subscribeCount(): Flow<Int> =
        handler.subscribeToOne { library_update_errorsQueries.count() }.map { it.toInt() }

    override suspend fun insertErrors(errors: Map<Manga, LibraryUpdateFailure>) {
        if (errors.isEmpty()) return
        val now = System.currentTimeMillis()
        handler.await(true) {
            errors.forEach { (manga, failure) ->
                val mangaId = manga.id ?: return@forEach
                library_update_errorsQueries.upsert(mangaId, failure.message, now, failure.kind.id)
            }
        }
    }

    override suspend fun deleteByIds(errorIds: List<Long>) {
        handler.await(true) {
            errorIds.chunked(500).forEach { library_update_errorsQueries.deleteByIds(it) }
        }
    }

    override suspend fun deleteUpdateFailures(mangaIds: List<Long>) {
        handler.await(true) {
            // SQLite takes a limited number of values in each query
            mangaIds.chunked(500).forEach { library_update_errorsQueries.deleteUpdateFailures(it) }
        }
    }

    override suspend fun deleteByMangaIds(mangaIds: List<Long>) {
        handler.await(true) {
            mangaIds.chunked(500).forEach { library_update_errorsQueries.deleteByMangaIds(it) }
        }
    }

    private fun mapLibraryUpdateErrorWithManga(
        errorId: Long,
        mangaId: Long,
        message: String?,
        date: Long,
        mangaTitle: String,
        mangaThumbnailUrl: String?,
        mangaSource: Long,
        kind: Long,
    ): LibraryUpdateErrorWithManga = LibraryUpdateErrorWithManga(
        errorId = errorId,
        mangaId = mangaId,
        message = message,
        date = date,
        mangaTitle = mangaTitle,
        mangaThumbnailUrl = mangaThumbnailUrl,
        mangaSource = mangaSource,
        kind = LibraryUpdateErrorKind.of(kind),
    )
}
