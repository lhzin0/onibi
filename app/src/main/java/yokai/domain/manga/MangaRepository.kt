package yokai.domain.manga

import eu.kanade.tachiyomi.data.database.models.LibraryManga
import eu.kanade.tachiyomi.data.database.models.MangaCategory
import eu.kanade.tachiyomi.domain.manga.models.Manga
import kotlinx.coroutines.flow.Flow
import yokai.domain.manga.models.MangaUpdate

interface MangaRepository {
    suspend fun getMangaList(): List<Manga>
    suspend fun getMangaByUrlAndSource(url: String, source: Long): Manga?
    suspend fun getMangaByUrlsAndSource(urls: List<String>, source: Long): List<Manga>
    fun getMangaByUrlAndSourceAsFlow(url: String, source: Long): Flow<Manga?>
    suspend fun getMangaById(id: Long): Manga?
    suspend fun getMangaByIds(ids: List<Long>): List<Manga>
    fun getMangaByIdsAsFlow(ids: List<Long>): Flow<List<Manga>>
    suspend fun getFavorites(): List<Manga>
    suspend fun getReadNotFavorites(): List<Manga>
    suspend fun getDuplicateFavorite(title: String, source: Long): Manga?
    suspend fun getFavoriteTitlesOfOtherSources(source: Long): List<String>
    suspend fun getLibraryManga(): List<LibraryManga>
    fun getLibraryMangaAsFlow(isShown: Flow<Boolean>): Flow<List<LibraryManga>>
    suspend fun update(update: MangaUpdate): Boolean
    suspend fun updateAll(updates: List<MangaUpdate>): Boolean
    suspend fun insert(manga: Manga): Long?
    suspend fun insertAll(mangas: List<Manga>): List<Long>
    suspend fun setCategories(mangaId: Long, categoryIds: List<Long>)
    suspend fun setMultipleMangaCategories(mangaIds: List<Long>, mangaCategories: List<MangaCategory>)
}
