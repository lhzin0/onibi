package yokai.domain.history

import eu.kanade.tachiyomi.data.database.models.History
import eu.kanade.tachiyomi.data.database.models.MangaChapterHistory
import yokai.domain.history.models.ReadingEntry
import yokai.domain.history.models.TitleReading

interface HistoryRepository {
    suspend fun upsert(chapterId: Long, lastRead: Long, timeRead: Long): Long?
    suspend fun bulkUpsert(histories: List<History>)
    suspend fun getByMangaId(mangaId: Long): History?
    suspend fun getAllByMangaId(mangaId: Long): List<History>
    suspend fun getReadingEntries(from: Long, until: Long): List<ReadingEntry>
    suspend fun getReadingByManga(): List<TitleReading>
    suspend fun getReadTimes(from: Long): List<Long>

    suspend fun getRecentsUngrouped(filterScanlators: Boolean, search: String = "", limit: Long = 25L, offset: Long = 0L): List<MangaChapterHistory>
    suspend fun getRecentsBySeries(
        filterScanlators: Boolean,
        search: String = "",
        limit: Long = 25L,
        offset: Long = 0L,
    ): List<MangaChapterHistory>
    suspend fun getRecentsAll(
        includeRead: Boolean,
        filterScanlators: Boolean,
        search: String = "",
        limit: Long = 25L,
        offset: Long = 0L,
    ): List<MangaChapterHistory>
}
