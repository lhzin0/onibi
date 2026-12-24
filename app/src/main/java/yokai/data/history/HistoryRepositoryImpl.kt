package yokai.data.history

import co.touchlab.kermit.Logger
import eu.kanade.tachiyomi.data.database.models.History
import eu.kanade.tachiyomi.data.database.models.MangaChapterHistory
import eu.kanade.tachiyomi.util.system.toInt
import yokai.data.DatabaseHandler
import yokai.domain.history.HistoryRepository
import yokai.domain.history.models.ReadingEntry
import yokai.domain.history.models.TitleReading

class HistoryRepositoryImpl(private val handler: DatabaseHandler) : HistoryRepository {
    override suspend fun upsert(chapterId: Long, lastRead: Long, timeRead: Long) =
        try {
            handler.awaitOneOrNullExecutable(true) {
                historyQueries.upsert(chapterId, lastRead, timeRead)
                historyQueries.selectLastInsertedRowId()
            }
        } catch (e: Exception) {
            Logger.e(e) { "Failed to upsert history for chapter with id '$chapterId'" }
            null
        }

    override suspend fun bulkUpsert(histories: List<History>) =
        handler.await(true) {
            histories.forEach { history ->
                try {
                    historyQueries.upsert(
                        history.chapter_id,
                        history.last_read,
                        history.time_read,
                    )
                } catch (e: Exception) {
                    Logger.e(e) { "Failed to upsert history for chapter with id '${history.chapter_id}'" }
                }
            }
        }

    override suspend fun getByMangaId(mangaId: Long): History? =
        handler.awaitOneOrNull { historyQueries.getByMangaId(mangaId, History::mapper) }

    override suspend fun getAllByMangaId(mangaId: Long): List<History> =
        handler.awaitList { historyQueries.getByMangaId(mangaId, History::mapper) }

    override suspend fun getReadingEntries(from: Long, until: Long): List<ReadingEntry> =
        handler.awaitList {
            historyQueries.getReadingEntries(from, until) { mangaId, lastRead, timeRead, read ->
                ReadingEntry(mangaId, lastRead ?: 0L, timeRead ?: 0L, read)
            }
        }

    override suspend fun getReadingByManga(): List<TitleReading> =
        handler.awaitList {
            historyQueries.getReadingByManga { mangaId, timeRead, firstRead, hasReadChapters ->
                TitleReading(mangaId, timeRead?.toLong() ?: 0L, firstRead, hasReadChapters)
            }
        }

    override suspend fun getReadTimes(from: Long): List<Long> =
        handler.awaitList { historyQueries.getReadTimes(from) { it ?: 0L } }

    override suspend fun getRecentsUngrouped(
        filterScanlators: Boolean,
        search: String,
        limit: Long,
        offset: Long,
    ): List<MangaChapterHistory> =
        handler.awaitList {
            historyQueries.getRecentsUngrouped(
                search,
                filterScanlators.toInt().toLong(),
                limit,
                offset,
                MangaChapterHistory::mapper,
            )
        }

    override suspend fun getRecentsBySeries(
        filterScanlators: Boolean,
        search: String,
        limit: Long,
        offset: Long,
    ): List<MangaChapterHistory> =
        handler.awaitList {
            historyQueries.getRecentsBySeries(
                search,
                filterScanlators.toInt().toLong(),
                limit,
                offset,
                MangaChapterHistory::mapper,
            )
        }

    override suspend fun getRecentsAll(
        includeRead: Boolean,
        filterScanlators: Boolean,
        search: String,
        limit: Long,
        offset: Long,
    ): List<MangaChapterHistory> =
        handler.awaitList {
            historyQueries.getRecentsAll(
                search = search,
                include_read = includeRead.toInt().toLong(),
                apply_filter = filterScanlators.toInt().toLong(),
                limit = limit,
                offset = offset,
                mapper = MangaChapterHistory::mapper,
            )
        }
}
