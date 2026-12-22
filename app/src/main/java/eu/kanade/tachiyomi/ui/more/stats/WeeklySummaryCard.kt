package eu.kanade.tachiyomi.ui.more.stats

import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import eu.kanade.tachiyomi.databinding.WeeklySummaryCardBinding
import eu.kanade.tachiyomi.ui.more.stats.StatsHelper.getReadDuration
import yokai.domain.history.models.WeeklySummary
import yokai.i18n.MR
import yokai.util.lang.getString
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** @param topTitle of the series read the most, if it's still known */
internal fun WeeklySummaryCardBinding.show(summary: WeeklySummary, topTitle: String?, today: LocalDate) {
    val context = root.context
    val isOver = summary.end < today
    val isLastWeek = isOver && summary.end.plusDays(WeeklySummary.DAYS.toLong()) >= today
    weekTitle.text = context.getString(
        when {
            !isOver -> MR.strings.this_week
            isLastWeek -> MR.strings.last_week
            else -> MR.strings.weekly_summary
        },
    )
    val format = DateTimeFormatter.ofPattern("d MMM", context.resources.configuration.locales[0])
    weekDates.text = context.getString(MR.strings.date_range, format.format(summary.start), format.format(summary.end))
    nextWeek.isInvisible = !isOver

    weekBars.setWeek(summary.start, summary.chaptersPerDay, today)
    weekChapters.text = summary.chapters.toString()
    weekDuration.text = summary.readDuration.getReadDuration("0")
    weekStreak.text = summary.streak.toString()

    val difference = summary.chapters - summary.previousChapters
    weekComparison.text = when {
        summary.isEmpty -> context.getString(MR.strings.nothing_read_this_week)
        summary.previousChapters == 0 && difference == 0 -> null
        difference == 0 -> context.getString(MR.strings.same_as_week_before)
        difference > 0 -> context.getString(MR.plurals.more_than_week_before, difference, difference)
        else -> context.getString(MR.plurals.fewer_than_week_before, abs(difference), abs(difference))
    }
    weekComparison.isVisible = !weekComparison.text.isNullOrEmpty()

    weekTop.isVisible = topTitle != null
    weekTopTitle.text = topTitle
    weekTopChapters.text = context.getString(
        MR.plurals.chapters_plural,
        summary.topMangaChapters,
        summary.topMangaChapters.toString(),
    )
}
