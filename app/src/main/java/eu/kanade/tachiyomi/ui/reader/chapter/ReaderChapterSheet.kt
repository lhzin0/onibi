package eu.kanade.tachiyomi.ui.reader.chapter

import android.content.Context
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
import eu.kanade.tachiyomi.util.system.launchUI
import eu.kanade.tachiyomi.util.view.collapse
import eu.kanade.tachiyomi.util.view.expand
import eu.kanade.tachiyomi.util.view.isCollapsed
import eu.kanade.tachiyomi.util.view.isExpanded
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
            setOpenFraction(if (sheetBehavior.isExpanded()) 1f else 0f)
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
                    activity.binding.readerNav.root.alpha = (1 - abs(progress)).coerceIn(0f, 1f)
                    activity.binding.readerPanel.setReveal(progress)
                    setOpenFraction(max(progress, 0f))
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
                            activity.binding.readerPanel.setReveal(0f)

                        BottomSheetBehavior.STATE_HIDDEN -> activity.binding.readerPanel.setReveal(-1f)
                    }
                    bar.root.isInvisible = state == BottomSheetBehavior.STATE_HIDDEN
                    bar.chaptersButton.isSelected = state == BottomSheetBehavior.STATE_EXPANDED
                    if (state == BottomSheetBehavior.STATE_COLLAPSED) {
                        sheetBehavior?.isHideable = false
                        bar.root.translationY = 0f
                        setOpenFraction(0f)
                        (binding.chapterRecycler.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(
                            adapter?.getPosition(viewModel.getCurrentChapter()?.chapter?.id ?: 0L)
                                ?: 0,
                            binding.chapterRecycler.height / 2 - 30.dpToPx,
                        )
                        if (canShowNav) {
                            activity.binding.readerNav.root.isVisible = true
                        }
                        activity.binding.readerNav.root.alpha = 1f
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
                        activity.binding.readerNav.root.alpha = 0f
                        setOpenFraction(1f)
                    }
                    if (state == BottomSheetBehavior.STATE_HIDDEN) {
                        activity.binding.readerNav.root.alpha = 0f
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
                    val itemView = (
                        binding.chapterRecycler.findViewHolderForAdapterPosition(
                            position,
                        ) as? ReaderChapterItem.ViewHolder
                        )?.binding
                    itemView?.bookmarkImage?.isVisible = false
                    itemView?.progress?.isVisible = true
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
                viewModel.toggleRead(item.chapter)
                refreshList()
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
                        viewModel.toggleBookmark(item.chapter)
                        refreshList()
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

    private fun setOpenFraction(fraction: Float) {
        binding.header.alpha = fraction
        binding.chapterRecycler.alpha = fraction
        binding.barDivider.alpha = fraction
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
        adapter?.notifyItemChanged(position)
    }

    fun resetChapter() {
        val itemView = (
            binding.chapterRecycler.findViewHolderForAdapterPosition(
                loadingPos,
            ) as? ReaderChapterItem.ViewHolder
            )?.binding
        itemView?.bookmarkImage?.isVisible = true
        itemView?.progress?.isVisible = false
    }

    fun refreshList() {
        launchUI {
            val chapters = viewModel.getChapters()

            selectedChapterId = chapters.find { it.isCurrent }?.chapter?.id ?: -1L
            itemAdapter.clear()
            itemAdapter.add(chapters)
            showProgress()

            (binding.chapterRecycler.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(
                adapter?.getPosition(viewModel.getCurrentChapter()?.chapter?.id ?: 0L) ?: 0,
                binding.chapterRecycler.height / 2 - 30.dpToPx,
            )
        }
    }
}
