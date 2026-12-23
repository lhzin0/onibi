package yokai.domain.libraryUpdateError

import eu.kanade.tachiyomi.domain.manga.models.Manga
import kotlinx.coroutines.flow.Flow
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorWithManga
import yokai.domain.libraryUpdateError.model.LibraryUpdateFailure

interface LibraryUpdateErrorRepository {
    fun subscribeAll(): Flow<List<LibraryUpdateErrorWithManga>>
    fun subscribeCount(): Flow<Int>
    suspend fun insertErrors(errors: Map<Manga, LibraryUpdateFailure>)
    suspend fun deleteByIds(errorIds: List<Long>)

    /** For titles that were checked fine, so the ones only waiting for a source to migrate to stay */
    suspend fun deleteUpdateFailures(mangaIds: List<Long>)
    suspend fun deleteByMangaIds(mangaIds: List<Long>)
}
