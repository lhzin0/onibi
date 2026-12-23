package eu.kanade.tachiyomi.ui.source.browse

import android.app.Activity
import android.view.LayoutInflater
import androidx.core.view.WindowInsetsCompat.Type.systemBars
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import eu.davidea.flexibleadapter.FlexibleAdapter
import eu.davidea.flexibleadapter.items.IFlexible
import eu.kanade.tachiyomi.databinding.SourceFilterSheetBinding
import eu.kanade.tachiyomi.ui.source.filter.SavedSearchesHeaderItem
import eu.kanade.tachiyomi.util.system.rootWindowInsetsCompat
import eu.kanade.tachiyomi.util.view.expand
import eu.kanade.tachiyomi.widget.E2EBottomSheetDialog
import yokai.domain.source.browse.filter.models.SavedSearch

class SourceFilterSheet(
    val activity: Activity,
    searches: () -> List<SavedSearch> = { emptyList() },
    val onSearchClicked: () -> Unit,
    val onResetClicked: () -> Unit,
    val onSaveClicked: () -> Unit,
    val onSavedSearchClicked: (Long) -> Unit,
    val onDeleteSavedSearchClicked: (Long) -> Unit,
    val onSavedSearchesClicked: () -> Unit,
) : E2EBottomSheetDialog<SourceFilterSheetBinding>(activity) {

    /** Set by the controller whenever it applies a filter change, so [dismiss] knows whether a re-search is due. */
    var filterChanged = true

    val adapter: FlexibleAdapter<IFlexible<*>> = FlexibleAdapter<IFlexible<*>>(null)
        .setDisplayHeadersAtStartUp(true)

    override var recyclerView: RecyclerView? = binding.filtersRecycler

    override fun createBinding(inflater: LayoutInflater) = SourceFilterSheetBinding.inflate(inflater)

    private val savedSearchesAdapter = SavedSearchesAdapter(
        searches = searches,
        onSavedSearchClicked = onSavedSearchClicked,
        onDeleteSavedSearchClicked = onDeleteSavedSearchClicked,
    )

    init {
        val statusBar = activity.window.decorView.rootWindowInsetsCompat?.getInsets(systemBars())?.top ?: 0
        sheetBehavior.maxHeight = availableHeight - statusBar

        binding.closeButton.setOnClickListener { dismiss() }
        binding.searchButton.setOnClickListener { dismiss() }
        binding.resetButton.setOnClickListener { onResetClicked() }
        binding.saveButton.setOnClickListener { onSaveClicked() }

        binding.filtersRecycler.layoutManager = LinearLayoutManager(context)
        binding.filtersRecycler.adapter = ConcatAdapter(savedSearchesAdapter, adapter)
        // The default ItemAnimator fades in every newly inserted row. That's unnoticeable for a
        // handful of items (e.g. expanding Sort or a short Genre list), but a group with dozens
        // of nested sub-groups (e.g. Publisher's per-letter groups) inserts them all in one batch,
        // and having that many rows fade in at once reads as the whole sheet flickering. This is a
        // plain filter list, not worth animating at all.
        binding.filtersRecycler.itemAnimator = null
    }

    override fun onStart() {
        super.onStart()
        sheetBehavior.skipCollapsed = true
        sheetBehavior.expand()
    }

    override fun dismiss() = dismiss(triggerSearch = true)

    private fun dismiss(triggerSearch: Boolean) {
        super.dismiss()
        if (triggerSearch && filterChanged) {
            onSearchClicked()
        }
    }

    /** Set once before showing the sheet - a row offering the recent/saved search history is pinned atop [setFilters] while true. */
    private var hasSearchHistory = false

    fun setSavedSearchesVisible(visible: Boolean) {
        hasSearchHistory = visible
    }

    fun setFilters(items: List<IFlexible<*>>) {
        val prefix: List<IFlexible<*>> =
            if (hasSearchHistory) {
                listOf(
                    SavedSearchesHeaderItem {
                        dismiss(triggerSearch = false)
                        onSavedSearchesClicked()
                    },
                )
            } else {
                emptyList()
            }
        adapter.updateDataSet(prefix + items)
    }

    fun scrollToTop() {
        binding.filtersRecycler.scrollToPosition(0)
    }
}
