package yokai.domain.manga.interactor

import yokai.domain.manga.MangaNotesRepository

class SetMangaNotes(
    private val mangaNotesRepository: MangaNotesRepository,
) {
    /** Replaces the notes of the entry, removing them when [notes] is blank. Returns what was saved. */
    suspend fun await(mangaId: Long, notes: String): String {
        val trimmed = notes.trim()
        if (trimmed.isEmpty()) {
            mangaNotesRepository.delete(mangaId)
        } else {
            mangaNotesRepository.upsert(mangaId, trimmed)
        }
        return trimmed
    }

    /** Only writes [notes] if the entry has none, as what's already there was written by the user too */
    suspend fun awaitIfEmpty(mangaId: Long, notes: String) {
        if (notes.isBlank() || !mangaNotesRepository.getByMangaId(mangaId).isNullOrBlank()) return
        await(mangaId, notes)
    }
}
