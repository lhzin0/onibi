package eu.kanade.tachiyomi.ui.library

import android.content.Context
import android.widget.ImageView
import androidx.core.view.children
import androidx.recyclerview.widget.RecyclerView
import coil3.imageLoader
import coil3.size.Size
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.cache.CoverCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import uy.kohesive.injekt.injectLazy
import yokai.domain.manga.models.MangaCover
import yokai.domain.manga.models.cover
import yokai.util.coil.coverRequest

/** Brings the covers of the next screen into memory, for them to be there by the time that their rows show up */
class LibraryCoverPreloader(
    private val scope: CoroutineScope,
    private val adapter: LibraryCategoryAdapter,
    private val isFastScrolling: () -> Boolean,
) : RecyclerView.OnScrollListener() {

    private val coverCache: CoverCache by injectLazy()
    private val loads = LoadsAhead<MangaCover>()
    private var ahead: IntProgression = IntRange.EMPTY
    private var isGoingUp = false

    override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
        // What passes by isn't looked at, and would only hold back what's on the screen
        if (isFastScrolling()) return stop()
        if (dy != 0) isGoingUp = dy < 0
        if (recyclerView.childCount == 0) return
        val first = recyclerView.getChildAdapterPosition(recyclerView.getChildAt(0))
        val last = recyclerView.getChildAdapterPosition(recyclerView.getChildAt(recyclerView.childCount - 1))
        if (first == RecyclerView.NO_POSITION || last == RecyclerView.NO_POSITION) return
        val newAhead = positionsAhead(first, last, adapter.itemCount, isGoingUp)
        if (newAhead == ahead) return
        val size = coverSize(recyclerView) ?: return
        ahead = newAhead
        val context = recyclerView.context.applicationContext
        loads.keep(newAhead.mapNotNull { (adapter.getItem(it) as? LibraryMangaItem)?.manga?.manga?.cover() }) { cover ->
            load(context, cover, size)
        }
    }

    fun stop() {
        ahead = IntRange.EMPTY
        loads.keep(emptyList()) { error("There's nothing to load") }
    }

    private fun load(context: Context, cover: MangaCover, size: Size) = scope.launch(Dispatchers.IO) {
        // One that has to be downloaded waits until it's certain that it will be seen
        val isSaved = coverCache.hasCustomCover(cover.mangaId) || coverCache.getCoverFile(cover.url)?.exists() == true
        if (isSaved) context.imageLoader.execute(context.coverRequest(cover, size))
    }

    /** The size that the rows ask for, which has to be the same for them to take what was loaded here */
    private fun coverSize(recyclerView: RecyclerView): Size? {
        recyclerView.children.forEach { row ->
            val cover = row.findViewById<ImageView>(R.id.cover_thumbnail) ?: return@forEach
            if (cover.width == 0 || cover.height == 0) return@forEach
            val hasOwnHeight = (recyclerView.getChildViewHolder(row) as? LibraryGridHolder)?.fixedSize == false
            return Size(cover.width, if (hasOwnHeight) cover.minimumHeight.coerceAtLeast(1) else cover.height)
        }
        return null
    }
}

/** As many positions as there are on the screen, from [first] to [last], starting with the ones that show up sooner */
internal fun positionsAhead(first: Int, last: Int, count: Int, isGoingUp: Boolean): IntProgression {
    val shown = last - first + 1
    return if (isGoingUp) {
        first - 1 downTo (first - shown).coerceAtLeast(0)
    } else {
        last + 1..(last + shown).coerceAtMost(count - 1)
    }
}

/** Has a single load going for each thing that is wanted, and none for what no longer is */
internal class LoadsAhead<T : Any> {
    private val loads = HashMap<T, Job>()

    fun keep(wanted: List<T>, load: (T) -> Job) {
        val stillWanted = wanted.toHashSet()
        loads.entries.removeAll { (item, job) ->
            (item !in stillWanted).also { isUnwanted -> if (isUnwanted) job.cancel() }
        }
        wanted.forEach { loads.getOrPut(it) { load(it) } }
    }
}
