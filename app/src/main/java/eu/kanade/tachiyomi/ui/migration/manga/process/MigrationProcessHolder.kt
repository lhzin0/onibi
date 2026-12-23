package eu.kanade.tachiyomi.ui.migration.manga.process

import android.view.View
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.appcompat.widget.PopupMenu
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.databinding.MigrationProcessItemBinding
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceManager
import eu.kanade.tachiyomi.ui.base.holder.BaseFlexibleViewHolder
import eu.kanade.tachiyomi.ui.manga.MangaDetailsController
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.view.setCards
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uy.kohesive.injekt.injectLazy
import yokai.domain.chapter.interactor.GetChapter
import yokai.domain.manga.interactor.GetManga
import yokai.domain.manga.models.MangaCover
import yokai.domain.manga.models.cover
import yokai.i18n.MR
import yokai.presentation.theme.YokaiTheme
import yokai.util.lang.getString
import java.text.DecimalFormat
import yokai.presentation.manga.components.MangaCover as MangaCoverComposable

class MigrationProcessHolder(
    private val view: View,
    private val adapter: MigrationProcessAdapter,
) : BaseFlexibleViewHolder(view, adapter) {

    private val getChapter: GetChapter by injectLazy()
    private val getManga: GetManga by injectLazy()

    private val sourceManager: SourceManager by injectLazy()
    private var item: MigrationProcessItem? = null
    private val binding = MigrationProcessItemBinding.bind(view)

    // Each ViewHolder owns its own scope so bind() coroutines can be
    // cancelled when the holder rebinds to a different item or is recycled,
    // instead of accumulating as parked coroutines on the dispatcher.
    private val holderScope = MainScope()
    private var bindJob: Job? = null

    // Covers render through the same Coil-Compose path (yokai.presentation.manga.components.
    // MangaCover) as Library/Browse/Global Search, instead of a manually managed ImageView -
    // see GlobalSearchMangaHolder for why the manual dispose()/CoverViewTarget approach was
    // unreliable here too (rebinds landing on an already-moved-on holder).
    private var fromCover by mutableStateOf(MangaCover(0L, 0L, "", 0L, false))
    private var toCover by mutableStateOf(MangaCover(0L, 0L, "", 0L, false))

    init {
        binding.coverFrom.setContent {
            YokaiTheme {
                // A blank thumbnail_url (initial state / not fetched yet, e.g. while the "to"
                // card is still waiting on a search result) is not "broken" - don't hand it to
                // Coil, or it fails the request and renders the error/broken-image placeholder
                // instead of the neutral loading one.
                MangaCoverComposable(
                    data = fromCover.takeIf { it.url.isNotBlank() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        binding.coverTo.setContent {
            YokaiTheme {
                MangaCoverComposable(
                    data = toCover.takeIf { it.url.isNotBlank() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // We need to post a Runnable to show the popup to make sure that the PopupMenu is
        // correctly positioned. The reason being that the view may change position before the
        // PopupMenu is shown.
        binding.migrationMenu.setOnClickListener { it.post { showPopupMenu(it) } }
        binding.searchManually.setOnClickListener {
            adapter.getItem(flexibleAdapterPosition)?.let(adapter.menuItemListener::searchManually)
        }
        binding.skipManga.setOnClickListener { it.post { adapter.removeManga(flexibleAdapterPosition) } }
        setCards(adapter.showOutline, binding.cardFrom, null)
        setCards(adapter.showOutline, binding.cardTo, null)
    }

    fun bind(item: MigrationProcessItem) {
        this.item = item

        // Cancel any previous bind coroutine for this holder before starting a new one.
        // Without this, every notifyItemChanged() call (which sourceFinished() triggers)
        // would park a new coroutine on searchResult.get()'s mutex, exhausting the
        // dispatcher thread pool and causing the progressive UI slowdown.
        bindJob?.cancel()
        bindJob = holderScope.launch {
            val manga = item.manga.manga()
            val source = item.manga.mangaSource()

            binding.migrationMenu.isInvisible = true
            binding.searchManually.isVisible = false
            binding.skipManga.isVisible = true
            showTarget(isSearching = true)
            binding.title.text = ""
            binding.sources.text = source.name
            showChapters("")
            if (manga != null) {
                withContext(Dispatchers.Main) {
                    fromCover = manga.cover()
                    binding.title.text = manga.title.ifBlank { view.context.getString(MR.strings.unknown) }
                    binding.cardFrom.setOnClickListener { openDetails(manga) }
                }
                val fromChapter = latestChapterOf(manga)

                val progressJob = launch {
                    item.manga.progress.collect { progress ->
                        binding.status.text = if (progress == null) {
                            view.context.getString(MR.strings.waiting_for_its_turn)
                        } else {
                            view.context.getString(MR.strings.searched_x_of_y_sources, progress.second, progress.first)
                        }
                    }
                }

                // searchResult.get() suspends until the search completes.
                // This is safe here because bindJob is cancelled on every rebind,
                // so only one coroutine per holder is ever parked waiting here.
                val searchResult = item.manga.searchResult.get()?.let { getManga.awaitById(it) }
                progressJob.cancel()
                val resultSource = searchResult?.source?.let { sourceManager.get(it) }

                // Guard: if this holder was rebound while we were suspended, bail out.
                if (!isActive || item.manga.mangaId != this@MigrationProcessHolder.item?.manga?.mangaId) {
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    if (item.manga.migrationStatus == MigrationStatus.RUNNUNG) {
                        return@withContext
                    }
                    if (searchResult != null && resultSource != null) {
                        toCover = searchResult.cover()
                        showTarget(isSearching = false, source = resultSource)
                        // The same source in another language only differs in the latter
                        val isSameName = source.name == resultSource.name
                        binding.sources.text = listOf(source, resultSource)
                            .joinToString(" → ") { if (isSameName) it.toString() else it.name }
                        binding.cardTo.setOnClickListener { openDetails(searchResult) }
                        val toChapter = latestChapterOf(searchResult)
                        val (text, color) = when {
                            toChapter < fromChapter -> MR.strings.fewer_chapters to R.attr.colorError
                            toChapter > fromChapter -> MR.strings.more_chapters to R.attr.colorSecondary
                            else -> MR.strings.same_chapters to null
                        }
                        showChapters(
                            view.context.getString(text, fromChapter.asChapter(), toChapter.asChapter()),
                            color,
                        )
                        // It may only be a similar one
                        if (!searchResult.title.equals(manga.title, ignoreCase = true)) {
                            binding.status.isVisible = true
                            binding.status.text = view.context.getString(MR.strings.found_as, searchResult.title)
                        }
                        binding.migrationMenu.isVisible = true
                        binding.skipManga.isVisible = false
                    } else {
                        showTarget(isSearching = false)
                        binding.searchManually.isVisible = true
                        binding.skipManga.isVisible = false
                    }
                }
            }
        }
    }

    /**
     * Called when this ViewHolder is recycled. Cancels the bind coroutine so
     * no stale UI updates land on a holder that's been reused for a different item.
     */
    fun onRecycled() {
        bindJob?.cancel()
    }

    /** The new cover once there's a [source] for it, or else why there isn't */
    private fun showTarget(isSearching: Boolean, source: Source? = null) {
        binding.progress.isVisible = isSearching
        binding.cardTo.isVisible = source != null
        binding.missing.isVisible = source == null
        binding.status.isVisible = source == null
        binding.status.text =
            view.context.getString(if (isSearching) MR.strings.searching else MR.strings.no_alternatives_found)
        binding.status.setColor(R.attr.colorError.takeIf { !isSearching && source == null })
    }

    private fun showChapters(text: String, @AttrRes color: Int? = null) {
        binding.chapters.text = text
        binding.chapters.isVisible = text.isNotEmpty()
        binding.chapters.setColor(color)
    }

    private fun TextView.setColor(@AttrRes color: Int?) = setTextColor(
        color?.let { context.getResourceColor(it) } ?: context.getColor(R.color.panel_secondary_text),
    )

    private fun openDetails(manga: Manga) {
        adapter.controller.router.pushController(MangaDetailsController(manga, true).withFadeTransaction())
    }

    private suspend fun latestChapterOf(manga: Manga): Float =
        getChapter.awaitAll(manga, false).maxOfOrNull { it.chapter_number } ?: -1f

    private fun Float.asChapter(): String =
        if (this > 0f) DecimalFormat("#.#").format(this) else view.context.getString(MR.strings.unknown)

    private fun showPopupMenu(view: View) {
        val item = adapter.getItem(flexibleAdapterPosition) ?: return

        val popup = PopupMenu(view.context, view)

        popup.menuInflater.inflate(R.menu.migration_single, popup.menu)

        val mangas = item.manga

        popup.menu.findItem(R.id.action_search_manually).isVisible = true
        if (mangas.searchResult.content != null) {
            popup.menu.findItem(R.id.action_migrate_now).isVisible = true
            popup.menu.findItem(R.id.action_copy_now).isVisible = true
        }

        popup.setOnMenuItemClickListener { menuItem ->
            adapter.menuItemListener.onMenuItemClick(flexibleAdapterPosition, menuItem)
            true
        }

        popup.show()
    }
}
