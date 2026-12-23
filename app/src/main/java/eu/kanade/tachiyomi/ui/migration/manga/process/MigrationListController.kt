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
import androidx.core.animation.doOnEnd
import androidx.core.view.WindowInsetsCompat.Type.systemBars
import androidx.core.view.doOnLayout
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.view.marginBottom
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import co.touchlab.kermit.Logger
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
import eu.kanade.tachiyomi.ui.migration.SearchController
import eu.kanade.tachiyomi.ui.migration.manga.design.PreMigrationController
import eu.kanade.tachiyomi.util.chapter.syncChaptersWithSource
import eu.kanade.tachiyomi.util.lang.toNormalized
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

    override fun createBinding(inflater: LayoutInflater) = MigrationListControllerBinding.inflate(inflater)
    override fun getTitle(): String {
        val total = adapter?.items.orEmpty().size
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

        binding.recycler.adapter = adapter
        binding.recycler.layoutManager = LinearLayoutManager(view.context)
        binding.recycler.setHasFixedSize(true)
        binding.recycler.setOnApplyWindowInsetsListener(null)
        val actionsMargin = binding.actions.marginBottom
        binding.actions.doOnApplyWindowInsetsCompat { actions, insets, _ ->
            val margin = actionsMargin + insets.getInsets(systemBars()).bottom
            actions.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = margin }
            actions.doOnLayout { binding.recycler.updatePadding(bottom = it.height + margin + actionsMargin) }
        }
        binding.filters.isVisible = newMigratingManga.size > 1
        listOf(
            binding.filterAll to null,
            binding.filterReady to MigrationStatus.MANGA_FOUND,
            binding.filterMissing to MigrationStatus.MANGA_NOT_FOUND,
        ).forEach { (chip, status) -> chip.setOnClickListener { adapter?.show(status) } }
        binding.copyButton.setOnClickListener { confirmMigration(copy = true) }
        binding.migrateButton.setOnClickListener { confirmMigration(copy = false) }

        adapter?.setItems(newMigratingManga.map { it.toModal() })
        // The toolbar title was already rendered once (as "0/0") before the adapter had any
        // data - nothing refreshes it afterward unless a per-item search happens to complete
        // and call updateCount(), which "Migrate All" doesn't always trigger. Refresh it now
        // that the real item count is known, so it doesn't stay stuck at "0/0".
        setTitle()
        showProgress()

        if (migrationsJob == null) {
            migrationsJob = launch {
                runMigrations(newMigratingManga)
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
        binding.progress.isInvisible = done == total
        binding.progress.max = total
        binding.progress.setProgressCompat(done, true)
        binding.progressText.text = if (done == total) {
            activity.getString(MR.strings.search_finished)
        } else {
            activity.getString(MR.strings.x_of_y_searched, done, total)
        }
        binding.filterAll.text = activity.getString(MR.strings.all_x, total)
        binding.filterReady.text = activity.getString(MR.strings.ready_x, ready)
        binding.filterMissing.text = activity.getString(MR.strings.not_found_x, missing)
        binding.filterReady.setUsable(ready > 0)
        binding.filterMissing.setUsable(missing > 0)
        if (adapter.filter?.let(adapter::count) == 0) {
            binding.filterAll.isChecked = true
            adapter.show(null)
        }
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
            manga.migrationStatus =
                if (result == null) MigrationStatus.MANGA_NOT_FOUND else MigrationStatus.MANGA_FOUND
            manga.searchResult.initialize(result?.id)
            updateCount()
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
        val validSources = if (sources.size == 1) sources else sources.filter { it.id != manga.source }
        val onProgress = { done: Int -> migrating.progress.value = validSources.size to done }
        onProgress(0)

        suspend fun search(source: CatalogueSource): Match? {
            val found = smartSearchEngine.smartSearch(source, manga.title) ?: return null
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
                updateManga.await(result.toMangaUpdate())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // It only goes without a cover
            }
        }
        return result
    }

    override fun updateCount() {
        viewScope.launchUI {
            if (isControllerVisible) {
                setTitle()
            }
            if (!isBindingInitialized) return@launchUI
            showProgress()
            adapter?.filter?.let { adapter?.show(it) }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cancel()

        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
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

    override fun onMenuItemClick(position: Int, item: MenuItem) {
        when (item.itemId) {
            R.id.action_search_manually -> adapter?.getItem(position)?.let(::searchManually)

            R.id.action_skip -> adapter?.removeManga(position)

            R.id.action_migrate_now -> {
                adapter?.migrateManga(position, false)
                manaulMigrations++
            }

            R.id.action_copy_now -> {
                adapter?.migrateManga(position, true)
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
        fun show(status: Int) {
            migratingManga.manga.migrationStatus = status
            adapter?.getGlobalPositionOf(migratingManga)?.takeIf { it >= 0 }?.let { adapter?.notifyItemChanged(it) }
            updateCount()
        }
        show(MigrationStatus.RUNNUNG)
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
                        updateManga.await(localManga.toMangaUpdate())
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
                migratingManga.manga.searchResult.set(result.id)
                show(MigrationStatus.MANGA_FOUND)
            } else {
                activity?.toast(MR.strings.no_chapters_found_for_migration, Toast.LENGTH_LONG)
                show(previousStatus)
            }
        }
    }

    private fun migrate(batch: List<MigrationProcessItem>, copy: Boolean) {
        launchUI {
            val dialog = showMigrationProgressDialog(batch.size)
            adapter?.performMigrations(batch, copy) { current, total ->
                dialog.setMessage("$current / $total")
            }
            // Let the final count actually render before tearing the dialog down - without this,
            // a single-manga migration (the common case) goes from "0/0" straight to dismissed in
            // the same coroutine step, so the real count is never visible on screen.
            delay(300)
            dialog.dismiss()
            val adapter = adapter ?: return@launchUI
            // More were found in the meantime, or still are being looked for
            if (adapter.items.any { it !in batch && it.manga.migrationStatus != MigrationStatus.MANGA_NOT_FOUND }) {
                batch.forEach(::removeManga)
                adapter.setItems(adapter.items - batch.toSet())
                activity?.toast(activity?.getString(MR.plurals.manga_migrated, batch.size, batch.size))
                updateCount()
            } else {
                navigateOut()
            }
        }
    }

    private fun showMigrationProgressDialog(total: Int): androidx.appcompat.app.AlertDialog {
        return activity!!.materialAlertDialog()
            .setTitle(MR.strings.migrating_progress)
            .setMessage("0 / $total")
            .setCancelable(false)
            .show()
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

        fun create(config: MigrationProcedureConfig): MigrationListController {
            return MigrationListController(
                Bundle().apply {
                    putParcelable(CONFIG_EXTRA, config)
                },
            )
        }
    }
}
