package eu.kanade.tachiyomi.ui.migration.manga.process

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.BackEventCompat
import androidx.appcompat.app.AlertDialog
import androidx.core.animation.doOnEnd
import androidx.core.view.WindowInsetsCompat.Type.systemBars
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.marginBottom
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import co.touchlab.kermit.Logger
import com.google.android.material.tabs.TabLayout
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.library.forEachAtOnce
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.databinding.MigrationListControllerBinding
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.smartsearch.SmartSearchEngine
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceManager
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.base.SmallToolbarInterface
import eu.kanade.tachiyomi.ui.base.controller.BaseLegacyController
import eu.kanade.tachiyomi.ui.base.controller.FadeChangeHandler
import eu.kanade.tachiyomi.ui.main.BottomNavBarInterface
import eu.kanade.tachiyomi.ui.manga.MangaDetailsController
import eu.kanade.tachiyomi.ui.manga.MangaDetailsDivider
import eu.kanade.tachiyomi.ui.migration.SearchController
import eu.kanade.tachiyomi.ui.migration.manga.design.PreMigrationController
import eu.kanade.tachiyomi.util.chapter.syncChaptersWithSource
import eu.kanade.tachiyomi.util.lang.toNormalized
import eu.kanade.tachiyomi.util.manga.otherNames
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getParcelableCompat
import eu.kanade.tachiyomi.util.system.launchUI
import eu.kanade.tachiyomi.util.system.materialAlertDialog
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.system.withIOContext
import eu.kanade.tachiyomi.util.view.activityBinding
import eu.kanade.tachiyomi.util.view.doOnApplyWindowInsetsCompat
import eu.kanade.tachiyomi.util.view.isControllerVisible
import eu.kanade.tachiyomi.util.view.liftAppbarWith
import eu.kanade.tachiyomi.util.view.setPositiveButton
import eu.kanade.tachiyomi.util.view.setTextColorAlpha
import eu.kanade.tachiyomi.util.view.setTitle
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import eu.kanade.tachiyomi.widget.useFloatingSelectionColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uy.kohesive.injekt.injectLazy
import yokai.domain.libraryUpdateError.LibraryUpdateErrorRepository
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorKind
import yokai.domain.libraryUpdateError.model.LibraryUpdateFailure
import yokai.domain.manga.interactor.GetManga
import yokai.domain.manga.interactor.UpdateManga
import yokai.i18n.MR
import yokai.util.lang.getString
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext
import android.R as AR

class MigrationListController(bundle: Bundle? = null) :
    BaseLegacyController<MigrationListControllerBinding>(bundle),
    MigrationProcessAdapter.MigrationProcessInterface,
    BottomNavBarInterface,
    SmallToolbarInterface,
    CoroutineScope {

    private var adapter: MigrationProcessAdapter? = null

    override val coroutineContext: CoroutineContext = Job() + Dispatchers.Default

    val config = args.getParcelableCompat(CONFIG_EXTRA, MigrationProcedureConfig::class.java)

    private val getManga: GetManga by injectLazy()
    private val libraryUpdateErrorRepository: LibraryUpdateErrorRepository by injectLazy()
    private val updateManga: UpdateManga by injectLazy()

    private val preferences: PreferencesHelper by injectLazy()
    private val sourceManager: SourceManager by injectLazy()

    private val smartSearchEngine = SmartSearchEngine(coroutineContext, config?.extraSearchParams)

    var migrationsJob: Job? = null
        private set
    private var migratingManga: MutableList<MigratingManga>? = null
    private var selectedItem: MigrationProcessItem? = null
    private var manaulMigrations = 0

    /** Null when nothing is being migrated, which goes on while the screen rotates */
    private var migrationProgress: String? = null
    private var progressDialog: AlertDialog? = null

    /** What was already searched when the system closed the app, by the id of the title */
    private var foundBefore = emptyMap<Long, Long?>()

    override fun createBinding(inflater: LayoutInflater) = MigrationListControllerBinding.inflate(inflater)
    override fun getTitle(): String {
        val total = adapter?.items?.size?.takeIf { it > 0 } ?: config?.mangaIds.orEmpty().size
        return activity?.getString(MR.plurals.migrate_n_titles, total, total).orEmpty()
    }

    override fun onViewCreated(view: View) {
        super.onViewCreated(view)
        liftAppbarWith(binding.recycler)
        val toolbarTextView = activityBinding?.toolbar?.toolbarTitle
        toolbarTextView?.setTextColorAlpha(255)
        val config = this.config ?: return

        val newMigratingManga = migratingManga ?: run {
            val new = config.mangaIds.map {
                MigratingManga(sourceManager, it, coroutineContext)
            }
            migratingManga = new.toMutableList()
            new
        }

        adapter = MigrationProcessAdapter(this)
        if (migrationProgress != null) showMigrationProgressDialog()
        blockTouchesBehind(view)

        binding.recycler.adapter = adapter
        binding.recycler.layoutManager = LinearLayoutManager(view.context)
        binding.recycler.setHasFixedSize(true)
        (binding.recycler.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.recycler.setOnApplyWindowInsetsListener(null)
        val actionsMargin = binding.actions.marginBottom
        binding.actions.doOnApplyWindowInsetsCompat { actions, insets, _ ->
            val margin = actionsMargin + insets.getInsets(systemBars()).bottom
            actions.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = margin }
            actions.doOnLayout { binding.recycler.updatePadding(bottom = it.height + margin + actionsMargin) }
        }
        binding.recycler.addItemDecoration(MangaDetailsDivider(view.context, 20.dpToPx))
        binding.filters.isVisible = newMigratingManga.size > 1
        binding.filters.useFloatingSelectionColors()
        FILTERS.forEach { _ -> binding.filters.addTab(binding.filters.newTab()) }
        binding.filters.addOnTabSelectedListener(
            object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: TabLayout.Tab) {
                    adapter?.show(FILTERS[tab.position])
                }

                override fun onTabUnselected(tab: TabLayout.Tab) = Unit

                override fun onTabReselected(tab: TabLayout.Tab) = Unit
            },
        )
        binding.copyButton.setOnClickListener { confirmMigration(copy = true) }
        binding.migrateButton.setOnClickListener { confirmMigration(copy = false) }

        viewScope.launchUI {
            withIOContext {
                newMigratingManga.forEach { it.load() }
                foundBefore.forEach { (mangaId, targetId) ->
                    newMigratingManga.find { it.mangaId == mangaId && !it.searchResult.initialized }
                        ?.setTarget(targetId)
                }
                foundBefore = emptyMap()
            }
            adapter?.setItems(newMigratingManga.filter { it.current != null }.map { it.toModal() })
            setTitle()
            showProgress()

            if (migrationsJob == null) {
                migrationsJob = this@MigrationListController.launch {
                    runMigrations(newMigratingManga)
                }
            }
        }
    }

    private fun showProgress() {
        val activity = activity ?: return
        val adapter = adapter ?: return
        val total = adapter.items.size
        val ready = adapter.count(MigrationStatus.MANGA_FOUND)
        val missing = adapter.count(MigrationStatus.MANGA_NOT_FOUND)
        val done = ready + missing
        binding.header.isVisible = true
        binding.progressRow.isVisible = done < total
        binding.progress.max = total
        binding.progress.setProgressCompat(done, true)
        binding.progressText.text = activity.getString(MR.strings.x_of_y_searched, done, total)
        listOf(MR.strings.all_x to total, MR.strings.ready_x to ready, MR.strings.not_found_x to missing)
            .forEachIndexed { index, (text, count) ->
                val tab = binding.filters.getTabAt(index) ?: return@forEachIndexed
                tab.text = activity.getString(text, count)
                tab.view.setUsable(count > 0)
            }
        if (adapter.filter?.let(adapter::count) == 0) binding.filters.selectTab(binding.filters.getTabAt(0))
        binding.migrateButton.text = if (ready == 0) {
            activity.getString(MR.strings.migrate)
        } else {
            activity.getString(MR.plurals.migrate_n_ready, ready, ready)
        }
        binding.copyButton.setUsable(ready > 0)
        binding.migrateButton.isEnabled = ready > 0
    }

    private fun View.setUsable(isUsable: Boolean) {
        isEnabled = isUsable
        alpha = if (isUsable) 1f else 0.5f
    }

    private fun migrationSources() = preferences.migrationSources().get().split("/")
        .mapNotNull { id -> id.toLongOrNull()?.let(sourceManager::get) as? CatalogueSource }

    private suspend fun runMigrations(mangas: List<MigratingManga>) {
        val sources = migrationSources()
        val searches = SourceSearches<CatalogueSource>()
        val queue = ConcurrentLinkedQueue(mangas)
        forEachAtOnce(limit = TITLES_AT_ONCE, isOneAtATime = { false }, next = queue::poll) { manga ->
            if (manga.searchResult.initialized || !manga.migrationScope.isActive) return@forEachAtOnce
            val result = try {
                manga.migrationScope.async { findMatch(manga, sources, searches) }.await()
            } catch (e: CancellationException) {
                // Only this title was taken out of the list, unless everything was stopped
                currentCoroutineContext().ensureActive()
                return@forEachAtOnce
            } catch (e: Exception) {
                Logger.e(e) { "Failed looking for a title to migrate to" }
                null
            }
            val mangaObj = manga.manga()
            if (result == null && mangaObj != null && sources.isNotEmpty()) {
                libraryUpdateErrorRepository.insertErrors(
                    mapOf(mangaObj to LibraryUpdateFailure(LibraryUpdateErrorKind.NO_MATCH, null)),
                )
            }
            manga.setTarget(result?.id)
            show(manga)
        }
    }

    private class Match(val source: CatalogueSource, val manga: SManga, val chapters: List<SChapter>)

    /** The title in one of the other [sources], along with its chapters */
    private suspend fun findMatch(
        migrating: MigratingManga,
        sources: List<CatalogueSource>,
        searches: SourceSearches<CatalogueSource>,
    ): Manga? {
        val manga = migrating.manga() ?: return null
        val otherNames = manga.otherNames()
        val validSources = if (sources.size == 1) sources else sources.filter { it.id != manga.source }
        val onProgress = { done: Int -> migrating.progress.value = validSources.size to done }
        onProgress(0)

        suspend fun search(source: CatalogueSource): Match? {
            val found = smartSearchEngine.smartSearch(source, manga.title, otherNames) ?: return null
            if (found.url == manga.url && source.id == manga.source) return null
            val chapters = source.getMangaUpdate(
                manga = found,
                chapters = emptyList(),
                fetchDetails = false,
                fetchChapters = true,
            ).chapters
            return Match(source, found, chapters).takeIf { chapters.isNotEmpty() }
        }

        val match = if (preferences.useSourceWithMost().get()) {
            searches.all(validSources, onProgress, ::search).maxByOrNull { it.chapters.size }
        } else {
            searches.first(validSources, onProgress, ::search)
        } ?: return null

        val result = smartSearchEngine.networkToLocalManga(match.manga, match.source.id)
        withIOContext { syncChaptersWithSource(match.chapters, result, match.source) }
        if (result.thumbnail_url == null) {
            try {
                val details = match.source.getMangaUpdate(
                    manga = result,
                    chapters = emptyList(),
                    fetchDetails = true,
                    fetchChapters = false,
                ).manga
                result.copyFrom(details)
                updateManga.await(result.toDetailsUpdate())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // It only goes without a cover
            }
        }
        return result
    }

    private fun show(manga: MigratingManga) {
        viewScope.launchUI {
            adapter?.let { adapter -> adapter.items.find { it.manga === manga }?.let(adapter::update) }
            updateCount()
        }
    }

    override fun updateCount() {
        viewScope.launchUI {
            if (isControllerVisible) {
                setTitle()
            }
            if (!isBindingInitialized) return@launchUI
            showProgress()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cancel()

        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val searched = migratingManga.orEmpty().filter { it.searchResult.initialized }
        outState.putLongArray(SEARCHED_IDS, searched.map { it.mangaId }.toLongArray())
        outState.putLongArray(FOUND_IDS, searched.map { it.target?.manga?.id ?: NOTHING_FOUND }.toLongArray())
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        val searched = savedInstanceState.getLongArray(SEARCHED_IDS) ?: return
        val found = savedInstanceState.getLongArray(FOUND_IDS) ?: return
        foundBefore = searched.zip(found).associate { (mangaId, id) -> mangaId to id.takeIf { it != NOTHING_FOUND } }
    }

    override fun removeManga(item: MigrationProcessItem) {
        val ids = config?.mangaIds?.toMutableList() ?: return
        val index = ids.indexOf(item.manga.mangaId)
        if (index > -1) {
            ids.removeAt(index)
            config.mangaIds = ids
            val index2 = migratingManga?.indexOf(item.manga) ?: return
            if (index2 > -1) migratingManga?.removeAt(index2)
        }
    }

    override fun noMigration() {
        launchUI {
            if (activity != null) {
                activity!!.toast(
                    activity!!.getString(
                        MR.plurals.manga_migrated,
                        manaulMigrations,
                        manaulMigrations,
                    ),
                )
            }
            router.popCurrentController()
        }
    }

    override fun onMenuItemClick(item: MigrationProcessItem, menuItem: MenuItem) {
        when (menuItem.itemId) {
            R.id.action_search_manually -> searchManually(item)

            R.id.action_skip -> adapter?.removeManga(item)

            R.id.action_migrate_now -> {
                adapter?.migrateManga(item, false)
                manaulMigrations++
            }

            R.id.action_copy_now -> {
                adapter?.migrateManga(item, true)
                manaulMigrations++
            }
        }
    }

    override fun searchManually(item: MigrationProcessItem) {
        launchUI {
            val manga = item.manga.manga() ?: return@launchUI
            selectedItem = item
            // Keep the manga's own source in the list: if the migration match is broken
            // (e.g. wrong entry, dead link), the user can search it again against the
            // original source to refresh it in place, instead of having to migrate away
            // to another source and back.
            manga.title = manga.title.toNormalized()
            val searchController = SearchController(manga, migrationSources())
            searchController.targetController = this@MigrationListController
            router.pushController(searchController.withFadeTransaction())
        }
    }

    fun useMangaForMigration(manga: Manga, source: Source) {
        val migratingManga = selectedItem ?: return
        val previousStatus = migratingManga.manga.migrationStatus
        migratingManga.manga.migrationStatus = MigrationStatus.RUNNUNG
        show(migratingManga.manga)
        launchUI {
            val result = CoroutineScope(migratingManga.manga.migrationJob).async {
                val localManga = smartSearchEngine.networkToLocalManga(manga, source.id)
                try {
                    val update = source.getMangaUpdate(
                        manga = localManga,
                        chapters = emptyList(),
                        fetchDetails = true,
                        fetchChapters = true,
                    )
                    try {
                        localManga.copyFrom(update.manga)
                        updateManga.await(localManga.toDetailsUpdate())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Details sync is non-fatal; chapters may still migrate.
                    }
                    withIOContext { syncChaptersWithSource(update.chapters, localManga, source) }
                    localManga
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@async null
                }
            }.await()

            if (result != null) {
                migratingManga.manga.setTarget(result.id)
            } else {
                activity?.toast(MR.strings.no_chapters_found_for_migration, Toast.LENGTH_LONG)
                migratingManga.manga.migrationStatus = previousStatus
            }
            show(migratingManga.manga)
        }
    }

    private fun migrate(batch: List<MigrationProcessItem>, copy: Boolean) {
        launchUI {
            migrationProgress = "0 / ${batch.size}"
            showMigrationProgressDialog()
            val migrated = adapter?.performMigrations(batch, copy) { current, total ->
                migrationProgress = "$current / $total"
                progressDialog?.setMessage(migrationProgress)
            }.orEmpty()
            // Let the final count actually render before tearing the dialog down - without this,
            // a single-manga migration (the common case) goes from "0/0" straight to dismissed in
            // the same coroutine step, so the real count is never visible on screen.
            delay(300)
            migrationProgress = null
            progressDialog?.dismiss()
            progressDialog = null
            val adapter = adapter ?: return@launchUI
            val failed = batch.size - migrated.size
            // Some failed, more were found in the meantime, or still are being looked for
            if (adapter.items.any { it !in migrated && it.manga.migrationStatus != MigrationStatus.MANGA_NOT_FOUND }) {
                migrated.forEach(::removeManga)
                adapter.setItems(adapter.items - migrated.toSet())
                val messages = listOfNotNull(
                    activity?.getString(MR.plurals.manga_migrated, migrated.size, migrated.size).takeIf { migrated.isNotEmpty() },
                    activity?.getString(MR.plurals.manga_not_migrated, failed, failed).takeIf { failed > 0 },
                )
                activity?.toast(messages.joinToString("\n"), Toast.LENGTH_LONG)
                updateCount()
            } else {
                navigateOut()
            }
        }
    }

    private fun showMigrationProgressDialog() {
        progressDialog = activity?.materialAlertDialog()
            ?.setTitle(MR.strings.migrating_progress)
            ?.setMessage(migrationProgress)
            ?.setCancelable(false)
            ?.show()
    }

    override fun onDestroyView(view: View) {
        progressDialog?.dismiss()
        progressDialog = null
        super.onDestroyView(view)
    }

    private fun navigateOut() {
        if (migratingManga?.size == 1) {
            launchUI {
                val hasDetails = router.backstack.any { it.controller is MangaDetailsController }
                if (hasDetails) {
                    val manga = migratingManga?.firstOrNull()?.searchResult?.get()?.let { getManga.awaitById(it) }
                    if (manga != null) {
                        val newStack = router.backstack.filter {
                            it.controller !is MangaDetailsController &&
                                it.controller !is MigrationListController &&
                                it.controller !is PreMigrationController
                        } + MangaDetailsController(manga).withFadeTransaction()
                        router.setBackstack(newStack, FadeChangeHandler())
                        return@launchUI
                    }
                }
                router.popCurrentController()
            }
        } else {
            router.popCurrentController()
        }
    }

    override fun handleBack(): Boolean {
        view?.let { view ->
            if (view.x != 0f || view.alpha != 1f) {
                val animatorSet = AnimatorSet()
                animatorSet.play(ObjectAnimator.ofFloat(view, View.ALPHA, view.alpha, 1f))
                val tA = ObjectAnimator.ofFloat(view, View.TRANSLATION_X, view.translationX, 0f)
                tA.addUpdateListener {
                    activityBinding?.backShadow?.let { backShadow ->
                        backShadow.x = view.x - backShadow.width
                    }
                }
                animatorSet.duration = 150
                animatorSet.doOnEnd {
                    activityBinding?.backShadow?.alpha = 0.25f
                    activityBinding?.backShadow?.isVisible = false
                }
                animatorSet.play(tA)
                animatorSet.start()
            }
        }
        activity?.materialAlertDialog()
            ?.setTitle(MR.strings.stop_migrating)
            ?.setPositiveButton(MR.strings.stop) { _, _ ->
                router.popCurrentController()
                migrationsJob?.cancel()
            }
            ?.setNegativeButton(AR.string.cancel, null)?.show()
        return true
    }

    private fun confirmMigration(copy: Boolean) {
        val adapter = adapter ?: return
        val ready = adapter.readyItems()
        showCopyMigrateDialog(copy, ready, adapter.count(MigrationStatus.MANGA_NOT_FOUND))
    }

    private fun showCopyMigrateDialog(copy: Boolean, batch: List<MigrationProcessItem>, mangaSkipped: Int) {
        val activity = activity ?: return
        val confirmRes = if (copy) MR.plurals.copy_manga else MR.plurals.migrate_manga
        val skipping by lazy { activity.getString(MR.strings.skipping_, mangaSkipped) }
        val additionalString = if (mangaSkipped > 0) " $skipping" else ""
        val confirmString = activity.getString(
            confirmRes,
            batch.size,
            batch.size,
            additionalString,
        )
        activity.materialAlertDialog()
            .setMessage(confirmString)
            .setPositiveButton(if (copy) MR.strings.copy_value else MR.strings.migrate) { _, _ ->
                migrate(batch, copy)
            }
            .setNegativeButton(AR.string.cancel, null)
            .show()
    }

    override fun canChangeTabs(block: () -> Unit): Boolean {
        if (migrationsJob?.isCancelled == false) {
            activity?.materialAlertDialog()
                ?.setTitle(MR.strings.stop_migrating)
                ?.setPositiveButton(MR.strings.stop) { _, _ ->
                    block()
                    migrationsJob?.cancel()
                }
                ?.setNegativeButton(AR.string.cancel, null)
                ?.show()
            return false
        }
        return true
    }

    override fun handleOnBackProgressed(backEvent: BackEventCompat) {
        super.handleOnBackProgressed(backEvent)
        if (router.backstackSize > 1 && isControllerVisible) {
            router.backstack[router.backstackSize - 2].controller.view?.let { view2 ->
                view2.alpha = 0f
                view2.x = 0f
            }
        }
    }

    companion object {
        const val CONFIG_EXTRA = "config_extra"
        const val TAG = "migration_list"
        private const val TITLES_AT_ONCE = 5

        /** Status of the titles shown in each tab, or null for all of them */
        private val FILTERS = listOf(null, MigrationStatus.MANGA_FOUND, MigrationStatus.MANGA_NOT_FOUND)
        private const val SEARCHED_IDS = "searched_ids"
        private const val FOUND_IDS = "found_ids"
        private const val NOTHING_FOUND = -1L

        fun create(config: MigrationProcedureConfig): MigrationListController {
            return MigrationListController(
                Bundle().apply {
                    putParcelable(CONFIG_EXTRA, config)
                },
            )
        }
    }
}
