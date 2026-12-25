package eu.kanade.tachiyomi.ui.manga.chapter

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.animation.doOnEnd
import androidx.core.animation.doOnStart
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.marginEnd
import androidx.core.view.marginStart
import androidx.core.view.updateLayoutParams
import androidx.core.widget.TextViewCompat
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.databinding.ChaptersItemBinding
import eu.kanade.tachiyomi.databinding.ChaptersItemSwipeBinding
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.ui.manga.MangaDetailsAdapter
import eu.kanade.tachiyomi.util.chapter.ChapterUtil
import eu.kanade.tachiyomi.util.chapter.ChapterUtil.Companion.preferredChapterName
import eu.kanade.tachiyomi.util.isLocal
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.isInNightMode
import eu.kanade.tachiyomi.util.view.makeContainerShape
import yokai.i18n.MR
import yokai.util.lang.getString
import android.R as AR

class ChapterHolder(
    view: View,
    private val adapter: MangaDetailsAdapter,
) : BaseChapterHolder(view, adapter) {

    private val binding = ChaptersItemBinding.bind(view)
    private var localSource = false

    /** What's behind the row, which is only made once it's swiped */
    private var madeSwipeBinding: ChaptersItemSwipeBinding? = null
    private val swipeBinding get() = madeSwipeBinding ?: makeSwipeBinding()

    private var shownAccent: Int? = null
    private var shownPage: Int? = null
    private var shownStatus: Download.State? = null
    private var shownProgress = 0

    /** Whether it's a card, and whether its corners at the top and at the bottom are the ones of the group */
    private var currentShape: Triple<Boolean, Boolean, Boolean>? = null

    init {
        binding.downloadButton.downloadButton.setOnLongClickListener {
            adapter.delegate.startDownloadRange(flexibleAdapterPosition)
            true
        }
    }

    private fun makeSwipeBinding(): ChaptersItemSwipeBinding {
        val row = itemView as ViewGroup
        val swipeBinding = ChaptersItemSwipeBinding.inflate(LayoutInflater.from(row.context), row, false)
        row.addView(swipeBinding.root, 0)
        madeSwipeBinding = swipeBinding
        matchShapeOfCard(swipeBinding)
        setSwipeColors(swipeBinding)
        (adapter.getItem(flexibleAdapterPosition) as? ChapterItem)?.let { setSwipeIcons(swipeBinding, it) }
        return swipeBinding
    }

    private fun matchShapeOfCard(swipeBinding: ChaptersItemSwipeBinding) {
        val card = binding.chapterCard
        listOf(swipeBinding.startView, swipeBinding.endView).forEach {
            it.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                marginStart = card.marginStart
                marginEnd = card.marginEnd
            }
            it.shapeAppearanceModel = card.shapeAppearanceModel
        }
    }

    private fun setSwipeColors(swipeBinding: ChaptersItemSwipeBinding) {
        val accentColor = adapter.delegate.accentColor() ?: return
        swipeBinding.startView.setCardBackgroundColor(accentColor)
        swipeBinding.bookmark.imageTintList = ColorStateList.valueOf(
            itemView.context.getResourceColor(AR.attr.textColorPrimaryInverse),
        )
    }

    private fun setSwipeIcons(swipeBinding: ChaptersItemSwipeBinding, item: ChapterItem) {
        swipeBinding.read.setImageResource(
            if (item.read) R.drawable.ic_eye_off_24dp else R.drawable.ic_eye_24dp,
        )
        swipeBinding.bookmark.setImageResource(
            if (item.bookmark) R.drawable.ic_bookmark_off_24dp else R.drawable.ic_bookmark_24dp,
        )
    }

    fun bind(item: ChapterItem, manga: Manga) {
        val chapter = item.chapter
        val isLocked = item.isLocked
        itemView.transitionName = "details chapter ${chapter.id ?: 0L} transition"
        binding.chapterTitle.text =
            chapter.preferredChapterName(itemView.context, manga, adapter.preferences)

        binding.downloadButton.downloadButton.isVisible = !manga.isLocal() && !isLocked
        localSource = manga.isLocal()

        ChapterUtil.setTextViewForChapter(binding.chapterTitle, item, hideStatus = isLocked)

        ViewCompat.setStateDescription(
            itemView,
            if (isLocked) null else ChapterUtil.stateText(itemView.context, item),
        )

        val statuses = mutableListOf<String>()

        ChapterUtil.relativeDate(chapter)?.let { statuses.add(it) }

        val showPagesLeft = !chapter.read && chapter.last_page_read > 0 && !isLocked

        if (showPagesLeft) {
            statuses.add(
                itemView.context.getString(
                    MR.strings.page_x_of_y,
                    chapter.last_page_read + 1,
                    chapter.pages_left + chapter.last_page_read,
                ),
            )
        }

        if (chapter.scanlator?.isNotBlank() == true) {
            statuses.add(chapter.scanlator!!)
        }

        if (getFrontView().translationX == 0f) {
            madeSwipeBinding?.let { setSwipeIcons(it, item) }
        }
        ChapterUtil.setTextViewForChapter(
            binding.chapterScanlator,
            item,
            showBookmark = false,
            hideStatus = isLocked,
            isDetails = true,
        )
        binding.chapterScanlator.text = statuses.joinToString(" • ")

        notifyStatus(statusOf(item), item.isLocked, item.progress)
        resetFrontView()
        if (flexibleAdapterPosition == 1) {
            if (!adapter.hasShownSwipeTut.get()) showSlideAnimation()
        }
    }

    private fun showSlideAnimation() {
        val slide = 100f.dpToPx
        val animatorSet = AnimatorSet()
        val anim1 = slideAnimation(0f, slide)
        anim1.startDelay = 1000
        anim1.doOnStart { swipeBinding.startView.isVisible = true }
        val anim2 = slideAnimation(slide, -slide)
        anim2.duration = 600
        anim2.startDelay = 500
        anim2.addUpdateListener {
            if (swipeBinding.startView.isVisible && getFrontView().translationX <= 0) {
                swipeBinding.startView.isVisible = false
                swipeBinding.endView.isVisible = true
            }
        }
        val anim3 = slideAnimation(-slide, 0f)
        anim3.startDelay = 750
        animatorSet.playSequentially(anim1, anim2, anim3)
        animatorSet.doOnEnd { adapter.hasShownSwipeTut.set(true) }
        animatorSet.start()
    }

    private fun slideAnimation(from: Float, to: Float): ObjectAnimator {
        return ObjectAnimator.ofFloat(getFrontView(), View.TRANSLATION_X, from, to)
            .setDuration(300)
    }

    override fun getFrontView(): View {
        return binding.chapterCard
    }

    override fun getRearEndView(): View {
        return swipeBinding.endView
    }

    override fun getRearStartView(): View {
        return swipeBinding.startView
    }

    private fun resetFrontView() {
        if (getFrontView().translationX != 0f) {
            itemView.post {
                androidx.transition.TransitionManager.endTransitions(adapter.recyclerView)
                adapter.notifyItemChanged(flexibleAdapterPosition)
            }
        }
    }

    private fun statusOf(item: ChapterItem) =
        if (adapter.isSelected(flexibleAdapterPosition)) Download.State.CHECKED else item.status

    /** The rows kept ready off screen aren't told when the colors of the cover arrive, or when their download goes on */
    fun catchUp() {
        val item = adapter.getItem(flexibleAdapterPosition) as? ChapterItem ?: return
        val status = statusOf(item)
        val isUpToDate = shownAccent == adapter.delegate.accentColor() &&
            shownPage == adapter.delegate.pageBackgroundColor() &&
            shownStatus == status &&
            (status != Download.State.DOWNLOADING || shownProgress == item.progress)
        if (!isUpToDate) notifyStatus(status, item.isLocked, item.progress)
    }

    fun notifyStatus(status: Download.State, locked: Boolean, progress: Int, animated: Boolean = false) = with(
        binding.downloadButton.downloadButton,
    ) {
        shownAccent = adapter.delegate.accentColor()
        shownPage = adapter.delegate.pageBackgroundColor()
        shownStatus = status
        shownProgress = progress
        applyCardBackground()
        madeSwipeBinding?.let(::setSwipeColors)
        adapter.delegate.accentColor()?.let {
            TextViewCompat.setCompoundDrawableTintList(
                binding.chapterTitle,
                ColorStateList.valueOf(it),
            )
            accentColor = it
        }
        if (locked) {
            isVisible = false
            return@with
        }
        isVisible = !localSource
        setDownloadStatus(status, progress, animated)
    }

    fun setCorners(top: Boolean, bottom: Boolean) {
        val grouped = adapter.preferences.groupedChapterCards().get()
        // Most rows take the place of another one of the same shape
        val shape = Triple(grouped, top, bottom)
        if (shape == currentShape) return applyCardBackground()
        currentShape = shape

        val horizontalMargin = if (grouped) 10.dpToPx else 0
        val card = binding.chapterCard
        card.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            marginStart = horizontalMargin
            marginEnd = horizontalMargin
        }
        if (grouped) {
            card.shapeAppearanceModel = card.makeContainerShape(top, bottom, clipContentTo = binding.frontView)
            binding.frontView.setBackgroundResource(R.drawable.transparent_item_selector)
        } else {
            card.shapeAppearanceModel = card.shapeAppearanceModel.toBuilder().setAllCornerSizes(0f).build()
            binding.frontView.clipToOutline = false
            binding.frontView.setBackgroundResource(R.drawable.list_item_selector)
        }
        madeSwipeBinding?.let(::matchShapeOfCard)
        applyCardBackground()
    }

    private fun applyCardBackground() {
        if (!adapter.preferences.groupedChapterCards().get()) {
            binding.chapterCard.setCardBackgroundColor(Color.TRANSPARENT)
            binding.frontView.backgroundTintList =
                adapter.delegate.pageBackgroundColor()?.let { ColorStateList.valueOf(it) }
            return
        }
        binding.frontView.backgroundTintList = null
        adapter.delegate.accentColor()?.let {
            val context = binding.chapterCard.context
            val page = adapter.delegate.pageBackgroundColor() ?: context.getResourceColor(R.attr.background)
            binding.chapterCard.setCardBackgroundColor(adapter.chapterCardColor(it, page, context.isInNightMode()))
        }
    }
}
