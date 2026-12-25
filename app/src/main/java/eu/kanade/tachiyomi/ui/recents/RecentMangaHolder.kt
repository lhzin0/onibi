package eu.kanade.tachiyomi.ui.recents

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.text.buildSpannedString
import androidx.core.text.color
import androidx.core.view.ViewCompat
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePaddingRelative
import androidx.transition.TransitionManager
import androidx.transition.TransitionSet
import androidx.vectordrawable.graphics.drawable.AnimatedVectorDrawableCompat
import coil3.dispose
import coil3.request.Disposable
import coil3.request.crossfade
import com.google.android.material.button.MaterialButton
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.coil.hideCover
import eu.kanade.tachiyomi.data.coil.isCoverHidden
import eu.kanade.tachiyomi.data.coil.revealCoverOnHold
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.ChapterHistory
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.databinding.RecentGroupActionsBinding
import eu.kanade.tachiyomi.databinding.RecentMangaItemBinding
import eu.kanade.tachiyomi.databinding.RecentSubChapterItemBinding
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.ui.download.DownloadButton
import eu.kanade.tachiyomi.ui.manga.chapter.BaseChapterHolder
import eu.kanade.tachiyomi.util.chapter.ChapterUtil
import eu.kanade.tachiyomi.util.chapter.ChapterUtil.Companion.preferredChapterName
import eu.kanade.tachiyomi.util.isLocal
import eu.kanade.tachiyomi.util.system.contextCompatColor
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.timeSpanFromNow
import eu.kanade.tachiyomi.util.system.timeSpanInSentence
import eu.kanade.tachiyomi.util.view.setAnimVectorCompat
import eu.kanade.tachiyomi.util.view.setCards
import yokai.i18n.MR
import yokai.util.coil.loadManga
import yokai.util.lang.getString
import java.util.Date
import java.util.concurrent.TimeUnit
import android.R as AR

class RecentMangaHolder(
    view: View,
    val adapter: RecentMangaAdapter,
) : BaseChapterHolder(view, adapter) {

    private val binding = RecentMangaItemBinding.bind(view)
    var chapterId: Long? = null
    private var coverDisposable: Disposable? = null

    private val isUpdates get() = adapter.viewType.isUpdates

    /** Whether this has chapters that came out together, instead of the ones read before */
    private val RecentMangaItem.isGroup get() = mch.extraChapters.isNotEmpty() && !adapter.viewType.isHistory

    private val RecentMangaItem.listedChapters
        get() = if (isGroup) groupChapters else mch.extraChapters

    /** Whether this shows a chapter with a download button of its own */
    private var isSingle = true

    /** Sums up the downloads that the row was last shown with */
    private var shownDownloads = 0

    private var isShownHidden = false

    /** Only made for a row that shows a group */
    private var groupSize: MaterialButton? = null

    /** Only made once a group is open */
    private var groupActions: RecentGroupActionsBinding? = null

    var isOpenGroup = false
        private set
    val titleHeight get() = binding.mainView.height
    private val isSmallUpdates get() = isUpdates && !adapter.showUpdatedTime

    init {
        binding.cardLayout.setOnClickListener { adapter.delegate.onCoverClick(flexibleAdapterPosition) }
        binding.removeHistory.setOnClickListener { adapter.delegate.onRemoveHistoryClicked(flexibleAdapterPosition) }
        binding.showMoreChapters.setOnClickListener { _ ->
            // Before anything changes, or the chapters are gone before the rows below start moving
            val transition = TransitionSet()
                .addTransition(androidx.transition.ChangeBounds())
                .addTransition(androidx.transition.Fade())
            transition.duration =
                itemView.resources.getInteger(AR.integer.config_shortAnimTime).toLong()
            TransitionManager.beginDelayedTransition(adapter.recyclerView, transition)
            val moreVisible = !binding.moreChaptersLayout.isVisible
            binding.moreChaptersLayout.isVisible = moreVisible
            adapter.delegate.updateExpandedExtraChapters(flexibleAdapterPosition, moreVisible)
            binding.showMoreChapters.setAnimVectorCompat(
                if (moreVisible) {
                    R.drawable.anim_expand_more_to_less
                } else {
                    R.drawable.anim_expand_less_to_more
                },
            )
            (adapter.getItem(flexibleAdapterPosition) as? RecentMangaItem)?.let {
                bindGroup(it)
                bindListedChapters(it)
                if (it.isGroup) {
                    val arrow = if (moreVisible) R.drawable.anim_expand_more_to_less else R.drawable.anim_expand_less_to_more
                    val icon = AnimatedVectorDrawableCompat.create(itemView.context, arrow)
                    groupSize?.icon = icon
                    icon?.start()
                }
            }
            if (adapter.viewType.isHistory) {
                readLastText(!moreVisible).takeIf { it.isNotEmpty() }
                    ?.let { binding.body.text = it }
            }
            binding.endView.updateLayoutParams<ViewGroup.LayoutParams> {
                height = binding.mainView.height
            }
        }
        updateCards()
    }

    private fun makeGroupSize(): MaterialButton {
        val button = LayoutInflater.from(itemView.context)
            .inflate(R.layout.recent_group_size, binding.buttonLayout, false) as MaterialButton
        button.setOnClickListener { binding.showMoreChapters.performClick() }
        binding.buttonLayout.addView(button, 0)
        groupSize = button
        return button
    }

    private fun makeGroupActions(): RecentGroupActionsBinding {
        val actions = RecentGroupActionsBinding.inflate(LayoutInflater.from(itemView.context), binding.frontView, false)
        actions.downloadGroup.setOnClickListener { adapter.delegate.downloadGroup(flexibleAdapterPosition) }
        actions.markGroupRead.setOnClickListener { adapter.delegate.markGroupAsRead(flexibleAdapterPosition) }
        actions.root.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) chapterId = -1L
            false
        }
        binding.frontView.addView(actions.root)
        groupActions = actions
        return actions
    }

    private fun loadCover(manga: Manga, isHidden: Boolean) {
        isShownHidden = isHidden
        coverDisposable = binding.coverThumbnail.loadManga(manga) {
            // The default crossfade can get stuck mid-fade (showing nothing) when the
            // result lands while the row's first draw is delayed (e.g. by a cold-start
            // GPU stall) - see LibraryGridHolder/LibraryListHolder, which hit the same
            // failure mode on fast scroll and disable crossfade for the same reason.
            crossfade(false)
            if (isHidden) hideCover(itemView.context)
        }
    }

    fun updateCards() {
        setCards(adapter.showOutline, binding.card, null)
    }

    @SuppressLint("ClickableViewAccessibility")
    fun bind(item: RecentMangaItem) {
        isSingle = !item.isGroup && !item.isToResume
        binding.mainView.transitionName = "recents chapter $bindingAdapterPosition transition"
        val showTitleFirst = adapter.showTitleFirst
        binding.downloadButton.downloadButton.isVisible =
            isSingle && !item.mch.manga.isLocal() && isDownloadShown(item.status, item.chapter.read)
        binding.resume.isVisible = item.isToResume

        binding.cardLayout.setSize(54.dpToPx, 76.dpToPx)
        // The card always wraps the cover, so its corners are round in any proportion
        val coverSize =
            if (adapter.uniformCovers) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT
        listOf(binding.coverThumbnail, binding.card).forEach { it.setSize(coverSize, coverSize) }

        binding.removeHistory.isVisible =
            item.mch.history.id != null && adapter.showRemoveHistory && !item.isToResume
        val context = itemView.context
        binding.cardLayout.contentDescription = item.mch.manga.title
        ViewCompat.setStateDescription(itemView, if (item.isGroup) null else ChapterUtil.stateText(context, item))
        val group = item.groupChapters
        val isRead = group.all { it.read }
        val chapterName = when {
            !item.isGroup -> item.chapter.preferredChapterName(context, item.mch.manga, adapter.preferences)
            isRead -> context.getString(MR.plurals.chapters_plural, group.size, group.size)
            else -> group.count { !it.read }.let { context.getString(MR.plurals.x_new_chapters, it, it) }
        }

        listOf(binding.title, binding.subtitle).forEach {
            it.apply {
                setCompoundDrawablesRelative(null, null, null, null)
                translationX = 0f
                text = if (!showTitleFirst.xor(it === binding.subtitle)) {
                    ChapterUtil.setTextViewForChapter(this, item, showBookmark = !item.isGroup)
                    contentDescription = chapterName
                    if (isRead) chapterName else chapterName.withUnreadDot(context)
                } else {
                    contentDescription = null
                    item.mch.manga.title
                }
                setTextColor(ChapterUtil.readColor(context, isRead))
            }
        }
        if (binding.frontView.translationX == 0f) {
            binding.read.setImageResource(
                if (item.read) R.drawable.ic_eye_off_24dp else R.drawable.ic_eye_24dp,
            )
        }

        binding.showMoreChapters.isVisible = item.mch.extraChapters.isNotEmpty() &&
            !item.isGroup && !adapter.delegate.alwaysExpanded()
        binding.moreChaptersLayout.isVisible = item.mch.extraChapters.isNotEmpty() &&
            adapter.delegate.areExtraChaptersExpanded(flexibleAdapterPosition)
        val moreVisible = binding.moreChaptersLayout.isVisible

        binding.body.text = bodyText(item, moreVisible)
        binding.body.isVisible = binding.body.text.isNotEmpty()
        bindGroup(item)
        if ((context as? Activity)?.isDestroyed != true) {
            val manga = item.mch.manga
            val mangaId = manga.id
            val coverModified = manga.cover_last_modified
            val tagMatches = binding.coverThumbnail.tag == mangaId
            val coverModifiedMatches = coverModified == (binding.coverThumbnail.getTag(R.id.manga_cover_modified) as? Long)
            val drawableIsNull = binding.coverThumbnail.drawable == null
            val fetchIsStuck = drawableIsNull && coverDisposable?.isDisposed != false
            val isHidden = isCoverHidden(manga.source)
            if (!tagMatches || !coverModifiedMatches || fetchIsStuck || isHidden != isShownHidden) {
                binding.coverThumbnail.tag = mangaId
                binding.coverThumbnail.setTag(R.id.manga_cover_modified, coverModified)
                binding.coverThumbnail.dispose()
                binding.coverThumbnail.setImageDrawable(null)
                loadCover(manga, isHidden)
            }
        }
        if (!item.mch.manga.isLocal()) {
            notifyStatus(
                if (adapter.isSelected(flexibleAdapterPosition)) Download.State.CHECKED else item.status,
                item.progress,
                item.chapter.read,
            )
        }

        binding.showMoreChapters.setImageResource(
            if (moreVisible) {
                R.drawable.ic_expand_less_24dp
            } else {
                R.drawable.ic_expand_more_24dp
            },
        )
        bindListedChapters(item)
        val onTouch = { event: MotionEvent ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                binding.endView.translationY = binding.mainView.y
                binding.endView.updateLayoutParams<ViewGroup.LayoutParams> {
                    height = binding.mainView.height
                }
                binding.read.setImageResource(
                    if (item.read) R.drawable.ic_eye_off_24dp else R.drawable.ic_eye_24dp,
                )
                chapterId = null
            }
        }
        listOf(binding.mainView, binding.downloadButton.root, binding.showMoreChapters).forEach {
            it.setOnTouchListener { _, event ->
                onTouch(event)
                false
            }
        }
        binding.cardLayout.revealCoverOnHold(
            isHidden = { isCoverHidden(item.mch.manga.source) },
            onTouch = onTouch,
        ) { isRevealed -> loadCover(item.mch.manga, isHidden = !isRevealed) }
    }

    /** Most rows have it already, and setting it anyway would lay them out again */
    private fun View.setSize(width: Int, height: Int) {
        if (layoutParams.width == width && layoutParams.height == height) return
        updateLayoutParams<ViewGroup.LayoutParams> {
            this.width = width
            this.height = height
        }
    }

    /** Only when they can be seen, as each one of them takes as long to make as the row itself */
    private fun bindListedChapters(item: RecentMangaItem) {
        if (!binding.moreChaptersLayout.isVisible) {
            chapterId = null
            return
        }
        val listedChapters = item.listedChapters.shorterList()
        val listedIds = binding.moreChaptersLayout.children.map {
            it.findViewById<DownloadButton>(R.id.download_button)?.tag
        }.toList()
        if (listedIds == listedChapters.map { it?.id }) {
            listedChapters.forEachIndexed { index, chapter ->
                RecentSubChapterItemBinding.bind(binding.moreChaptersLayout.getChildAt(index))
                    .configureView(chapter, item)
            }
        } else {
            binding.moreChaptersLayout.removeAllViews()
            listedChapters.forEach { chapter ->
                RecentSubChapterItemBinding.inflate(LayoutInflater.from(itemView.context), binding.moreChaptersLayout, true)
                    .configureView(chapter, item)
            }
            if (listedChapters.isEmpty()) chapterId = null
        }
    }

    private val RecentMangaItem.isToResume
        get() = (header as? RecentMangaHeaderItem)?.recentsType == RecentMangaHeaderItem.CONTINUE_READING

    /** The state of the group itself, which changes along with the downloads of its chapters */
    fun bindGroup(item: RecentMangaItem) {
        shownDownloads = downloadsOf(item)
        val isOpen = item.isGroup && binding.moreChaptersLayout.isVisible
        val context = itemView.context
        isOpenGroup = isOpen && !adapter.delegate.alwaysExpanded()

        val showsSize = item.isGroup && !adapter.delegate.alwaysExpanded()
        groupSize?.isVisible = showsSize
        if (showsSize) {
            val button = groupSize ?: makeGroupSize()
            button.text = (item.mch.extraChapters.size + 1).toString()
            button.setIconResource(if (isOpen) R.drawable.ic_expand_less_24dp else R.drawable.ic_expand_more_24dp)
            button.contentDescription = context.getString(
                if (isOpen) MR.strings.collapse_grouped_chapters else MR.strings.show_more_chapters,
            )
        }

        if (!isOpen) {
            groupActions?.root?.isVisible = false
            return
        }
        val actions = groupActions ?: makeGroupActions()
        val pending = item.pendingDownloads.size
        actions.downloadGroup.isVisible = pending > 0 && adapter.showDownloads != RecentMangaAdapter.ShowRecentsDLs.None
        actions.downloadGroup.text = if (pending == item.groupChapters.size) {
            context.getString(MR.strings.download_all_x, pending)
        } else {
            context.getString(MR.plurals.download_x_remaining, pending, pending)
        }
        actions.markGroupRead.isVisible = item.groupChapters.any { !it.read }
        actions.root.isVisible = actions.downloadGroup.isVisible || actions.markGroupRead.isVisible
    }

    private fun bodyText(item: RecentMangaItem, moreVisible: Boolean): String {
        val context = itemView.context
        val chapter = item.chapter
        return when {
            item.mch.chapter.id == null -> context.timeSpanFromNow(MR.strings.added_, item.mch.manga.date_added)

            item.isGroup || isUpdates -> listOfNotNull(
                context.chapterRangeText(item.groupChapters.unreadOrAll()),
                updatedText(chapter),
            ).joinToString(" · ").replaceFirstChar(Char::uppercase)

            item.mch.history.id == null -> context.timeSpanFromNow(MR.strings.updated_, chapter.date_fetch)

            adapter.viewType.isHistory && chapter.id != item.mch.chapter.id -> readLastText(!moreVisible)

            chapter.last_page_read > 0 && !chapter.read -> context.getString(
                MR.strings.page_x_of_y,
                chapter.last_page_read + 1,
                chapter.pages_left + chapter.last_page_read,
            ) + " · " + item.mch.history.last_read.timeSpanInSentence(context)

            else -> context.timeSpanFromNow(MR.strings.read_, item.mch.history.last_read)
        }
    }

    private fun updatedText(chapter: Chapter): String? {
        if (isSmallUpdates) return null
        val date = if (isUpdates && !adapter.sortByFetched) chapter.date_upload else chapter.date_fetch
        return adapter.updatedText(date)
    }

    private fun readLastText(show: Boolean, originalItem: RecentMangaItem? = null): String {
        val item = originalItem ?: adapter.getItem(bindingAdapterPosition) as? RecentMangaItem ?: return ""
        val notValidNum = item.mch.chapter.chapter_number <= 0
        return if (item.chapter.id != item.mch.chapter.id) {
            if (show) {
                itemView.context.timeSpanFromNow(MR.strings.read_, item.mch.history.last_read) + "\n"
            } else {
                ""
            } + itemView.context.getString(
                if (notValidNum) MR.strings.last_read_ else MR.strings.last_read_chapter_,
                if (notValidNum) {
                    item.mch.chapter.name
                } else {
                    adapter.decimalFormat.format(
                        item.mch.chapter.chapter_number,
                    )
                },
            )
        } else {
            ""
        }
    }

    private fun <T> List<T>.shorterList(): List<T?> =
        if (size > 21) take(10) + null + takeLast(10) else this

    @SuppressLint("ClickableViewAccessibility")
    private fun RecentSubChapterItemBinding.configureBlankView(count: Int) {
        val context = itemView.context
        title.text =
            context.getString(MR.plurals.notification_and_n_more, count, count)
        downloadButton.root.isVisible = false
        downloadButton.root.tag = null
        title.textSize = 13f
        title.setTextColor(context.contextCompatColor(R.color.read_chapter))
        textLayout.updateLayoutParams<ConstraintLayout.LayoutParams> {
            matchConstraintMinHeight = 16.dpToPx
        }
        root.tag = "sub ${-1L}"
        root.setOnLongClickListener { false }
        root.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                chapterId = -1L
            }
            false
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun RecentSubChapterItemBinding.configureView(chapter: ChapterHistory?, item: RecentMangaItem) {
        if (chapter?.id == null) {
            groupLine.isVisible = item.isGroup
            configureBlankView(item.listedChapters.size - 20)
            return
        }
        textLayout.updateLayoutParams<ConstraintLayout.LayoutParams> {
            matchConstraintMinHeight = 48.dpToPx
        }
        val context = itemView.context
        groupLine.isVisible = item.isGroup
        title.text = chapter.preferredChapterName(context, item.mch.manga, adapter.preferences)
        ChapterUtil.setTextViewForChapter(title, chapter)
        val notReadYet = item.chapter.id != item.mch.chapter.id && item.mch.history.id != null
        subtitle.text = chapter.history?.let { history ->
            context.timeSpanFromNow(MR.strings.read_, history.last_read)
                .takeIf {
                    Date().time - history.last_read < TimeUnit.DAYS.toMillis(1) || notReadYet ||
                        adapter.dateFormat.run {
                            format(history.last_read) != format(item.mch.history.last_read)
                        }
                }
        } ?: ""
        if (item.isGroup) {
            val hasSameNumber = chapter.isRecognizedNumber &&
                item.groupChapters.count { it.chapter_number == chapter.chapter_number } > 1
            subtitle.text = listOfNotNull(
                chapter.scanlator?.takeIf { hasSameNumber && it.isNotBlank() },
                updatedText(chapter),
            ).joinToString(" · ").replaceFirstChar(Char::uppercase)
        }
        subtitle.isVisible = subtitle.text.isNotBlank()
        title.textSize = (if (subtitle.isVisible) 14f else 14.5f)
        root.setOnClickListener {
            adapter.delegate.onSubChapterClicked(
                bindingAdapterPosition,
                chapter,
                it,
            )
        }
        root.setOnLongClickListener {
            adapter.delegate.onItemLongClick(bindingAdapterPosition, chapter)
        }
        listOf(root, downloadButton.root).forEach {
            it.setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_DOWN) {
                    binding.read.setImageResource(
                        if (chapter.read) R.drawable.ic_eye_off_24dp else R.drawable.ic_eye_24dp,
                    )
                    binding.endView.translationY = binding.moreChaptersLayout.y + root.y
                    binding.endView.updateLayoutParams<ViewGroup.LayoutParams> {
                        height = root.height
                    }
                    chapterId = chapter.id
                }
                false
            }
        }
        textLayout.updatePaddingRelative(start = 88.dpToPx)
        root.transitionName = "recents sub chapter ${chapter.id ?: 0L} transition"
        root.tag = "sub ${chapter.id}"
        downloadButton.root.tag = chapter.id
        val downloadInfo =
            item.downloadInfo.find { it.chapterId == chapter.id } ?: return
        downloadButton.downloadButton.setOnClickListener {
            downloadOrRemoveMenu(it, chapter, downloadInfo.status)
        }
        downloadButton.downloadButton.isVisible =
            !item.mch.manga.isLocal() && isDownloadShown(downloadInfo.status, chapter.read)
        if (item.mch.manga.isLocal()) return
        notifySubStatus(
            chapter,
            if (adapter.isSelected(flexibleAdapterPosition)) {
                Download.State.CHECKED
            } else {
                downloadInfo.status
            },
            downloadInfo.progress,
            chapter.read,
        )
    }

    private fun String.withUnreadDot(context: Context) = buildSpannedString {
        color(context.getResourceColor(R.attr.colorSecondary)) { append("● ") }
        append(this@withUnreadDot)
    }

    override fun onLongClick(view: View?): Boolean {
        super.onLongClick(view)
        val item = adapter.getItem(flexibleAdapterPosition) as? RecentMangaItem ?: return false
        return item.mch.history.id != null
    }

    private fun isDownloadShown(status: Download.State, isRead: Boolean): Boolean {
        val isInDevice = status !in Download.State.CHECKED..Download.State.NOT_DOWNLOADED
        return when (adapter.showDownloads) {
            RecentMangaAdapter.ShowRecentsDLs.None -> false
            RecentMangaAdapter.ShowRecentsDLs.OnlyUnread -> !isRead
            RecentMangaAdapter.ShowRecentsDLs.OnlyDownloaded -> isInDevice
            RecentMangaAdapter.ShowRecentsDLs.UnreadOrDownloaded -> !isRead || isInDevice
            RecentMangaAdapter.ShowRecentsDLs.All -> true
        }
    }

    private fun downloadsOf(item: RecentMangaItem): Int {
        if (item.mch.manga.isLocal()) return 0
        return item.downloadInfo.fold(item.status.ordinal) { sum, info ->
            val progress = if (info.status == Download.State.DOWNLOADING) info.progress + 1 else 0
            (sum * 31 + info.status.ordinal) * 31 + progress
        }
    }

    /** The rows kept ready off screen aren't told when their downloads go on */
    fun catchUp() {
        val item = adapter.getItem(flexibleAdapterPosition) as? RecentMangaItem ?: return
        if (shownDownloads == downloadsOf(item) || adapter.isSelected(flexibleAdapterPosition)) return
        notifyStatus(item.status, item.progress, item.chapter.read)
        item.groupChapters.forEach { chapter ->
            val info = item.downloadInfo.find { it.chapterId == chapter.id } ?: return@forEach
            notifySubStatus(chapter, info.status, info.progress, chapter.read)
        }
        bindGroup(item)
    }

    fun notifyStatus(status: Download.State, progress: Int, isRead: Boolean, animated: Boolean = false) {
        binding.downloadButton.downloadButton.setDownloadStatus(status, progress, animated)
        binding.downloadButton.downloadButton.isVisible = isSingle && isDownloadShown(status, isRead)
    }

    fun notifySubStatus(chapter: Chapter, status: Download.State, progress: Int, isRead: Boolean, animated: Boolean = false) {
        val downloadButton = binding.moreChaptersLayout.findViewWithTag<DownloadButton>(chapter.id) ?: return
        downloadButton.setDownloadStatus(status, progress, animated)
        downloadButton.isVisible = isDownloadShown(status, isRead)
    }

    override fun getFrontView(): View {
        return if (chapterId == null) {
            binding.mainView
        } else {
            binding.moreChaptersLayout.children.find { it.tag == "sub $chapterId" }
                ?: binding.mainView
        }
    }

    override fun getRearEndView(): View? {
        return if (chapterId == -1L) null else binding.endView
    }
}
