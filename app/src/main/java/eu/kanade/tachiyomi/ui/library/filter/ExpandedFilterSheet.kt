package eu.kanade.tachiyomi.ui.library.filter

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.WindowInsetsCompat.Type.systemBars
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.transition.ChangeBounds
import androidx.transition.TransitionManager
import eu.davidea.flexibleadapter.FlexibleAdapter
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.databinding.ExpandedFilterChipBinding
import eu.kanade.tachiyomi.databinding.ExpandedFilterItemBinding
import eu.kanade.tachiyomi.databinding.ExpandedFilterSheetBinding
import eu.kanade.tachiyomi.util.system.materialAlertDialog
import eu.kanade.tachiyomi.util.system.rootWindowInsetsCompat
import eu.kanade.tachiyomi.util.view.expand
import eu.kanade.tachiyomi.util.view.setPositiveButton
import eu.kanade.tachiyomi.util.view.setTitle
import eu.kanade.tachiyomi.widget.E2EBottomSheetDialog
import eu.kanade.tachiyomi.widget.useDecayFling
import uy.kohesive.injekt.injectLazy
import yokai.i18n.MR
import yokai.util.lang.getString
import android.R as AR

/** Every filter of the library at once. Each has a row of chips, and none selected means it isn't used */
class ExpandedFilterSheet(
    activity: Activity,
    private val filters: List<LibraryFilter>,
    private val trackersFilter: LibraryFilter?,
    private val filterCallback: () -> Unit,
    private val clearFilterCallback: () -> Unit,
) : E2EBottomSheetDialog<ExpandedFilterSheetBinding>(activity) {

    override fun createBinding(inflater: LayoutInflater) = ExpandedFilterSheetBinding.inflate(inflater)

    private val preferences by injectLazy<PreferencesHelper>()

    private val trackingFilter = filters.find { it.headerName == context.getString(MR.strings.tracking) }
    private var trackersGroup: View? = null

    init {
        val statusBar = activity.window.decorView.rootWindowInsetsCompat?.getInsets(systemBars())?.top ?: 0
        sheetBehavior.maxHeight = availableHeight - statusBar

        // Both are about what was read, and only one can be used at a time
        val readProgress = context.getString(MR.strings.read_progress)
        val readFilters = filters.filter { it.headerName in listOf(readProgress, context.getString(MR.strings.unread)) }
        filters.forEach { filter ->
            when (filter) {
                readFilters.firstOrNull() -> addGroup(readProgress, readFilters)
                !in readFilters -> addGroup(filter.headerName, listOf(filter))
            }
            if (filter === trackingFilter && trackersFilter != null) {
                trackersGroup = addGroup(trackersFilter.headerName, listOf(trackersFilter))
            }
        }
        trackersGroup?.isVisible = isTrackingUsed
        updateClearButton()

        binding.reorderFiltersButton.setOnClickListener { openReorderSheet() }
    }

    private val isTrackingUsed get() = (trackingFilter?.activeFilter ?: 0) > 0

    /** Adds the options of [filters], of which only one can be selected */
    private fun addGroup(title: String, filters: List<LibraryFilter>): View {
        val group = ExpandedFilterItemBinding.inflate(layoutInflater, binding.filterGroups, false)
        group.filterTitle.text = title
        filters.forEach { filter ->
            filter.filters.forEachIndexed { index, name ->
                val state = index + 1
                val chip = ExpandedFilterChipBinding.inflate(layoutInflater, group.filterChips, false).root
                chip.id = View.generateViewId()
                chip.text = name
                chip.isChecked = filter.activeFilter == state
                group.filterChips.addView(chip)
                chip.setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        filter.activeFilter = state
                    } else if (filter.activeFilter == state) {
                        filter.activeFilter = FilterBottomSheet.STATE_IGNORE
                    }
                    if (filter === trackingFilter) updateTrackersGroup()
                    updateClearButton()
                }
            }
        }
        binding.filterGroups.addView(group.root)
        return group.root
    }

    private fun updateTrackersGroup() {
        val group = trackersGroup?.takeIf { it.isVisible != isTrackingUsed } ?: return
        TransitionManager.beginDelayedTransition(
            binding.root.parent.parent as ViewGroup,
            ChangeBounds().setDuration(200L),
        )
        group.isVisible = isTrackingUsed
    }

    private fun updateClearButton() {
        val hasFilters = filters.any { it.activeFilter > 0 }
        binding.clearFiltersButton.isEnabled = hasFilters
        binding.clearFiltersButton.alpha = if (hasFilters) 1f else 0.5f
    }

    private fun openReorderSheet() {
        val recycler = RecyclerView(context).useDecayFling()
        val filterOrder = preferences.filterOrder().get().toMutableList()
        FilterBottomSheet.Filters.entries.forEach {
            if (it.value !in filterOrder) {
                filterOrder.add(it.value)
            }
        }
        val adapter = FlexibleAdapter(
            filterOrder.mapNotNull { char ->
                FilterBottomSheet.Filters.filterOf(char)?.let { ManageFilterItem(char) }
            },
            this,
            true,
        )
        recycler.layoutManager = LinearLayoutManager(context)
        recycler.adapter = adapter
        adapter.isHandleDragEnabled = true
        adapter.isLongPressDragEnabled = true
        context.materialAlertDialog()
            .setTitle(MR.strings.reorder_filters)
            .setView(recycler)
            .setNegativeButton(AR.string.cancel, null)
            .setPositiveButton(MR.strings.reorder) { _, _ ->
                val order = adapter.currentItems.map { it.char }.joinToString("")
                preferences.filterOrder().set(order)
                recycler.adapter = null
            }.show()
        dismiss()
    }

    override fun onStart() {
        super.onStart()
        sheetBehavior.skipCollapsed = true
        sheetBehavior.expand()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.clearFiltersButton.setOnClickListener {
            clearFilterCallback()
            dismiss()
        }
        binding.closeButton.setOnClickListener {
            dismiss()
        }
        binding.applyButton.setOnClickListener {
            applyFilters()
            dismiss()
        }
    }

    private fun applyFilters() {
        (filters + listOfNotNull(trackersFilter.takeIf { isTrackingUsed })).forEach {
            it.tagGroup.reset()
            it.tagGroup.state = it.activeFilter - 1
        }
        filterCallback()
    }
}
