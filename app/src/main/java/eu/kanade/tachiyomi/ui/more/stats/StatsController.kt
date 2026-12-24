package eu.kanade.tachiyomi.ui.more.stats

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import co.touchlab.kermit.Logger
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.ValueFormatter
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.database.models.LibraryManga
import eu.kanade.tachiyomi.data.database.models.Track
import eu.kanade.tachiyomi.data.summary.WeeklySummaryJob
import eu.kanade.tachiyomi.databinding.StatsControllerBinding
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.base.controller.BaseLegacyController
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.manga.MangaDetailsController
import eu.kanade.tachiyomi.ui.more.stats.details.StatsDetailsController
import eu.kanade.tachiyomi.util.isLocal
import eu.kanade.tachiyomi.util.mapStatus
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.roundToTwoDecimal
import eu.kanade.tachiyomi.util.system.withIOContext
import eu.kanade.tachiyomi.util.view.compatToolTipText
import eu.kanade.tachiyomi.util.view.scrollViewWith
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import yokai.i18n.MR
import yokai.util.coil.loadManga
import yokai.util.lang.getString
import java.time.LocalDate
import kotlin.math.roundToInt
import android.R as AR

/** Leaves more to the text, where there's no room for the icons without breaking words */
internal fun StatsControllerBinding.fitTiles() {
    val configuration = root.resources.configuration
    val hasRoom = configuration.screenWidthDp / configuration.fontScale >= 300
    listOf(
        statsTotalMangaText, statsTotalChaptersText, statsChaptersReadText, statsReadDurationText,
        statsChaptersDownloadedText, statsGlobalUpdateMangaText, statsTrackedMangaText, statsMangaMeanScoreText,
        statsMangaLocalText, statsTotalTagsText, statsSourcesText, statsTrackersText,
    ).forEach {
        val texts = it.parent as View
        (texts.parent as ViewGroup).getChildAt(0).isVisible = hasRoom
        if (!hasRoom) texts.updateLayoutParams<ViewGroup.MarginLayoutParams> { marginStart = 0 }
    }
    if (!hasRoom) {
        // The legend goes below the chart
        mangaStatsStatusPieChart.updateLayoutParams<ConstraintLayout.LayoutParams> {
            endToStart = ConstraintLayout.LayoutParams.UNSET
            endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            bottomToBottom = ConstraintLayout.LayoutParams.UNSET
        }
        mangaStatsStatusRecyclerView.updateLayoutParams<ConstraintLayout.LayoutParams> {
            marginStart = 0
            startToEnd = ConstraintLayout.LayoutParams.UNSET
            startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            topToTop = ConstraintLayout.LayoutParams.UNSET
            topToBottom = mangaStatsStatusPieChart.id
        }
    }
}

class StatsController(bundle: Bundle? = null) : BaseLegacyController<StatsControllerBinding>(bundle) {

    /** @param weeksAgo week to start the summary on, 0 for the current one */
    constructor(weeksAgo: Int) : this(bundleOf(WEEKS_AGO to weeksAgo))

    private var weeksAgo = args.getInt(WEEKS_AGO)
    private var summaryJob: Job? = null

    val presenter = StatsPresenter()

    private val mangaDistinct get() = presenter.mangaDistinct
    private var scoresList = emptyList<Double>()

    /**
     * Returns the toolbar title to show when this controller is attached.
     */
    override fun getTitle() = activity?.getString(MR.strings.statistics)

    override fun createBinding(inflater: LayoutInflater) = StatsControllerBinding.inflate(inflater)

    override fun onViewCreated(view: View) {
        super.onViewCreated(view)
        scrollViewWith(binding.statsScrollView, true)
        binding.fitTiles()
        setupWeeklySummary()
        viewScope.launch {
            val stats = withIOContext { loadGeneralStats() }
            scoresList = stats.scores
            bindGeneralStats(stats)
            if (mangaDistinct.isNotEmpty()) {
                binding.viewDetailLayout.setOnClickListener {
                    router.pushController(StatsDetailsController().withFadeTransaction())
                }
                handleStatusDistribution()
            }
            if (scoresList.isNotEmpty()) handleScoreDistribution()
        }
    }

    private fun setupWeeklySummary() {
        val preference = presenter.weeklySummaryNotification
        with(binding.weeklySummary) {
            previousWeek.setOnClickListener { showWeek(weeksAgo + 1) }
            nextWeek.setOnClickListener { showWeek(weeksAgo - 1) }
            weekNotification.isChecked = preference.get()
            weekNotification.setOnCheckedChangeListener { _, isChecked ->
                preference.set(isChecked)
                if (isChecked) (activity as? MainActivity)?.showNotificationPermissionPrompt(true)
                activity?.applicationContext?.let(WeeklySummaryJob::setupTask)
            }
        }
        showWeek(weeksAgo)
    }

    private fun showWeek(newWeeksAgo: Int) {
        weeksAgo = newWeeksAgo.coerceAtLeast(0)
        summaryJob?.cancel()
        summaryJob = viewScope.launch {
            val (summary, manga) = withIOContext { presenter.getWeeklySummary(weeksAgo) }
            with(binding.weeklySummary) {
                show(summary, manga?.title, LocalDate.now())
                manga ?: return@launch
                weekTopCover.loadManga(manga)
                weekTop.setOnClickListener {
                    router.pushController(MangaDetailsController(manga).withFadeTransaction())
                }
            }
        }
    }

    override fun onSaveViewState(view: View, outState: Bundle) {
        super.onSaveViewState(view, outState)
        args.putInt(WEEKS_AGO, weeksAgo)
    }

    private fun loadGeneralStats(): GeneralStats {
        val tracks = presenter.getTracksByManga()
        val mangaTracks = mangaDistinct.map { it to tracks[it.manga.id].orEmpty() }
        return GeneralStats(
            scores = getScoresList(mangaTracks),
            trackedManga = mangaTracks.count { it.second.isNotEmpty() },
            downloadedChapters = mangaDistinct.sumOf { presenter.getDownloadCount(it) },
            totalTags = mangaDistinct.flatMap { it.manga.getTags() }.distinct().count(),
            globalUpdateManga = presenter.getGlobalUpdateManga().count(),
            sources = presenter.getSources().count(),
            trackers = presenter.getLoggedTrackers().count(),
            readDuration = presenter.getReadDuration(),
        )
    }

    private fun bindGeneralStats(stats: GeneralStats) {
        with(binding) {
            viewDetailLayout.isVisible = mangaDistinct.isNotEmpty()
            statsTotalMangaText.text = mangaDistinct.count().toString()
            statsTotalChaptersText.text = mangaDistinct.sumOf { it.totalChapters }.toString()
            statsChaptersReadText.text = mangaDistinct.sumOf { it.read }.toString()
            statsMangaMeanScoreText.text = if (stats.scores.isEmpty()) {
                statsMangaMeanScoreText.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0)
                activity?.getString(MR.strings.none)
            } else {
                stats.scores.average().roundToTwoDecimal().toString()
            }
            statsTrackedMangaText.text = stats.trackedManga.toString()
            statsChaptersDownloadedText.text = stats.downloadedChapters.toString()
            statsTotalTagsText.text = stats.totalTags.toString()
            statsMangaLocalText.text = mangaDistinct.count { it.manga.isLocal() }.toString()
            statsGlobalUpdateMangaText.text = stats.globalUpdateManga.toString()
            statsSourcesText.text = stats.sources.toString()
            statsTrackersText.text = stats.trackers.toString()
            statsReadDurationText.text = stats.readDuration
            statsReadDurationLayout.compatToolTipText = activity?.getString(MR.strings.read_duration_info)
        }
    }

    private class GeneralStats(
        val scores: List<Double>,
        val trackedManga: Int,
        val downloadedChapters: Int,
        val totalTags: Int,
        val globalUpdateManga: Int,
        val sources: Int,
        val trackers: Int,
        val readDuration: String,
    )

    private fun getScoresList(mangaTracks: List<Pair<LibraryManga, List<Track>>>): List<Double> {
        return mangaTracks.filter { it.second.isNotEmpty() }
            .map {
                it.second.filter { track -> track.score > 0 }
                    .mapNotNull { track -> presenter.get10PointScore(track) }
                    .average()
            }.filter { it > 0.0 }
    }

    private fun Manga.getTags(): List<String> {
        return getGenres()?.map { it.uppercase() } ?: emptyList()
    }

    private fun handleStatusDistribution() {
        binding.mangaStatsStatusLayout.isVisible = true
        val statusMap = StatsHelper.STATUS_COLOR_MAP
        val pieEntries = ArrayList<PieEntry>()

        val mangaStatusDistributionList = statusMap.mapNotNull { (status, color) ->
            val libraryCount = mangaDistinct.count { it.manga.status == status }
            if (status == SManga.UNKNOWN && libraryCount == 0) return@mapNotNull null
            pieEntries.add(PieEntry(libraryCount.toFloat(), activity!!.mapStatus(status)))
            StatusDistributionItem(activity!!.mapStatus(status), libraryCount, color)
        }

        val pieDataSet = PieDataSet(pieEntries, activity!!.getString(MR.strings.manga_status_distribution))
        pieDataSet.colors = mangaStatusDistributionList.map { it.color }
        showMangaStatsStatusChart(pieDataSet)
        binding.mangaStatsStatusRecyclerView.adapter =
            StatsLegendAdapter(mangaStatusDistributionList)
    }

    private fun showMangaStatsStatusChart(pieDataSet: PieDataSet) {
        try {
            val pieData = PieData(pieDataSet)
            pieData.setDrawValues(false)

            binding.mangaStatsStatusPieChart.apply {
                setHoleColor(ContextCompat.getColor(context, AR.color.transparent))
                setDrawEntryLabels(false)
                setTouchEnabled(false)
                description.isEnabled = false
                legend.isEnabled = false
                data = pieData
                invalidate()
            }
        } catch (e: Exception) {
            Logger.e(e) { "Failed to show chart" }
        }
    }

    private fun handleScoreDistribution() {
        binding.mangaStatsScoreLayout.isVisible = true
        val scoreMap = StatsHelper.SCORE_COLOR_MAP
        val userScoreList = scoresList.groupingBy { it.roundToInt().coerceIn(1..10) }
            .eachCount().toSortedMap()

        val barEntries = scoreMap.map { (score, _) ->
            BarEntry(score.toFloat(), userScoreList[score]?.toFloat() ?: 0f)
        }
        val barDataSet = BarDataSet(barEntries, activity!!.getString(MR.strings.manga_score_distribution))
        barDataSet.colors = scoreMap.values.toList()
        showMangaStatsScoreChart(barDataSet)
    }

    private fun showMangaStatsScoreChart(barDataSet: BarDataSet) {
        val valueFormatter = object : ValueFormatter() {
            override fun getFormattedValue(value: Float) = value.toInt().toString()
        }

        try {
            with(binding.mangaStatsScoreBarChart) {
                val barData = BarData(barDataSet)
                barData.setValueTextColor(activity!!.getResourceColor(R.attr.colorOnBackground))
                barData.setValueFormatter(valueFormatter)
                barData.barWidth = 0.6f
                barData.setValueTextSize(10f)
                axisLeft.isEnabled = false
                axisRight.isEnabled = false

                xAxis.apply {
                    setDrawGridLines(false)
                    position = XAxis.XAxisPosition.BOTTOM
                    setLabelCount(barDataSet.entryCount, false)
                    textColor = activity!!.getResourceColor(R.attr.colorOnBackground)
                }

                apply {
                    setTouchEnabled(false)
                    description.isEnabled = false
                    legend.isEnabled = false
                    data = barData
                    invalidate()
                }
            }
        } catch (e: Exception) {
            Logger.e(e) { "Failed to show chart" }
        }
    }

    class StatusDistributionItem(
        val status: String,
        val amount: Int,
        val color: Int,
    )

    private companion object {
        const val WEEKS_AGO = "weeks_ago"
    }
}
