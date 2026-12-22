package yokai.domain.manga

interface MangaNotesRepository {
    suspend fun getByMangaId(mangaId: Long): String?
    suspend fun upsert(mangaId: Long, notes: String)
    suspend fun delete(mangaId: Long)
}
