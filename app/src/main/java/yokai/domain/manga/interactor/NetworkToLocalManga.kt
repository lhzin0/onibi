package yokai.domain.manga.interactor

import eu.kanade.tachiyomi.data.database.models.create
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.model.SManga
import yokai.domain.manga.MangaRepository
import yokai.domain.manga.models.MangaUpdate

/**
 * The titles of a page of a source, as the database has them. The ones that aren't there yet are added all at once:
 * each write makes the library read itself again, and one for each title is what made long pages slow to show.
 */
class NetworkToLocalManga(
    private val mangaRepository: MangaRepository,
) {
    /** They come in the same order, without the ones that have no address, or are new and have no title */
    suspend fun await(mangas: List<SManga>, source: Long): List<Manga> {
        val found = mangas.mapNotNull { manga -> manga.read { url }?.let { it to manga } }
        if (found.isEmpty()) return emptyList()

        // The first one wins, in case the database has the same title twice
        val known = mangaRepository.getMangaByUrlsAndSource(found.map { it.first }.distinct(), source)
            .asReversed()
            .associateByTo(HashMap()) { it.url }

        val added = mutableListOf<Manga>()
        val renamed = mutableListOf<MangaUpdate>()
        found.forEach { (url, networkManga) ->
            val title = networkManga.read { title } ?: return@forEach
            val local = known[url]
            when {
                local == null -> {
                    val manga = Manga.create(url, title, source).also { it.copyFrom(networkManga) }
                    known[url] = manga
                    added += manga
                }

                local.title.isBlank() -> {
                    local.title = title
                    local.id?.let { renamed += MangaUpdate(id = it, title = title) }
                }

                // Only shown for now. If it's added to the library later, that's when this title is saved
                !local.favorite -> local.title = title
            }
        }
        if (added.isNotEmpty()) {
            mangaRepository.insertAll(added).forEachIndexed { index, id -> added[index].id = id }
        }
        if (renamed.isNotEmpty()) mangaRepository.updateAll(renamed)

        return found.mapNotNull { (url, _) -> known[url] }
    }

    /** Extensions may leave out what has no default, and one bad title is no reason to lose the whole page */
    private inline fun SManga.read(property: SManga.() -> String): String? =
        try {
            property()
        } catch (_: UninitializedPropertyAccessException) {
            null
        }
}
