package yokai.domain.history.interactor

import yokai.domain.history.HistoryRepository
import yokai.domain.history.models.WeeklySummary
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

class GetWeeklySummary(
    private val historyRepository: HistoryRepository,
) {
    /** @param weeksAgo 0 for the current week */
    suspend fun await(weeksAgo: Int = 0): WeeklySummary {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val start = startOfWeek(today).minusWeeks(weeksAgo.toLong())
        fun LocalDate.toMillis() = atStartOfDay(zone).toInstant().toEpochMilli()
        return WeeklySummary.of(
            start = start,
            today = today,
            zone = zone,
            entries = historyRepository.getReadingEntries(
                from = start.minusDays(WeeklySummary.DAYS.toLong()).toMillis(),
                until = start.plusDays(WeeklySummary.DAYS.toLong()).toMillis(),
            ),
            readTimes = historyRepository.getReadTimes(from = today.minusYears(1).toMillis()),
        )
    }

    companion object {
        fun startOfWeek(date: LocalDate): LocalDate =
            date.with(TemporalAdjusters.previousOrSame(WeekFields.of(Locale.getDefault()).firstDayOfWeek))
    }
}
