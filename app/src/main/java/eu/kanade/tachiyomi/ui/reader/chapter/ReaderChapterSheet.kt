package eu.kanade.tachiyomi.ui.reader.chapter

import android.content.Context
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.mikepenz.fastadapter.FastAdapter
import com.mikepenz.fastadapter.adapters.ItemAdapter
import com.mikepenz.fastadapter.listeners.ClickEventHook
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.databinding.ReaderChaptersSheetBinding
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.dpToPxWithFont
import eu.kanade.tachiyomi.util.system.launchUI
import eu.kanade.tachiyomi.util.view.collapse
import eu.kanade.tachiyomi.util.view.expand
import eu.kanade.tachiyomi.util.view.isCollapsed
import eu.kanade.tachiyomi.util.view.isExpanded
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import yokai.i18n.MR
import yokai.util.lang.getString
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

class ReaderChapterSheet @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    LinearLayout(context, attrs) {

    var sheetBehavior: BottomSheetBehavior<View>? = null
    lateinit var viewModel: ReaderViewModel
    var adapter: FastAdapter<ReaderChapterItem>? = null
    private val itemAdapter = ItemAdapter<ReaderChapterItem>()
    var selectedChapterId = -1L

    var loadingPos = 0
    lateinit var binding: ReaderChaptersSheetBinding
    var lastScale = 1f

    override fun onFinishInflate() {
        super.onFinishInflate()
        binding = ReaderChaptersSheetBinding.bind(this)
    }

    fun setup(activity: ReaderActivity) {
        viewModel = activity.viewModel
        sheetBehavior = BottomSheetBehavior.from(this)
        val bar = activity.binding.readerBar
        binding.close.setOnClickListener { sheetBehavior?.collapse() }
        bar.chaptersButton.setOnClickListener {
            if (sheetBehavior.isExpanded()) {
                sheetBehavior?.collapse()
            } else {
                sheetBehavior?.expand()
            }
        }

        post {
            setOpenFraction(activity, if (sheetBehavior.isExpanded()) 1f else 0f)
            bar.chaptersButton.isSelected = sheetBehavior.isExpanded()
            bar.root.isInvisible = sheetBehavior?.state == BottomSheetBehavior.STATE_HIDDEN
            binding.chapterRecycler.isClickable = sheetBehavior.isExpanded()
            binding.chapterRecycler.isFocusable = sheetBehavior.isExpanded()
            val canShowNav = viewModel.getCurrentChapter()?.pages?.size ?: 1 > 1
            if (canShowNav) {
                activity.binding.readerNav.root.isVisible = sheetBehavior.isCollapsed()
            }
        }

        sheetBehavior?.addBottomSheetCallback(
            object : BottomSheetBehavior.BottomSheetCallback() {
                override fun onSlide(bottomSheet: View, progress: Float) {
                    binding.root.isVisible = true
                    bar.root.isVisible = true
                    // The icons stay in their place as the list opens, and leave along with the panel
                    bar.root.translationY = max(-progress, 0f) * (sheetBehavior?.peekHeight ?: 0)
                    setReveal(activity, progress)
                    setOpenFraction(activity, progress)
                    if (lastScale != 1f && scaleY != 1f) {
                        val scaleProgress = ((1f - progress) * (1f - lastScale)) + lastScale
                        scaleX = scaleProgress
                        scaleY = scaleProgress
                        for (i in 0 until childCount) {
                            val childView = getChildAt(i)
                            childView.scaleY = scaleProgress
                        }
                    }
                }

                override fun onStateChanged(p0: View, state: Int) {
                    val canShowNav = (viewModel.getCurrentChapter()?.pages?.size ?: 1) > 1
                    when (state) {
                        BottomSheetBehavior.STATE_COLLAPSED, BottomSheetBehavior.STATE_EXPANDED ->
                            setReveal(activity, 0f)

                        BottomSheetBehavior.STATE_HIDDEN -> setReveal(activity, -1f)
                    }
                    bar.root.isInvisible = state == BottomSheetBehavior.STATE_HIDDEN
                    bar.chaptersButton.isSelected = state == BottomSheetBehavior.STATE_EXPANDED
                    if (state == BottomSheetBehavior.STATE_COLLAPSED) {
                        sheetBehavior?.isHideable = false
                        bar.root.translationY = 0f
                        setOpenFraction(activity, 0f)
                        (binding.chapterRecycler.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(
                            adapter?.getPosition(viewModel.getCurrentChapter()?.chapter?.id ?: 0L)
                                ?: 0,
                            binding.chapterRecycler.height / 2 - 30.dpToPxWithFont,
                        )
                        if (canShowNav) {
                            activity.binding.readerNav.root.isVisible = true
                        }
                    }
                    if (state == BottomSheetBehavior.STATE_DRAGGING || state == BottomSheetBehavior.STATE_SETTLING) {
                        showProgress()
                        if (canShowNav) {
                            activity.binding.readerNav.root.isVisible = true
                        }
                    }
                    if (state == BottomSheetBehavior.STATE_EXPANDED) {
                        if (canShowNav) {
                            activity.binding.readerNav.root.isInvisible = true
                        }
                        setOpenFraction(activity, 1f)
                    }
                    if (state == BottomSheetBehavior.STATE_HIDDEN) {
                        setOpenFraction(activity, -1f)
                        if (canShowNav) {
                            activity.binding.readerNav.root.isInvisible = true
                        }
                        binding.root.isInvisible = true
                    } else if (binding.root.isVisible) {
                        binding.root.isVisible = true
                    }
                    binding.chapterRecycler.isClickable =
                        state == BottomSheetBehavior.STATE_EXPANDED
                    binding.chapterRecycler.isFocusable =
                        state == BottomSheetBehavior.STATE_EXPANDED
                    activity.reEnableBackPressedCallBack()

                    if ((
                            state == BottomSheetBehavior.STATE_COLLAPSED ||
                                state == BottomSheetBehavior.STATE_EXPANDED ||
                                state == BottomSheetBehavior.STATE_HIDDEN
                            ) &&
                        scaleY != 1f
                    ) {
                        scaleX = 1f
                        scaleY = 1f
                        pivotY = 0f
                        translationX = 0f
                        for (i in 0 until childCount) {
                            val childView = getChildAt(i)
                            childView.scaleY = 1f
                        }
                        lastScale = 1f
                    }
                }
            },
        )

        adapter = FastAdapter.with(itemAdapter)
        binding.chapterRecycler.adapter = adapter
        adapter?.onClickListener = { _, _, item, position ->
            if (!sheetBehavior.isExpanded() || activity.isLoading) {
                false
            } else {
                if (item.chapter.id != viewModel.getCurrentChapter()?.chapter?.id) {
                    activity.binding.readerNav.leftChapter.isInvisible = true
                    activity.binding.readerNav.rightChapter.isInvisible = true
                    activity.isScrollingThroughPagesOrChapters = true

                    loadingPos = position
                    rowAt(position)?.setLoading(true)
                    activity.lifecycleScope.launch {
                        activity.loadChapter(item.chapter)
                    }
                }
                true
            }
        }
        adapter?.onLongClickListener = { _, _, item, _ ->
            if (!sheetBehavior.isExpanded() || activity.isLoading) {
                false
            } else {
                refreshList(saving = viewModel.toggleRead(item.chapter))
                true
            }
        }
        adapter?.addEventHook(
            object : ClickEventHook<ReaderChapterItem>() {
                override fun onBind(viewHolder: RecyclerView.ViewHolder): View? {
                    return if (viewHolder is ReaderChapterItem.ViewHolder) {
                        viewHolder.binding.bookmarkButton
                    } else {
                        null
                    }
                }

                override fun onClick(
                    v: View,
                    position: Int,
                    fastAdapter: FastAdapter<ReaderChapterItem>,
                    item: ReaderChapterItem,
                ) {
                    if (!activity.isLoading && sheetBehavior.isExpanded()) {
                        // A row that looks the same keeps the item it was made with, which may be behind on its progress
                        val current = fastAdapter.getItem(position) ?: item
                        refreshList(saving = viewModel.toggleBookmark(current.chapter))
                    }
                }
            },
        )

        binding.chapterRecycler.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    super.onScrollStateChanged(recyclerView, newState)
                    if (newState == RecyclerView.SCROLL_STATE_IDLE ||
                        newState == RecyclerView.SCROLL_STATE_SETTLING
                    ) {
                        sheetBehavior?.isDraggable = true
                    } else {
                        sheetBehavior?.isDraggable = !recyclerView.canScrollVertically(-1)
                    }
                }
            },
        )

        binding.chapterRecycler.layoutManager = LinearLayoutManager(context)
        refreshList()
    }

    private fun setReveal(activity: ReaderActivity, fraction: Float) = activity.binding.run {
        readerPanel.setReveal(fraction, if (readerNav.pageSeekbar.isVertical) 0 else navLayout.height)
    }

    /**
     * Follows the panel as it goes from hidden (-1) to closed (0) and to open (1). The seekbar leaves
     * first, into the panel, and the list then rises into the room made for it.
     */
    private fun setOpenFraction(activity: ReaderActivity, fraction: Float) {
        if (fraction.isNaN()) return
        val nav = activity.binding.readerNav
        // Goes down along with the panel as it hides, unless it's on a side of the screen
        val sunk = if (nav.pageSeekbar.isVertical) 0f else max(-fraction, 0f)
        val shown = 1f - (abs(fraction + sunk) / SEEKBAR_LEAVES_BY).coerceIn(0f, 1f)
        nav.root.run {
            alpha = shown
            scaleX = 0.92f + 0.08f * shown
            scaleY = scaleX
            translationY = (1f - shown) * 16.dpToPx
        }

        val open = ((fraction - LIST_ENTERS_AT) / (1f - LIST_ENTERS_AT)).coerceIn(0f, 1f)
        val rise = (1f - open) * 24.dpToPx
        binding.header.alpha = open
        binding.header.translationY = rise / 2
        binding.chapterRecycler.alpha = open
        binding.chapterRecycler.translationY = rise
        binding.barDivider.alpha = open

        // What's still below the panel is behind the icons, which have no background to cover it
        val hidden = max(bottom - activity.binding.readerPanel.height, 0)
        binding.barDivider.translationY = -hidden.toFloat()
        binding.chapterRecycler.run {
            clipBounds = Rect(0, 0, width, max((height - hidden - rise).roundToInt(), 0)).takeIf { open < 1f }
        }
    }

    /** Updates the page of the current chapter, which changes without the list being loaded again */
    private fun showProgress() {
        val position = itemAdapter.adapterItems.indexOfFirst { it.isCurrent }
        val item = itemAdapter.adapterItems.getOrNull(position) ?: return
        val slider = (context as? ReaderActivity)?.binding?.readerNav?.pageSeekbar ?: return
        val total = viewModel.getCurrentChapter()?.pages?.size
        val text = total?.let { context.getString(MR.strings.page_x_of_y, slider.value.roundToInt() + 1, it) }
        if (item.progressText == text) return
        item.progressText = text
        adapter?.notifyItemChanged(position, Unit)
    }

    fun resetChapter() {
        rowAt(loadingPos)?.setLoading(false)
    }

    private fun rowAt(position: Int) =
        binding.chapterRecycler.findViewHolderForAdapterPosition(position) as? ReaderChapterItem.ViewHolder

    /** @param saving what has to be in the database first, or the list could still show how it was before */
    fun refreshList(saving: Job? = null) {
        launchUI {
            saving?.join()
            val chapters = viewModel.getChapters()

            selectedChapterId = chapters.find { it.isCurrent }?.chapter?.id ?: -1L
            itemAdapter.set(chapters, true, ReaderChapterDiff(itemAdapter.adapterItems.toList(), chapters))
            showProgress()

            (binding.chapterRecycler.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(
                adapter?.getPosition(viewModel.getCurrentChapter()?.chapter?.id ?: 0L) ?: 0,
                binding.chapterRecycler.height / 2 - 30.dpToPxWithFont,
            )
        }
    }

    companion object {
        /** How far open, or closed, the panel is once the seekbar is gone */
        private const val SEEKBAR_LEAVES_BY = 0.45f

        /** How far open the panel is once there's room for its title above the icons */
        private const val LIST_ENTERS_AT = 0.15f
    }
}
