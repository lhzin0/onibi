package eu.kanade.tachiyomi.ui.migration.manga.design

import android.os.Bundle
import eu.davidea.flexibleadapter.FlexibleAdapter
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.SourceManager
import eu.kanade.tachiyomi.util.system.getParcelableArrayListCompat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy

class MigrationSourceAdapter(
    items: List<MigrationSourceItem>,
    private val controller: PreMigrationController,
) : FlexibleAdapter<MigrationSourceItem>(
    items,
    controller,
    true,
) {

    val extensionManager: ExtensionManager = Injekt.get()
    val enabledLanguages = Injekt.get<PreferencesHelper>().enabledLanguages().get()

    init {
        // Without it a source stays where it was as the list is sorted
        setNotifyMoveOfFilteredItems(true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putParcelableArrayList(
            SELECTED_SOURCES_KEY,
            ArrayList(
                currentItems.map {
                    it.asParcelable()
                },
            ),
        )
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        val sourceManager: SourceManager by injectLazy()
        savedInstanceState.getParcelableArrayListCompat(
            SELECTED_SOURCES_KEY,
            MigrationSourceItem.ParcelableSI::class.java,
        )?.let {
            updateDataSet(it.map { MigrationSourceItem.fromParcelable(sourceManager, it) })
        }

        super.onRestoreInstanceState(savedInstanceState)
    }

    /** Keeps the sources in use before the others, which also numbers them again */
    fun sortByUse() {
        updateDataSet(currentItems.sortedByDescending { it.sourceEnabled }, true)
        notifyItemRangeChanged(0, itemCount)
        controller.showSourceCount()
    }

    companion object {
        private const val SELECTED_SOURCES_KEY = "selected_sources"
    }
}
