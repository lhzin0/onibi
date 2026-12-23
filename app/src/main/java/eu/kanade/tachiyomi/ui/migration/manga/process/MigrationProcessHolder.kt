package eu.kanade.tachiyomi.ui.migration.manga.process

import android.view.View
import androidx.appcompat.widget.PopupMenu
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.isVisible
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.databinding.MigrationEntryBinding
import eu.kanade.tachiyomi.databinding.MigrationProcessItemBinding
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.ui.base.holder.BaseFlexibleViewHolder
import eu.kanade.tachiyomi.ui.manga.MangaDetailsController
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.isLTR
import eu.kanade.tachiyomi.util.view.setCards
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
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

    private val binding = MigrationProcessItemBinding.bind(view)

    // Only the progress of the search is followed from here, and never by more than one coroutine of each holder
    private val holderScope = MainScope()
    private var bindJob: Job? = null

    private var currentCover by mutableStateOf<MangaCover?>(null)
    private var targetCover by mutableStateOf<MangaCover?>(null)

    init {
        // Mirrored, for the covers to be at the ends and what's compared to be in the middle
        binding.target.root.layoutDirection =
            if (view.resources.isLTR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

        // The same way as in the library. Without an address there's nothing to load, which isn't a broken cover
        binding.current.cover.setContent {
            YokaiTheme { MangaCoverComposable(currentCover?.takeIf { it.url.isNotBlank() }, Modifier.fillMaxSize()) }
        }
        binding.target.cover.setContent {
            YokaiTheme { MangaCoverComposable(targetCover?.takeIf { it.url.isNotBlank() }, Modifier.fillMaxSize()) }
        }

        // We need to post a Runnable to show the popup to make sure that the PopupMenu is
        // correctly positioned. The reason being that the view may change position before the
        // PopupMenu is shown.
        binding.migrationMenu.setOnClickListener { it.post { showPopupMenu(it) } }
        binding.skipManga.setOnClickListener { adapter.getItem(flexibleAdapterPosition)?.let(adapter::removeManga) }
        setCards(adapter.showOutline, binding.current.card, null)
        setCards(adapter.showOutline, binding.target.card, null)
    }

    /** Everything shown is already there, as reading it from here would make the row blink each time it's bound */
    fun bind(item: MigrationProcessItem) {
        bindJob?.cancel()
        val current = item.manga.current ?: return
        val target = item.manga.target?.takeIf { item.manga.migrationStatus == MigrationStatus.MANGA_FOUND }

        binding.title.text = current.manga.title.ifBlank { view.context.getString(MR.strings.unknown) }
        // The same source in another language only differs in the latter
        val isSameName = current.source.name == target?.source?.name
        currentCover = current.manga.cover()
        binding.current.show(current, isSameName)
        binding.migrationMenu.isVisible = target != null
        binding.skipManga.isVisible = target == null

        // It may be known by a slightly different name there
        binding.foundAs.isVisible = target != null && !target.manga.title.equals(current.manga.title, ignoreCase = true)
        binding.foundAs.text = view.context.getString(MR.strings.found_as, target?.manga?.title.orEmpty())

        when {
            target != null -> {
                targetCover = target.manga.cover()
                binding.target.show(target, isSameName)
                val color = when {
                    target.latestChapter < current.latestChapter -> R.attr.colorError
                    target.latestChapter > current.latestChapter -> R.attr.colorSecondary
                    else -> R.attr.colorOnBackground
                }
                binding.target.number.setTextColor(view.context.getResourceColor(color))
            }

            item.manga.migrationStatus == MigrationStatus.RUNNUNG -> {
                // Right away, or else the row would show the title it was used for before until the first value comes
                showSearchProgress(item.manga.progress.value)
                bindJob = holderScope.launch { item.manga.progress.collect(::showSearchProgress) }
            }

            else -> {
                binding.target.showMissing(
                    source = view.context.getString(MR.strings.not_found),
                    label = view.context.getString(MR.strings.search),
                )
                binding.target.searchIcon.isVisible = true
                binding.target.label.setTextColor(view.context.getResourceColor(R.attr.colorSecondary))
                binding.target.root.setOnClickListener { adapter.menuItemListener.searchManually(item) }
            }
        }
    }

    private fun showSearchProgress(progress: Pair<Int, Int>?) {
        if (progress == null) {
            binding.target.showMissing(source = view.context.getString(MR.strings.waiting_for_its_turn))
        } else {
            binding.target.showMissing(
                number = "${progress.second}/${progress.first}",
                label = view.context.getString(MR.strings.sources).lowercase(),
            )
            binding.target.progress.isVisible = true
        }
    }

    private fun MigrationEntryBinding.show(entry: MigratingManga.Entry, withLanguage: Boolean) {
        showTexts(
            source = if (withLanguage) entry.source.toString() else entry.source.name,
            number = if (entry.latestChapter > 0f) DecimalFormat("#.#").format(entry.latestChapter) else "?",
            label = view.context.getString(MR.strings.chapters).lowercase(),
        )
        card.isVisible = true
        missing.isVisible = false
        root.setOnClickListener { openDetails(entry.manga) }
    }

    private fun MigrationEntryBinding.showMissing(source: String = "", number: String = "", label: String = "") {
        showTexts(source, number, label)
        card.isVisible = false
        missing.isVisible = true
        root.setOnClickListener(null)
        root.isClickable = false
    }

    private fun MigrationEntryBinding.showTexts(source: String, number: String, label: String) {
        listOf(this.source to source, this.number to number, this.label to label).forEach { (view, text) ->
            view.text = text
            view.isVisible = text.isNotEmpty()
        }
        this.number.setTextColor(view.context.getResourceColor(R.attr.colorOnBackground))
        this.label.setTextColor(view.context.getColor(R.color.panel_secondary_text))
        progress.isVisible = false
        searchIcon.isVisible = false
    }

    /**
     * Called when this ViewHolder is recycled. Cancels the bind coroutine so
     * no stale UI updates land on a holder that's been reused for a different item.
     */
    fun onRecycled() {
        bindJob?.cancel()
    }

    private fun openDetails(manga: Manga) {
        adapter.controller.router.pushController(MangaDetailsController(manga, true).withFadeTransaction())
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
            adapter.menuItemListener.onMenuItemClick(item, menuItem)
            true
        }

        popup.show()
    }
}
