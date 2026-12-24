package yokai.domain.manga.interactor

import eu.kanade.tachiyomi.domain.manga.models.Manga
import kotlinx.coroutines.flow.map
import yokai.domain.manga.MangaRepository

class GetManga(
    private val mangaRepository: MangaRepository,
) {
    suspend fun awaitAll() = mangaRepository.getMangaList()

    /** The same as [awaitByIds], again each time that any title changes */
    fun subscribeByIds(ids: List<Long>) = mangaRepository.getMangaByIdsAsFlow(ids).map { it.inOrderOf(ids) }
    fun subscribeByUrlAndSource(url: String, source: Long) = mangaRepository.getMangaByUrlAndSourceAsFlow(url, source)

    suspend fun awaitByUrlAndSource(url: String, source: Long) = mangaRepository.getMangaByUrlAndSource(url, source)
    suspend fun awaitById(id: Long) = mangaRepository.getMangaById(id)

    /** Meant for a few titles. They come in the order of [ids], without the ones that aren't there anymore */
    suspend fun awaitByIds(ids: List<Long>) = mangaRepository.getMangaByIds(ids).inOrderOf(ids)
    suspend fun awaitFavorites() = mangaRepository.getFavorites()
    suspend fun awaitReadNotFavorites() = mangaRepository.getReadNotFavorites()
    suspend fun awaitDuplicateFavorite(
        title: String,
        source: Long,
    ) = mangaRepository.getDuplicateFavorite(title, source)

    /** In lower case, to look up the titles of a whole page in, instead of asking [awaitDuplicateFavorite] for each */
    suspend fun awaitFavoriteTitlesOfOtherSources(source: Long): Set<String> =
        mangaRepository.getFavoriteTitlesOfOtherSources(source).mapTo(HashSet()) { it.lowercase() }

    private fun List<Manga>.inOrderOf(ids: List<Long>): List<Manga> {
        val byId = associateBy { it.id }
        return ids.mapNotNull(byId::get)
    }
}
