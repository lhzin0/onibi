package eu.kanade.tachiyomi.ui.manga.chapter

import android.content.DialogInterface.BUTTON_POSITIVE
import android.os.Bundle
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat.Type.systemBars
import com.google.android.material.chip.Chip
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.database.models.bookmarkedFilter
import eu.kanade.tachiyomi.data.database.models.downloadedFilter
import eu.kanade.tachiyomi.data.database.models.hideChapterTitle
import eu.kanade.tachiyomi.data.database.models.readFilter
import eu.kanade.tachiyomi.databinding.ChapterSortBottomSheetBinding
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.ui.manga.MangaDetailsController
import eu.kanade.tachiyomi.util.system.materialAlertDialog
import eu.kanade.tachiyomi.util.system.rootWindowInsetsCompat
import eu.kanade.tachiyomi.util.system.setNegativeStateItems
import eu.kanade.tachiyomi.util.view.expand
import eu.kanade.tachiyomi.util.view.setNeutralButton
import eu.kanade.tachiyomi.util.view.setPositiveButton
import eu.kanade.tachiyomi.util.view.setTitle
import eu.kanade.tachiyomi.widget.E2EBottomSheetDialog
import eu.kanade.tachiyomi.widget.TriStateCheckBox
import eu.kanade.tachiyomi.widget.addChip
import eu.kanade.tachiyomi.widget.addChipGroup
import yokai.i18n.MR
import yokai.util.lang.getString
import android.R as AR

/** How the chapters of a title are sorted and filtered. Every change is applied as it's made */
class ChaptersSortBottomSheet(controller: MangaDetailsController) :
    E2EBottomSheetDialog<ChapterSortBottomSheetBinding>(controller.activity!!) {

    private val presenter = controller.presenter

    private val sortChips = mutableMapOf<Int, Chip>()
    private val filters = mutableListOf<ChapterFilter>()
    private lateinit var hideTitles: Chip

    override fun createBinding(inflater: LayoutInflater) = ChapterSortBottomSheetBinding.inflate(inflater)

    init {
        val statusBar =
            controller.activity!!.window.decorView.rootWindowInsetsCompat?.getInsets(systemBars())?.top ?: 0
        sheetBehavior.maxHeight = availableHeight - statusBar
    }

    override fun onStart() {
        super.onStart()
        sheetBehavior.skipCollapsed = true
        sheetBehavior.expand()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addSortChips()
        val preferences = presenter.preferences
        addFilter(MR.strings.read_progress, MR.strings.unread, MR.strings.read) {
            when (presenter.manga.readFilter(preferences)) {
                Manga.CHAPTER_SHOW_UNREAD -> TriStateCheckBox.State.CHECKED
                Manga.CHAPTER_SHOW_READ -> TriStateCheckBox.State.IGNORE
                else -> TriStateCheckBox.State.UNCHECKED
            }
        }
        addFilter(MR.strings.downloads, MR.strings.downloaded, MR.strings.not_downloaded) {
            when (presenter.manga.downloadedFilter(preferences)) {
                Manga.CHAPTER_SHOW_DOWNLOADED -> TriStateCheckBox.State.CHECKED
                Manga.CHAPTER_SHOW_NOT_DOWNLOADED -> TriStateCheckBox.State.IGNORE
                else -> TriStateCheckBox.State.UNCHECKED
            }
        }
        addFilter(MR.strings.chapter_bookmarks, MR.strings.bookmarked, MR.strings.not_bookmarked) {
            when (presenter.manga.bookmarkedFilter(preferences)) {
                Manga.CHAPTER_SHOW_BOOKMARKED -> TriStateCheckBox.State.CHECKED
                Manga.CHAPTER_SHOW_NOT_BOOKMARKED -> TriStateCheckBox.State.IGNORE
                else -> TriStateCheckBox.State.UNCHECKED
            }
        }
        addDisplayChips()
        update()

        binding.closeButton.setOnClickListener { dismiss() }
        binding.resetButton.setOnClickListener {
            if (!presenter.mangaSortMatchesDefault()) presenter.resetSortingToDefault()
            if (!presenter.mangaFilterMatchesDefault()) presenter.resetFilterToDefault()
            update()
        }
        binding.setAsDefaultButton.setOnClickListener {
            if (!presenter.mangaSortMatchesDefault()) {
                presenter.setGlobalChapterSort(presenter.manga.sorting, presenter.manga.sortDescending)
            }
            if (!presenter.mangaFilterMatchesDefault()) {
                val (unread, downloaded, bookmarked) = filters.map { it.state }
                presenter.setGlobalChapterFilters(unread, downloaded, bookmarked)
            }
            update()
        }
    }

    private fun addSortChips() {
        val group = binding.groups.addChipGroup(context.getString(MR.strings.sort))
        group.isSelectionRequired = true
        listOf(
            Manga.CHAPTER_SORTING_SOURCE to MR.strings.sort_source_order,
            Manga.CHAPTER_SORTING_NUMBER to MR.strings.sort_number,
            Manga.CHAPTER_SORTING_UPLOAD_DATE to MR.strings.sort_upload_date,
        ).forEach { (order, name) ->
            val chip = group.addChip(context.getString(name))
            sortChips[order] = chip
            chip.setOnClickListener {
                val isSelected = presenter.sortingOrder() == order
                presenter.setSortOrder(order, if (isSelected) !presenter.sortDescending() else true)
                update()
            }
        }
    }

    /** The chapters may have what the first chip says, may not have it, or both when none is selected */
    private fun addFilter(
        title: StringResource,
        with: StringResource,
        without: StringResource,
        current: () -> TriStateCheckBox.State,
    ) {
        val group = binding.groups.addChipGroup(context.getString(title))
        val filter = ChapterFilter(
            group.addChip(context.getString(with)),
            group.addChip(context.getString(without)),
            current,
        )
        filters.add(filter)
        listOf(filter.with, filter.without).forEach { chip ->
            chip.setOnClickListener {
                val (unread, downloaded, bookmarked) = filters.map { it.state }
                presenter.setFilters(unread, downloaded, bookmarked)
                update()
            }
        }
    }

    private fun addDisplayChips() {
        val group = binding.groups.addChipGroup(context.getString(MR.strings.display))
        group.isSingleSelection = false
        hideTitles = group.addChip(context.getString(MR.strings.hide_chapter_titles))
        hideTitles.setOnClickListener {
            presenter.hideTitle(hideTitles.isChecked)
            update()
        }
        if (presenter.allChapterScanlators.size > 1) {
            val groups = group.addChip(context.getString(MR.strings.filter_groups))
            groups.isChecked = presenter.excludedScanlators.isNotEmpty()
            groups.setOnClickListener {
                // Selected for as long as there's a filter, which only the dialog changes
                groups.isChecked = !groups.isChecked
                openGroupsDialog { groups.isChecked = it }
            }
        }
    }

    /** Shows what's in use now, as the defaults may have been brought back */
    private fun update() {
        sortChips.forEach { (order, chip) ->
            val isCurrent = presenter.sortingOrder() == order
            // The group turns the previous one off
            if (isCurrent) chip.isChecked = true
            chip.isChipIconVisible = isCurrent
            var direction: String? = null
            if (isCurrent) {
                val isDescending = presenter.sortDescending()
                chip.setChipIconResource(
                    if (isDescending) R.drawable.ic_arrow_downward_24dp else R.drawable.ic_arrow_upward_24dp,
                )
                direction = context.getString(if (isDescending) MR.strings.descending else MR.strings.ascending)
            }
            ViewCompat.setStateDescription(chip, direction)
        }
        filters.forEach { it.update() }
        hideTitles.isChecked = presenter.manga.hideChapterTitle(presenter.preferences)

        val isDefault = presenter.mangaSortMatchesDefault() && presenter.mangaFilterMatchesDefault()
        listOf(binding.resetButton, binding.setAsDefaultButton).forEach {
            it.isEnabled = !isDefault
            it.alpha = if (isDefault) 0.5f else 1f
        }
    }

    private fun openGroupsDialog(onFiltered: (Boolean) -> Unit) {
        val scanlators = presenter.allChapterScanlators.toList()
        val filteredScanlators =
            presenter.excludedScanlators
                .filter { it in scanlators }
                .toMutableSet()
        val preselected = scanlators.map { it in filteredScanlators }.toBooleanArray()
        var alertDialog: AlertDialog? = null
        context.materialAlertDialog()
            .setNegativeStateItems(scanlators, preselected) { _, pos, checked ->
                if (checked) {
                    filteredScanlators.add(scanlators[pos])
                } else {
                    filteredScanlators.remove(scanlators[pos])
                }
                alertDialog?.getButton(BUTTON_POSITIVE)?.isEnabled =
                    scanlators.size != filteredScanlators.size
            }
            .setTitle(MR.strings.filter_groups)
            .setNegativeButton(AR.string.cancel, null)
            .setPositiveButton(MR.strings.filter) { _, _ ->
                presenter.setScanlatorFilter(filteredScanlators)
                onFiltered(filteredScanlators.isNotEmpty())
            }
            .setNeutralButton(MR.strings.reset) { _, _ ->
                presenter.setScanlatorFilter(emptySet())
                onFiltered(false)
            }
            .show().apply {
                alertDialog = this
                setOnCancelListener { alertDialog = null }
                setOnDismissListener { alertDialog = null }
            }
    }

    private class ChapterFilter(val with: Chip, val without: Chip, private val current: () -> TriStateCheckBox.State) {
        val state
            get() = when {
                with.isChecked -> TriStateCheckBox.State.CHECKED
                without.isChecked -> TriStateCheckBox.State.IGNORE
                else -> TriStateCheckBox.State.UNCHECKED
            }

        fun update() {
            val state = current()
            with.isChecked = state == TriStateCheckBox.State.CHECKED
            without.isChecked = state == TriStateCheckBox.State.IGNORE
        }
    }
}
