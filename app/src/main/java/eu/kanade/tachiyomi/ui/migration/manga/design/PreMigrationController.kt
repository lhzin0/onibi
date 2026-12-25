package eu.kanade.tachiyomi.ui.migration.manga.design

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.view.WindowInsetsCompat.Type.systemBars
import androidx.core.view.doOnLayout
import androidx.core.view.marginBottom
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import com.bluelinelabs.conductor.Router
import eu.davidea.flexibleadapter.FlexibleAdapter
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.databinding.PreMigrationControllerBinding
import eu.kanade.tachiyomi.source.SourceManager
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.base.SmallToolbarInterface
import eu.kanade.tachiyomi.ui.base.controller.BaseLegacyController
import eu.kanade.tachiyomi.ui.migration.MigrationFlags
import eu.kanade.tachiyomi.ui.migration.manga.process.MigrationListController
import eu.kanade.tachiyomi.ui.migration.manga.process.MigrationProcedureConfig
import eu.kanade.tachiyomi.util.view.doOnApplyWindowInsetsCompat
import eu.kanade.tachiyomi.util.view.liftAppbarWith
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import uy.kohesive.injekt.injectLazy
import yokai.i18n.MR
import yokai.util.lang.getString

class PreMigrationController(bundle: Bundle? = null) :
    BaseLegacyController<PreMigrationControllerBinding>(bundle),
    FlexibleAdapter.OnItemClickListener,
    SmallToolbarInterface {
    private val sourceManager: SourceManager by injectLazy()
    private val prefs: PreferencesHelper by injectLazy()

    private var adapter: MigrationSourceAdapter? = null

    private val config: LongArray = args.getLongArray(MANGA_IDS_EXTRA) ?: LongArray(0)

    private var dialog: MigrationBottomSheetDialog? = null
    private var extraSearchParam: String? = null

    override fun getTitle() = view?.context?.getString(MR.strings.select_sources)

    override fun createBinding(inflater: LayoutInflater) = PreMigrationControllerBinding.inflate(inflater)
    override fun onViewCreated(view: View) {
        super.onViewCreated(view)
        liftAppbarWith(binding.recycler)
        blockTouchesBehind(view)

        val ourAdapter = adapter ?: MigrationSourceAdapter(
            getEnabledSources().map { MigrationSourceItem(it, isEnabled(it.id.toString())) },
            this,
        )
        adapter = ourAdapter
        binding.recycler.layoutManager = LinearLayoutManager(view.context)
        binding.recycler.setHasFixedSize(true)
        binding.recycler.adapter = ourAdapter
        ourAdapter.itemTouchHelperCallback = null // Reset adapter touch adapter to fix drag after rotation
        ourAdapter.isHandleDragEnabled = true
        dialog = null
        val buttonMargin = binding.searchButton.marginBottom
        binding.searchButton.doOnApplyWindowInsetsCompat { button, insets, _ ->
            val margin = buttonMargin + insets.getInsets(systemBars()).bottom
            button.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = margin }
            button.doOnLayout { binding.recycler.updatePadding(bottom = it.height + margin + buttonMargin) }
        }
        binding.searchButton.setOnClickListener { startMigration() }
        binding.options.setOnClickListener {
            if (dialog?.isShowing == true) return@setOnClickListener
            dialog = MigrationBottomSheetDialog(activity!!, extraSearchParam) {
                extraSearchParam = it
                if (isBindingInitialized) showOptions()
            }
            dialog?.show()
        }
        showOptions()
        showSourceCount()
    }

    private fun showOptions() {
        val flags = MigrationFlags.getEnabledFlags(prefs.migrateFlags().get())
        val names = MigrationFlags.titles.filterIndexed { index, _ -> flags[index] } +
            if (prefs.useSourceWithMost().get()) MR.strings.with_most_chapters else MR.strings.first_of_the_list
        binding.optionsSummary.text = names.joinToString(" • ") { activity?.getString(it).orEmpty() }
    }

    fun showSourceCount() {
        if (!isBindingInitialized) return
        val count = adapter?.currentItems.orEmpty().count { it.sourceEnabled }
        binding.searchButton.text = if (count == 0) {
            activity?.getString(MR.strings.select_sources)
        } else {
            activity?.getString(MR.plurals.search_in_x_sources, count, count)
        }
        binding.searchButton.isEnabled = count > 0
    }

    private fun startMigration() {
        val listOfSources = adapter?.currentItems?.filter {
            it.sourceEnabled
        }?.joinToString("/") { it.source.id.toString() } ?: ""
        prefs.migrationSources().set(listOfSources)

        router.replaceTopController(
            MigrationListController.create(
                MigrationProcedureConfig(
                    config.toList(),
                    extraSearchParams = extraSearchParam,
                ),
            ).withFadeTransaction().tag(MigrationListController.TAG),
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        adapter?.onSaveInstanceState(outState)
    }

    // TODO Still incorrect, why is this called before onViewCreated?
    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        adapter?.onRestoreInstanceState(savedInstanceState)
    }

    override fun onItemClick(view: View, position: Int): Boolean {
        adapter?.getItem(position)?.let {
            it.sourceEnabled = !it.sourceEnabled
        }
        adapter?.sortByUse()
        return false
    }

    /**
     * Returns a list of enabled sources ordered by language and name.
     *
     * @return list containing enabled sources.
     */
    private fun getEnabledSources(): List<HttpSource> {
        val languages = prefs.enabledLanguages().get()
        val sourcesSaved = prefs.migrationSources().get().split("/")
        var sources = sourceManager.getCatalogueSources()
            .filterIsInstance<HttpSource>()
            .filter { it.lang in languages }
            .sortedBy { "(${it.lang}) ${it.name}" }
        sources =
            sources.filter { isEnabled(it.id.toString()) }.sortedBy {
                sourcesSaved.indexOf(
                    it.id
                        .toString(),
                )
            } +
            sources.filterNot { isEnabled(it.id.toString()) }

        return sources
    }

    fun isEnabled(id: String): Boolean {
        val sourcesSaved = prefs.migrationSources().get()
        val hiddenCatalogues = prefs.hiddenSources().get()
        return if (sourcesSaved.isEmpty()) {
            id !in hiddenCatalogues
        } else {
            sourcesSaved.split("/").contains(id)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.pre_migration, menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_select_all, R.id.action_select_none -> {
                adapter?.currentItems?.forEach {
                    it.sourceEnabled = item.itemId == R.id.action_select_all
                }
                adapter?.sortByUse()
            }

            R.id.action_match_enabled, R.id.action_match_pinned -> {
                val enabledSources = if (item.itemId == R.id.action_match_enabled) {
                    prefs.hiddenSources().get().mapNotNull { it.toLongOrNull() }
                } else {
                    prefs.pinnedCatalogues().get().mapNotNull { it.toLongOrNull() }
                }
                val items = adapter?.currentItems?.toList() ?: return true
                items.forEach {
                    it.sourceEnabled = if (item.itemId == R.id.action_match_enabled) {
                        it.source.id !in enabledSources
                    } else {
                        it.source.id in enabledSources
                    }
                }
                adapter?.updateDataSet(items.sortedBy { it.source.name })
                adapter?.sortByUse()
            }

            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    companion object {
        private const val MANGA_IDS_EXTRA = "manga_ids"

        fun navigateToMigration(skipPre: Boolean, router: Router, mangaIds: List<Long>) {
            router.pushController(
                if (skipPre) {
                    MigrationListController.create(
                        MigrationProcedureConfig(mangaIds, null),
                    )
                } else {
                    create(mangaIds)
                }.withFadeTransaction().tag(if (skipPre) MigrationListController.TAG else null),
            )
        }

        fun create(mangaIds: List<Long>): PreMigrationController {
            return PreMigrationController(
                Bundle().apply {
                    putLongArray(MANGA_IDS_EXTRA, mangaIds.toLongArray())
                },
            )
        }
    }
}
