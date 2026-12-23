package eu.kanade.tachiyomi.ui.recents

import android.content.Context
import android.util.AttributeSet
import android.view.ViewTreeObserver
import android.widget.LinearLayout
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil3.request.crossfade
import eu.kanade.tachiyomi.data.coil.hideCover
import eu.kanade.tachiyomi.data.coil.isCoverHidden
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.databinding.RecentGroupHeaderBinding
import yokai.i18n.MR
import yokai.util.coil.loadManga
import yokai.util.lang.getString
import kotlin.math.min

/** Keeps the title of an open group of chapters in sight, while going through its chapters */
class RecentGroupHeaderView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    LinearLayout(context, attrs) {

    private lateinit var binding: RecentGroupHeaderBinding
    private var recycler: RecyclerView? = null
    private var listTop: () -> Float = { 0f }
    private var shown: List<Any?>? = null

    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        update()
        true
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        binding = RecentGroupHeaderBinding.bind(this)
    }

    /** @param listTop where the bars over the list end */
    fun attachTo(recycler: RecyclerView, listTop: () -> Float) {
        this.recycler = recycler
        this.listTop = listTop
        binding.collapse.setOnClickListener {
            val (holder, position) = currentGroup() ?: return@setOnClickListener
            holder.adapter.delegate.updateExpandedExtraChapters(position, false)
            holder.adapter.notifyItemChanged(position)
            (recycler.layoutManager as LinearLayoutManager)
                .scrollToPositionWithOffset(position, listTop().toInt() - recycler.paddingTop)
        }
        binding.download.setOnClickListener {
            val (holder, position) = currentGroup() ?: return@setOnClickListener
            holder.adapter.delegate.downloadGroup(position)
        }
        binding.info.setOnClickListener {
            val (holder, position) = currentGroup() ?: return@setOnClickListener
            holder.adapter.delegate.onCoverClick(position)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(preDrawListener)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(preDrawListener)
        super.onDetachedFromWindow()
    }

    private fun currentGroup(): Pair<RecentMangaHolder, Int>? {
        val recycler = recycler ?: return null
        val row = recycler.findChildViewUnder(recycler.width / 2f, listTop() + 1f) ?: return null
        val holder = recycler.getChildViewHolder(row) as? RecentMangaHolder ?: return null
        val position = holder.flexibleAdapterPosition
        return if (position != RecyclerView.NO_POSITION && holder.isOpenGroup) holder to position else null
    }

    private fun update() {
        val top = listTop()
        val (holder, position) = currentGroup() ?: return hide()
        val row = holder.itemView
        if (row.top + holder.titleHeight > top + height) return hide()
        val item = holder.adapter.getItem(position) as? RecentMangaItem ?: return hide()
        bind(item)
        translationY = min(top, row.bottom.toFloat() - height)
        isInvisible = false
    }

    private fun hide() {
        // Not gone, as its height has to be known
        isInvisible = true
    }

    private fun bind(item: RecentMangaItem) {
        val pending = item.pendingDownloads.size
        val downloaded = item.downloadInfo.count { it.status == Download.State.DOWNLOADED }
        val state = listOf(item.mch.manga.id, item.groupChapters.size, pending, downloaded)
        if (state == shown) return
        if (shown?.firstOrNull() != item.mch.manga.id) {
            binding.cover.loadManga(item.mch.manga) {
                crossfade(false)
                if (isCoverHidden(item.mch.manga.source)) hideCover(context)
            }
        }
        shown = state
        binding.title.text = item.mch.manga.title
        binding.subtitle.text =
            context.getString(MR.strings.x_of_y_downloaded, downloaded, item.groupChapters.size)
        binding.download.isVisible = pending > 0
        binding.download.text = context.getString(MR.strings.download_x, pending)
    }
}
