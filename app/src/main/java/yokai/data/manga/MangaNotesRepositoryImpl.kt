package yokai.data.manga

import yokai.data.DatabaseHandler
import yokai.domain.manga.MangaNotesRepository

class MangaNotesRepositoryImpl(private val handler: DatabaseHandler) : MangaNotesRepository {
    override suspend fun getByMangaId(mangaId: Long): String? =
        handler.awaitOneOrNull { manga_notesQueries.getByMangaId(mangaId) }

    override suspend fun upsert(mangaId: Long, notes: String) {
        handler.await { manga_notesQueries.upsert(mangaId, notes) }
    }

    override suspend fun delete(mangaId: Long) {
        handler.await { manga_notesQueries.delete(mangaId) }
    }
}
