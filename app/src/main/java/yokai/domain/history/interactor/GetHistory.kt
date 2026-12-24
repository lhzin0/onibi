package yokai.domain.history.interactor

import yokai.domain.history.HistoryRepository

class GetHistory(
    private val historyRepository: HistoryRepository,
) {
    suspend fun awaitByMangaId(mangaId: Long) = historyRepository.getByMangaId(mangaId)
    suspend fun awaitAllByMangaId(mangaId: Long) = historyRepository.getAllByMangaId(mangaId)

    /** What was read of every title, for when most of them are needed */
    suspend fun awaitReadingByManga() = historyRepository.getReadingByManga().associateBy { it.mangaId }
}
