package eu.kanade.tachiyomi.ui.base

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.ViewPropertyAnimator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.math.MathUtils
import androidx.core.view.ScrollingView
import androidx.core.view.doOnLayout
import androidx.core.view.doOnPreDraw
import androidx.core.view.isGone
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.view.marginTop
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.view.updatePaddingRelative
import androidx.core.widget.TextViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.bluelinelabs.conductor.Controller
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.card.MaterialCardView
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.ui.main.FloatingSearchInterface
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.main.RootSearchInterface
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.isTablet
import eu.kanade.tachiyomi.util.view.backgroundColor
import eu.kanade.tachiyomi.util.view.isControllerVisible
import eu.kanade.tachiyomi.util.view.setTextColorAlpha
import eu.kanade.tachiyomi.widget.StatefulNestedScrollView
import uy.kohesive.injekt.injectLazy
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import android.R as AR

class ExpandedAppBarLayout@JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AppBarLayout(context, attrs) {

    var searchToolbar: FloatingToolbar? = null
    var cardFrame: FrameLayout? = null
    private var cardView: MaterialCardView? = null
    private var cardShadowAnimator: ValueAnimator? = null
    private var showingCardShadow = false
    var mainToolbar: CenteredToolbar? = null
    var bigTitleView: TextView? = null
    val preferences: PreferencesHelper by injectLazy()
    var bigView: View? = null
    var imageView: ImageView? = null
    var imageLayout: FrameLayout? = null
    private var tabsFrameLayout: FrameLayout? = null
    private var tabsSearch: View? = null
    var mainActivity: MainActivity? = null
    private var isExtraSmall = false
    val useLargeToolbar: Boolean
        get() = preferences.useLargeToolbar().get() && !isExtraSmall

    var compactSearchMode = false

    /** From 0, with the page at its top, to 1 once its content goes under the bar */
    var lift = 0f

    /** Defines how the toolbar layout should be */
    private var toolbarMode = ToolbarState.EXPANDED
        set(value) {
            field = value
            if (value == ToolbarState.SEARCH_ONLY) {
                mainToolbar?.isGone = true
            } else if (value == ToolbarState.COMPACT) {
                mainToolbar?.alpha = 1f
                mainToolbar?.isVisible = true
            }
            if (value != ToolbarState.EXPANDED) {
                mainToolbar?.translationY = 0f
                y = 0f
            }
        }
    var useTabsInPreLayout = false
    var yAnimator: ViewPropertyAnimator? = null

    /**
     * used to ignore updates to y
     *
     * use only on controller.onViewCreated that asynchronously loads the first set of items
     * and make false once the recycler has items
     */
    var lockYPos = false

    /** A value used to determine the offset needed for a recycler to land just under the smaller toolbar */
    val toolbarDistanceToTop: Int
        get() {
            val tabHeight = if (tabsFrameLayout?.isVisible == true) TAB_BAR_HEIGHT.dpToPx else 0
            return paddingTop - (mainToolbar?.height ?: 0) - tabHeight
        }

    /** A value used to determine the offset needed for a appbar's y to show only the smaller toolbar */
    val yNeededForSmallToolbar: Int
        get() {
            if (toolbarMode != ToolbarState.EXPANDED) return 0
            val tabHeight = if (tabsFrameLayout?.isVisible == true) TAB_BAR_HEIGHT.dpToPx else 0
            return -preLayoutHeight + (mainToolbar?.height ?: 0) + tabHeight
        }

    val attrToolbarHeight: Int = let {
        val attrsArray = intArrayOf(R.attr.mainActionBarSize)
        val array = it.context.obtainStyledAttributes(attrsArray)
        val height = array.getDimensionPixelSize(0, 0)
        array.recycle()
        height
    }

    val preLayoutHeight: Int
        get() = getEstimatedLayout(
            cardFrame?.isVisible == true && toolbarMode == ToolbarState.EXPANDED,
            useTabsInPreLayout,
            toolbarMode == ToolbarState.EXPANDED,
        )

    private val preLayoutHeightWhileSearching: Int
        get() = getEstimatedLayout(
            cardFrame?.isVisible == true && toolbarMode == ToolbarState.EXPANDED,
            useTabsInPreLayout,
            toolbarMode == ToolbarState.EXPANDED,
            true,
        )

    private var dontFullyHideToolbar = false

    /** Small toolbar height + top system insets, same size as a collapsed appbar */
    private val compactAppBarHeight: Float
        get() {
            val appBarHeight = if (mainToolbar?.height ?: 0 > 0) {
                mainToolbar?.height ?: 0
            } else {
                attrToolbarHeight
            }
            return (appBarHeight + paddingTop).toFloat()
        }

    /** Used to restrain how far up the app bar can go up. Tablets stop at the smaller toolbar */
    private val minTabletHeight: Int
        get() {
            val tabHeight = if (tabsFrameLayout?.isVisible == true) TAB_BAR_HEIGHT.dpToPx else 0
            return if (context.isTablet() || (compactSearchMode && toolbarMode == ToolbarState.EXPANDED)) {
                (mainToolbar?.height ?: 0) + paddingTop + tabHeight
            } else if (keepsTabs) {
                paddingTop + tabHeight
            } else {
                0
            }
        }

    /** A part of the bar never scrolls away. Without the clock, the room above it would be left empty */
    val staysBelowClock: Boolean
        get() = minTabletHeight > 0

    /** The tabs stay in sight, below the status bar, when everything else is scrolled away */
    private val keepsTabs: Boolean
        get() = tabsFrameLayout?.isVisible == true && !context.isTablet() && !compactSearchMode

    /** Offers the search next to the tabs, for when its own bar is scrolled away */
    private fun updateTabsSearch() {
        val tabsSearch = tabsSearch ?: return
        val isNeeded = keepsTabs && cardFrame?.isVisible == true && cardView?.alpha == 0f
        if (tabsSearch.isVisible == isNeeded) return
        // Animating the bounds instead would leave the tabs with their old size when it's interrupted
        tabsSearch.isVisible = isNeeded
        if (isNeeded) {
            tabsSearch.alpha = 0f
            tabsSearch.animate().alpha(1f).setDuration(150L)
        }
    }

    enum class ToolbarState {
        EXPANDED,
        COMPACT,
        SEARCH_ONLY,
    }

    fun setToolbarModeBy(controller: Controller?, useSmall: Boolean? = null) {
        toolbarMode = if (useSmall ?: !useLargeToolbar) {
            when {
                controller is FloatingSearchInterface && controller.showFloatingBar() -> {
                    ToolbarState.SEARCH_ONLY
                }

                else -> ToolbarState.COMPACT
            }
        } else {
            when (controller) {
                is SmallToolbarInterface -> {
                    if (controller is FloatingSearchInterface && controller.showFloatingBar()) {
                        ToolbarState.SEARCH_ONLY
                    } else {
                        ToolbarState.COMPACT
                    }
                }

                else -> ToolbarState.EXPANDED
            }
        }
        placeBigTitle(besideActions = controller is RootSearchInterface)
        animateCardShadow(mainActivity?.currentToolbar == searchToolbar && tabsFrameLayout?.isVisible != true)
    }

    /** The main pages have no back button, so their title can share a row with the actions */
    private fun placeBigTitle(besideActions: Boolean) {
        val bigTitleView = bigTitleView ?: return
        val bigView = bigView ?: return
        isTitleBesideActions = besideActions
        val top = bigViewMargin(besideActions)
        if (bigView.marginTop == top) return
        bigView.updateLayoutParams<MarginLayoutParams> { topMargin = top }
        bigView.updatePadding(bottom = bigViewPadding(besideActions))
        bigTitleView.updateLayoutParams<MarginLayoutParams> { topMargin = bigTitleMargin(besideActions) }
        bigTitleView.updatePaddingRelative(end = (if (besideActions) 104 else 12).dpToPx)
    }

    private var isTitleBesideActions = false

    private fun bigViewMargin(besideActions: Boolean): Int {
        if (!besideActions) return 0
        return ((attrToolbarHeight - (bigTitleView?.lineHeight ?: 0)) / 2).coerceAtLeast(0) - attrToolbarHeight
    }

    private fun bigViewPadding(besideActions: Boolean) = (if (besideActions) 16 else 12).dpToPx

    private fun bigTitleMargin(besideActions: Boolean) = if (besideActions) 0 else 12.dpToPx

    /** Animates the search toolbar's card shadow in/out depending on if it's floating alone. */
    private fun animateCardShadow(showShadow: Boolean) {
        if (showShadow == showingCardShadow) return
        showingCardShadow = showShadow
        val cardView = cardView ?: return
        val target = if (showShadow) 4f.dpToPx else 0f
        cardShadowAnimator?.cancel()
        cardShadowAnimator = ValueAnimator.ofFloat(cardView.cardElevation, target).apply {
            duration = 150L
            addUpdateListener { cardView.cardElevation = it.animatedValue as Float }
            start()
        }
    }

    fun hideBigView(useSmall: Boolean, force: Boolean? = null, setTitleAlpha: Boolean = true) {
        val useSmallAnyway = force ?: (useSmall || !useLargeToolbar)
        bigView?.isGone = useSmallAnyway
        if (useSmallAnyway) {
            mainToolbar?.backgroundColor = null
            if (!setTitleAlpha) return
            mainToolbar?.toolbarTitle?.setTextColorAlpha(255)
        }
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        bigTitleView = findViewById(R.id.big_title)
        searchToolbar = findViewById(R.id.search_toolbar)
        cardView = findViewById(R.id.card_view)
        mainToolbar = findViewById(R.id.toolbar)
        bigView = findViewById(R.id.big_toolbar)
        cardFrame = findViewById(R.id.card_frame)
        tabsFrameLayout = findViewById(R.id.tabs_frame_layout)
        tabsSearch = findViewById(R.id.tabs_search)
        imageView = findViewById(R.id.big_icon)
        imageLayout = findViewById(R.id.big_icon_layout)
        shrinkAppBarIfNeeded(resources.configuration)
    }

    fun setTitle(title: CharSequence?, setBigTitle: Boolean) {
        if (setBigTitle) {
            bigTitleView?.text = title
        }
        mainToolbar?.title = title
    }

    override fun setTranslationY(translationY: Float) {
        if (lockYPos) return
        val realHeight = (preLayoutHeightWhileSearching + paddingTop).toFloat()
        val newY = if (dontFullyHideToolbar && !useLargeToolbar) {
            0f
        } else {
            MathUtils.clamp(
                translationY,
                -realHeight + (if (context.isTablet() || keepsTabs) minTabletHeight else 0),
                if (compactSearchMode &&
                    toolbarMode == ToolbarState.EXPANDED
                ) {
                    -realHeight + top + minTabletHeight
                } else {
                    0f
                },
            )
        }
        super.setTranslationY(newY)
        fadeSearchBar()
        updateTabsSearch()
    }

    /** The search bar goes under the status bar as it scrolls away, and can stay there. It can't show through it */
    private fun fadeSearchBar() {
        val cardFrame = cardFrame ?: return
        val hidden = paddingTop - cardFrame.top - translationY
        cardView?.alpha =
            if (cardFrame.height == 0) 1f else MathUtils.clamp(1f - 2.5f * hidden / cardFrame.height, 0f, 1f)
    }

    /** @param besideActions where the title goes on the page to measure for, which may not be the one shown yet */
    fun getEstimatedLayout(
        includeSearchToolbar: Boolean,
        includeTabs: Boolean,
        includeLargeToolbar: Boolean,
        ignoreSearch: Boolean = false,
        besideActions: Boolean = isTitleBesideActions,
    ): Int {
        val hasLargeToolbar = includeLargeToolbar && useLargeToolbar && (!compactSearchMode || ignoreSearch)
        val appBarHeight = attrToolbarHeight * (if (includeSearchToolbar && hasLargeToolbar) 2 else 1)
        val widthMeasureSpec = MeasureSpec.makeMeasureSpec(resources.displayMetrics.widthPixels, MeasureSpec.AT_MOST)
        val heightMeasureSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        bigTitleView?.measure(widthMeasureSpec, heightMeasureSpec)
        val textHeight = max(bigTitleView?.height ?: 0, bigTitleView?.measuredHeight ?: 0) +
            bigTitleMargin(besideActions) + bigViewPadding(besideActions) + bigViewMargin(besideActions)
        return appBarHeight + (if (hasLargeToolbar) textHeight else 0) +
            if (includeTabs) 48.dpToPx else 0
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        shrinkAppBarIfNeeded(newConfig)
    }

    /**
     * For smaller devices, update the big view (with the large title) to be a smaller font and
     * less padding
     */
    private fun shrinkAppBarIfNeeded(config: Configuration?) {
        config ?: return
        dontFullyHideToolbar = config.smallestScreenWidthDp > 600
        val wasExtraSmall = isExtraSmall
        isExtraSmall = false
        if (config.screenHeightDp < 600) {
            val bigTitleView = bigTitleView ?: return
            isExtraSmall = config.screenWidthDp < 720
            if (isExtraSmall) {
                if (isExtraSmall != wasExtraSmall) {
                    mainActivity?.refreshToolbarMode()
                }
                return
            }
            val attrs = intArrayOf(R.attr.textAppearanceHeadlineMedium)
            val ta = context.obtainStyledAttributes(attrs)
            val resId = ta.getResourceId(0, 0)
            ta.recycle()
            TextViewCompat.setTextAppearance(bigTitleView, resId)
            // The style above brings its own weight
            bigTitleView.setTypeface(bigTitleView.typeface, Typeface.BOLD)
            bigTitleView.setTextColor(context.getResourceColor(R.attr.actionBarTintColor))
            bigTitleView.updateLayoutParams<MarginLayoutParams> {
                topMargin = 12.dpToPx
            }
            imageView?.updateLayoutParams<MarginLayoutParams> {
                height = 48.dpToPx
                width = 48.dpToPx
            }
            imageLayout?.updateLayoutParams<MarginLayoutParams> {
                height = 48.dpToPx
            }
        }
        if (isExtraSmall != wasExtraSmall) {
            mainActivity?.refreshToolbarMode()
        }
    }

    /**
     * Update the views in appbar based on its current Y position
     *
     * @param recyclerOrNested used to determine how far it has scrolled down, if it has not scrolled
     * past the app bar's height, match the Y to the recyclerView's offset
     * @param cancelAnim if true, cancel the current snap animation
     */
    fun updateAppBarAfterY(scrollView: ScrollingView?, cancelAnim: Boolean = true) {
        if (cancelAnim) {
            yAnimator?.cancel()
        }
        if (lockYPos) return
        if (!isLaidOut) {
            // The sizes below are not known yet, and an empty list never scrolls to correct what comes out of them
            doOnLayout {
                doOnPreDraw {
                    // Asked for before the lock
                    val wasLocked = lockYPos
                    lockYPos = false
                    updateAppBarAfterY(scrollView, cancelAnim)
                    lockYPos = wasLocked
                }
            }
            return
        }
        val offset = scrollView?.computeVerticalScrollOffset() ?: 0
        val bigHeight = bigView?.let { it.height + it.marginTop } ?: 0
        val realHeight = preLayoutHeightWhileSearching + paddingTop
        val tabHeight = if (tabsFrameLayout?.isVisible == true) TAB_BAR_HEIGHT.dpToPx else 0
        val shortH = if (toolbarMode != ToolbarState.EXPANDED || compactSearchMode) 0f else compactAppBarHeight
        val smallHeight = -realHeight + shortH + tabHeight
        val newY = when {
            // for smaller devices, when search is active, we want to shrink the app bar and never
            // extend it pass the compact state
            toolbarMode == ToolbarState.EXPANDED && compactSearchMode -> {
                MathUtils.clamp(
                    translationY,
                    -realHeight.toFloat() + top + if (context.isTablet()) minTabletHeight else 0,
                    -realHeight.toFloat() + top + minTabletHeight,
                )
            }

            // for regular compact modes, no need to clamp, setTranslationY will take care of it
            toolbarMode != ToolbarState.EXPANDED -> {
                translationY
            }

            // if the recycler hasn't scrolled past the app bars height...
            offset < realHeight - shortH - tabHeight -> {
                -offset.toFloat()
            }

            else -> {
                MathUtils.clamp(
                    translationY,
                    -realHeight.toFloat() + top + minTabletHeight,
                    max(
                        smallHeight,
                        if (offset > realHeight - shortH - tabHeight) {
                            smallHeight
                        } else {
                            min(
                                -offset.toFloat(),
                                0f,
                            )
                        },
                    ) + top.toFloat(),
                )
            }
        }

        translationY = newY
        mainToolbar?.let { mainToolbar ->
            mainToolbar.translationY = when {
                toolbarMode != ToolbarState.EXPANDED -> 0f
                -newY <= bigHeight -> max(-newY, 0f)
                else -> bigHeight.toFloat()
            }
        }
        if (toolbarMode != ToolbarState.EXPANDED || compactSearchMode) {
            if (compactSearchMode && toolbarMode == ToolbarState.EXPANDED) {
                bigView?.alpha = 0f
                mainToolbar?.alpha = 0f
                cardFrame?.backgroundColor = null
            } else {
                mainToolbar?.let { it.alpha = alphaAboveClock(it) }
            }
            useSearchToolbarForMenu(compactSearchMode || offset > realHeight - shortH - tabHeight)
            return
        }
        // If toolbar is expanded, we want to fade out the big view, then later the main toolbar
        val alpha =
            (bigHeight + newY * 2) / (bigHeight) + 0.45f // (realHeight.toFloat() + newY * 5) / realHeight.toFloat() + .33f
        bigView?.alpha = MathUtils.clamp(if (alpha.isNaN()) 1f else alpha, 0f, 1f)
        val toolbarTextView = mainToolbar?.toolbarTitle ?: return
        toolbarTextView.setTextColorAlpha(
            (
                MathUtils.clamp(
                    (1 - ((if (alpha.isNaN()) 1f else alpha) + 0.95f)) * 2,
                    0f,
                    1f,
                ) * 255
                ).roundToInt(),
        )
        val mainToolbar = mainToolbar ?: return
        mainToolbar.alpha = alphaAboveClock(mainToolbar)
        val mainActivity = mainActivity ?: return
        val useSearchToolbar = mainToolbar.alpha <= 0.025f
        val idle = RecyclerView.SCROLL_STATE_IDLE
        val state = when (scrollView) {
            is RecyclerView -> scrollView.scrollState
            is StatefulNestedScrollView -> if (scrollView.hasStopped) idle else RecyclerView.SCROLL_STATE_DRAGGING
            else -> idle
        }
        if (if (useSearchToolbar) {
                -y >= height || (state <= idle) || context.isTablet() || keepsTabs
            } else {
                mainActivity.currentToolbar == searchToolbar
            }
        ) {
            useSearchToolbarForMenu(useSearchToolbar)
        }
    }

    /**
     * Fades the toolbar out before it gets to the clock. A bit of it is left below the status bar once the search bar
     * is at the top, which can't be seen through it.
     */
    private fun alphaAboveClock(toolbar: View): Float {
        if (toolbar.height == 0) return 1f
        val shownPart = (toolbar.bottom + toolbar.translationY + y - paddingTop) / toolbar.height
        return MathUtils.clamp((shownPart - 0.2f) / 0.8f, 0f, 1f)
    }

    /**
     * Snap Appbar to hide the entire appbar or show the smaller toolbar
     *
     * Only snaps if the [scrollView] has scrolled farther than the current app bar's height
     * @param callback closure updates along with snapping the appbar, use if something needs to
     * update alongside the appbar
     */
    fun snapAppBarY(controller: Controller?, scrollView: ScrollingView, callback: (() -> Unit)?): Float {
        val halfWay = compactAppBarHeight / 2
        val shortAnimationDuration = resources?.getInteger(
            if (toolbarMode != ToolbarState.EXPANDED) {
                AR.integer.config_shortAnimTime
            } else {
                AR.integer.config_longAnimTime
            },
        ) ?: 0
        val realHeight = preLayoutHeightWhileSearching + paddingTop
        val hiddenHeight = realHeight - if (keepsTabs) minTabletHeight else 0
        val closerToTop = abs(y) > hiddenHeight - if (keepsTabs) (mainToolbar?.height ?: 0) / 2f else halfWay
        val atTop = !(scrollView as View).canScrollVertically(-1)
        val shortH =
            if (toolbarMode != ToolbarState.EXPANDED || compactSearchMode) 0f else compactAppBarHeight
        val lastY = if (closerToTop && !atTop) {
            if (keepsTabs) -hiddenHeight.toFloat() else -height.toFloat()
        } else {
            shortH
        }

        val onFirstItem = scrollView.computeVerticalScrollOffset() < realHeight - shortH

        return if (!onFirstItem) {
            yAnimator = animate().y(lastY)
                .setDuration(shortAnimationDuration.toLong())
            yAnimator?.setUpdateListener {
                if (controller?.isControllerVisible == true) {
                    updateAppBarAfterY(scrollView, false)
                    callback?.invoke()
                }
            }
            yAnimator?.start()
            // The bar comes back, and so does the clock above it
            if (!closerToTop) mainActivity?.statusBar?.show()
            useSearchToolbarForMenu(true)
            lastY
        } else {
            val isToolbarGone = (mainToolbar?.alpha ?: 0f) <= 0f
            useSearchToolbarForMenu(isToolbarGone)
            // Only the search bar is left, and it's below the clock
            if (isToolbarGone && toolbarMode == ToolbarState.EXPANDED) mainActivity?.statusBar?.show()
            // What's too short to scroll the toolbar away would leave it half faded. The clock is hidden by then,
            // unless a part of the bar stays below it
            if (!isToolbarGone && !staysBelowClock && !scrollView.canScrollVertically(1)) mainToolbar?.animate()?.alpha(1f)
            y
        }
    }

    fun useSearchToolbarForMenu(showCardTB: Boolean) {
        val mainActivity = mainActivity ?: return
        if (lockYPos) return
        if ((showCardTB || toolbarMode == ToolbarState.SEARCH_ONLY) && cardFrame?.isVisible == true) {
            if (mainActivity.currentToolbar != searchToolbar) {
                mainActivity.setFloatingToolbar(true, showSearchAnyway = true)
            } else {
                mainActivity.setSearchTBMenuIfInvalid()
            }
            if (mainActivity.currentToolbar == searchToolbar) {
                if (toolbarMode == ToolbarState.EXPANDED) {
                    mainToolbar?.isInvisible = true
                }
                mainToolbar?.backgroundColor = null
                cardFrame?.backgroundColor = null
            }
        } else {
            if (mainActivity.currentToolbar != mainToolbar) {
                mainActivity.setFloatingToolbar(false, showSearchAnyway = true)
            }
            if (toolbarMode == ToolbarState.EXPANDED) {
                mainToolbar?.isInvisible = false
            }
            if (tabsFrameLayout?.isVisible == false) {
                cardFrame?.backgroundColor = mainActivity.getResourceColor(R.attr.colorSurface)
            } else {
                cardFrame?.backgroundColor = null
            }
        }
        animateCardShadow(mainActivity.currentToolbar == searchToolbar && tabsFrameLayout?.isVisible != true)
    }
}

/** In dp, with its margins. Has to match tabs_card, in the layout of the main activity */
const val TAB_BAR_HEIGHT = 52

interface SmallToolbarInterface
