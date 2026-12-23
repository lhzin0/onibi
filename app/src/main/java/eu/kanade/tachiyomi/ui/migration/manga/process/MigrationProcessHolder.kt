package eu.kanade.tachiyomi.ui.migration.manga.process

import android.view.View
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
import kotlinx.coroutines.CoroutineScope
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
            binding.skipManga.isVisible = true
            showTarget(isSearching = true)
            binding.title.text = ""
            binding.chapters.text = ""
            if (manga != null) {
                withContext(Dispatchers.Main) {
                    fromCover = manga.cover()
                    binding.title.text = manga.title.ifBlank { view.context.getString(MR.strings.unknown) }
                    binding.cardFrom.setOnClickListener { openDetails(manga) }
                }
                val fromChapter = latestChapterOf(manga)
                binding.chapters.text = view.context.getString(MR.strings.latest_, fromChapter)

                // searchResult.get() suspends until the search completes.
                // This is safe here because bindJob is cancelled on every rebind,
                // so only one coroutine per holder is ever parked waiting here.
                val searchResult = item.manga.searchResult.get()?.let { getManga.awaitById(it) }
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
                        binding.cardTo.setOnClickListener { openDetails(searchResult) }
                        binding.chapters.text = view.context.getString(
                            MR.strings.latest_x_to_y,
                            fromChapter,
                            latestChapterOf(searchResult),
                        )
                    } else {
                        showTarget(isSearching = false)
                    }
                    binding.migrationMenu.isVisible = true
                    binding.skipManga.isVisible = false
                    adapter.sourceFinished()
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
        binding.status.text = source?.toString()
            ?: view.context.getString(if (isSearching) MR.strings.searching else MR.strings.no_alternatives_found)
        binding.status.setTextColor(
            if (isSearching || source != null) {
                view.context.getColorStateList(R.color.panel_secondary_text).defaultColor
            } else {
                view.context.getResourceColor(R.attr.colorError)
            },
        )
    }

    private fun openDetails(manga: Manga) {
        adapter.controller.router.pushController(MangaDetailsController(manga, true).withFadeTransaction())
    }

    private suspend fun latestChapterOf(manga: Manga): String {
        val latest = getChapter.awaitAll(manga, false).maxOfOrNull { it.chapter_number } ?: -1f
        return if (latest > 0f) DecimalFormat("#.#").format(latest) else view.context.getString(MR.strings.unknown)
    }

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
