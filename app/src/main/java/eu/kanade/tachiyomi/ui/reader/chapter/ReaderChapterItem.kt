package eu.kanade.tachiyomi.ui.reader.chapter

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.mikepenz.fastadapter.FastAdapter
import com.mikepenz.fastadapter.items.AbstractItem
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.databinding.ReaderChapterItemBinding
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.util.chapter.ChapterUtil
import eu.kanade.tachiyomi.util.chapter.ChapterUtil.Companion.preferredChapterName
import eu.kanade.tachiyomi.util.system.dpToPxWithFont
import eu.kanade.tachiyomi.util.system.getResourceColor
import uy.kohesive.injekt.injectLazy
import yokai.i18n.MR
import yokai.util.lang.getString

class ReaderChapterItem(val chapter: Chapter, val manga: Manga, val isCurrent: Boolean) :
    AbstractItem<ReaderChapterItem.ViewHolder>(),
    Chapter by chapter {

    val preferences: PreferencesHelper by injectLazy()

    /** Where the reader is, for the current chapter */
    var progressText: String? = null

    /** What the row shows. The chapter itself changes in place once it's marked, so it can't tell what's new */
    private val shown = listOf(
        chapter.name,
        chapter.chapter_number,
        chapter.scanlator,
        chapter.date_upload,
        chapter.read,
        chapter.bookmark,
        isCurrent,
    )

    fun looksLike(other: ReaderChapterItem) = shown == other.shown && progressText == other.progressText

    /** defines the type defining this item. must be unique. preferably an id */
    override val type: Int = R.id.reader_chapter_layout

    /** defines the layout which will be used for this item in the list */
    override val layoutRes: Int = R.layout.reader_chapter_item

    override var identifier: Long = chapter.id!!

    override fun getViewHolder(v: View): ViewHolder {
        return ViewHolder(v)
    }

    class ViewHolder(view: View) : FastAdapter.ViewHolder<ReaderChapterItem>(view) {
        val binding = ReaderChapterItemBinding.bind(view)

        init {
            view.updateLayoutParams { height = 60.dpToPxWithFont }
        }

        /** Only made once the chapter of this row is opened */
        private var progress: CircularProgressIndicator? = null

        fun setLoading(isLoading: Boolean) {
            binding.bookmarkImage.isVisible = !isLoading
            progress?.isVisible = isLoading
            if (!isLoading || progress != null) return
            val indicator = LayoutInflater.from(itemView.context)
                .inflate(R.layout.reader_chapter_progress, binding.bookmarkButton, false) as CircularProgressIndicator
            binding.bookmarkButton.addView(indicator)
            progress = indicator
        }

        override fun bindView(item: ReaderChapterItem, payloads: List<Any>) {
            val manga = item.manga
            setLoading(false)

            val chapterColor = if (item.isCurrent) {
                itemView.context.getResourceColor(R.attr.colorSecondary)
            } else {
                ChapterUtil.chapterColor(itemView.context, item.chapter)
            }

            binding.chapterTitle.text =
                item.preferredChapterName(itemView.context, manga, item.preferences)

            val statuses = mutableListOf<String>()
            ChapterUtil.relativeDate(item)?.let { statuses.add(it) }
            item.scanlator?.takeIf { it.isNotBlank() }?.let { statuses.add(item.scanlator ?: "") }

            itemView.setBackgroundResource(
                if (item.isCurrent) R.drawable.bg_reader_current_chapter else R.drawable.transparent_item_selector,
            )
            // An inset background also sets the padding
            itemView.setPadding(0, 0, 0, 0)
            binding.chapterTitle.setTypeface(null, if (item.isCurrent) Typeface.BOLD else Typeface.NORMAL)

            // match color of the chapter title
            binding.chapterTitle.setTextColor(chapterColor)
            binding.chapterSubtitle.setTextColor(chapterColor)

            binding.bookmarkImage.setImageResource(
                if (item.bookmark) {
                    R.drawable.ic_bookmark_24dp
                } else {
                    R.drawable.ic_bookmark_border_24dp
                },
            )

            binding.bookmarkButton.contentDescription = itemView.context.getString(
                if (item.bookmark) MR.strings.bookmarked else MR.strings.not_bookmarked,
            )

            val drawableColor = ChapterUtil.bookmarkColor(itemView.context, item)

            DrawableCompat.setTint(binding.bookmarkImage.drawable, drawableColor)

            binding.chapterSubtitle.text = item.progressText ?: statuses.joinToString(" • ")
        }

        override fun unbindView(item: ReaderChapterItem) {
            binding.chapterTitle.text = null
            binding.chapterSubtitle.text = null
        }
    }
}
