package yokai.domain.manga.interactor

import yokai.domain.manga.MangaNotesRepository

class GetMangaNotes(
    private val mangaNotesRepository: MangaNotesRepository,
) {
    /** What the user wrote about the entry, empty if there's nothing */
    suspend fun await(mangaId: Long): String = mangaNotesRepository.getByMangaId(mangaId).orEmpty()
}
