package yokai.domain.history.models

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** What the history tells about a chapter: only when it was last read, and the time spent on it in all */
data class ReadingEntry(
    val mangaId: Long,
    val lastRead: Long,
    val timeRead: Long,
    val isRead: Boolean,
)

/** What was read in the seven days from [start] */
data class WeeklySummary(
    val start: LocalDate,
    val chaptersPerDay: List<Int>,
    val readDuration: Long,
    val seriesCount: Int,
    /** Chapters read the week before, up to the same day if this week isn't over */
    val previousChapters: Int,
    val topMangaId: Long?,
    val topMangaChapters: Int,
    /** Days in a row with something read, up to today */
    val streak: Int,
) {
    val end: LocalDate get() = start.plusDays(DAYS - 1L)
    val chapters: Int get() = chaptersPerDay.sum()
    val isEmpty: Boolean get() = chapters == 0 && seriesCount == 0

    companion object {
        const val DAYS = 7

        /**
         * @param entries at least the ones of this week and the one before
         * @param readTimes of anything read lately, for the streak
         */
        fun of(
            start: LocalDate,
            today: LocalDate,
            zone: ZoneId,
            entries: List<ReadingEntry>,
            readTimes: List<Long>,
        ): WeeklySummary {
            fun dateOf(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()

            val byDay = entries.groupBy { ChronoUnit.DAYS.between(start, dateOf(it.lastRead)).toInt() }
            val week = (0 until DAYS).flatMap { byDay[it].orEmpty() }
            val daysToCompare = (ChronoUnit.DAYS.between(start, today).toInt() + 1).coerceIn(0, DAYS)
            val top = week.filter { it.isRead }
                .groupBy { it.mangaId }
                .maxWithOrNull(compareBy({ it.value.size }, { it.value.sumOf(ReadingEntry::timeRead) }))
            return WeeklySummary(
                start = start,
                chaptersPerDay = (0 until DAYS).map { day -> byDay[day].orEmpty().count { it.isRead } },
                readDuration = week.sumOf { it.timeRead },
                seriesCount = week.distinctBy { it.mangaId }.size,
                previousChapters = (0 until daysToCompare)
                    .sumOf { day -> byDay[day - DAYS].orEmpty().count { it.isRead } },
                topMangaId = top?.key,
                topMangaChapters = top?.value?.size ?: 0,
                streak = streakOf(readTimes.mapTo(hashSetOf(), ::dateOf), today),
            )
        }

        /** Today only counts once something was read, but doesn't break the streak until it's over */
        private fun streakOf(days: Set<LocalDate>, today: LocalDate): Int {
            val last = if (today in days) today else today.minusDays(1)
            return generateSequence(last) { it.minusDays(1) }.takeWhile { it in days }.count()
        }
    }
}
