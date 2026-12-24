package eu.kanade.tachiyomi.ui.recents

import android.view.View
import androidx.recyclerview.widget.RecyclerView
import eu.davidea.flexibleadapter.FlexibleAdapter
import eu.davidea.flexibleadapter.items.AbstractHeaderItem
import eu.davidea.flexibleadapter.items.IFlexible
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.ChapterHistory
import eu.kanade.tachiyomi.data.database.models.MangaChapterHistory
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.manga.chapter.BaseChapterHolder
import eu.kanade.tachiyomi.ui.manga.chapter.BaseChapterItem
import eu.kanade.tachiyomi.util.isLocal

class RecentMangaItem(
    val mch: MangaChapterHistory,
    chapter: Chapter,
    header: AbstractHeaderItem<*>?,
) :
    BaseChapterItem<BaseChapterHolder, AbstractHeaderItem<*>>(chapter, header) {

    var downloadInfo = listOf<DownloadInfo>()

    /** This chapter and the ones that came along with it */
    val groupChapters: List<ChapterHistory>
        get() = (listOf(ChapterHistory(chapter)) + mch.extraChapters).sortedBy { it.chapter_number }

    val pendingDownloads: List<Chapter>
        get() {
            if (mch.manga.isLocal()) return emptyList()
            val pending = downloadInfo
                .filter { it.status == Download.State.NOT_DOWNLOADED || it.status == Download.State.ERROR }
                .mapTo(HashSet()) { it.chapterId }
            return groupChapters.filter { !it.read && it.id in pending }.map { it.chapter }
        }

    override fun getLayoutRes(): Int = R.layout.recent_manga_item

    override fun createViewHolder(
        view: View,
        adapter: FlexibleAdapter<IFlexible<RecyclerView.ViewHolder>>,
    ): BaseChapterHolder = RecentMangaHolder(view, adapter as RecentMangaAdapter)

    override fun isSwipeable(): Boolean = true

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        return other is RecentMangaItem && chapter.id == other.chapter.id
    }

    override fun hashCode(): Int = (chapter.id ?: 0L).hashCode()

    override fun bindViewHolder(
        adapter: FlexibleAdapter<IFlexible<RecyclerView.ViewHolder>>,
        holder: BaseChapterHolder,
        position: Int,
        payloads: MutableList<Any?>?,
    ) {
        (holder as? RecentMangaHolder)?.bind(this)
    }

    class DownloadInfo {
        private var _status: Download.State = Download.State.default

        var chapterId: Long? = 0L

        val progress: Int
            get() {
                val pages = download?.pages ?: return 0
                return pages.map(Page::progress).average().toInt()
            }

        var status: Download.State
            get() = download?.status ?: _status
            set(value) {
                _status = value
            }

        @Transient var download: Download? = null

        val isDownloaded: Boolean
            get() = status == Download.State.DOWNLOADED
    }
}
