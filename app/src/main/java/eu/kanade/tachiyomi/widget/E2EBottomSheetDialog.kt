package eu.kanade.tachiyomi.widget

import android.app.Activity
import android.graphics.Outline
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat.Type.systemBars
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.rootWindowInsetsCompat
import kotlin.math.max
import kotlin.math.min

/**
 * Edge to Edge BottomSheetDialog shown as a card floating above the system bars.
 *
 * The space around the card is taken from the sheet's parent, which also consumes the bottom
 * inset: sheets don't need to pad their content for the navigation bar, and should use
 * [availableHeight] rather than the window's height to size themselves.
 */
@Suppress("LeakingThis")
abstract class E2EBottomSheetDialog<VB : ViewBinding>(private val activity: Activity) :
    BottomSheetDialog(activity) {
    protected val binding: VB

    protected val sheetBehavior: BottomSheetBehavior<*>
    protected open var recyclerView: RecyclerView? = null

    /** Whether the whole sheet is the card. Otherwise the content has to draw its own */
    protected open val isSheetCard: Boolean get() = true

    private val margin = activity.resources.getDimensionPixelSize(R.dimen.floating_nav_bottom_margin)

    /** Space between the card and the bottom of the screen */
    private var bottomSpace = margin +
        (activity.window.decorView.rootWindowInsetsCompat?.getInsets(systemBars())?.bottom ?: 0)

    /** Height of the window above the space left below the card */
    protected val availableHeight: Int
        get() = activity.window.decorView.height - bottomSpace

    /** The app's bottom bar, out of sight while the sheet is open */
    private val mainNav get() = (activity as? MainActivity)?.binding?.bottomNav
    private var isHidingNav = false

    private val isLight: Boolean
    init {
        WindowBackdrop.of(activity)?.prepare()
        binding = createBinding(activity.layoutInflater)
        setContentView(binding.root)

        sheetBehavior = BottomSheetBehavior.from(binding.root.parent as ViewGroup)

        val contentView = binding.root

        val aWic = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        isLight = aWic.isAppearanceLightStatusBars
        window?.let { window ->
            val wic = WindowInsetsControllerCompat(window, binding.root)
            window.navigationBarColor = activity.window.navigationBarColor
            wic.isAppearanceLightNavigationBars = isLight
        }
        setUpFloatingCard()
        contentView.requestLayout()
    }

    private fun setUpFloatingCard() {
        val sheet = binding.root.parent as ViewGroup
        val coordinator = sheet.parent as ViewGroup
        val container = coordinator.parent as ViewGroup
        val sideMargin = activity.resources.getDimensionPixelSize(R.dimen.floating_nav_side_margin)

        fun updateMargins() = coordinator.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            setMargins(sideMargin, 0, sideMargin, bottomSpace)
        }
        updateMargins()
        // Lets the card leave through the bottom of the screen when it's swiped away
        coordinator.clipChildren = false
        container.clipChildren = false
        ViewCompat.setOnApplyWindowInsetsListener(container) { _, insets ->
            val space = margin + insets.getInsets(systemBars()).bottom
            if (space != bottomSpace) {
                bottomSpace = space
                updateMargins()
            }
            insets.inset(0, 0, 0, space)
        }
        // The dimmed area around the card isn't covered by the default touch target
        val touchOutside = coordinator.findViewById<View>(com.google.android.material.R.id.touch_outside)
        container.isSoundEffectsEnabled = false
        container.setOnClickListener { touchOutside?.performClick() }
        container.isFocusable = false

        if (isSheetCard) {
            sheet.outlineProvider = object : ViewOutlineProvider() {
                private val radius = activity.resources.getDimension(R.dimen.floating_panel_corner)

                override fun getOutline(view: View, outline: Outline) {
                    // While collapsed the sheet goes on past its parent: cut the card there
                    val peekHeight = sheetBehavior.peekHeight.takeIf { it > 0 } ?: view.height
                    val visibleHeight = max(coordinator.height - view.top, peekHeight)
                    outline.setRoundRect(0, 0, view.width, min(visibleHeight, view.height), radius)
                }
            }
            sheet.clipToOutline = true
        }
        val updateOutline = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> sheet.invalidateOutline() }
        sheet.addOnLayoutChangeListener(updateOutline)
        coordinator.addOnLayoutChangeListener(updateOutline)
        sheetBehavior.addBottomSheetCallback(
            object : BottomSheetBehavior.BottomSheetCallback() {
                private var lastOffset = 0f

                override fun onSlide(bottomSheet: View, slideOffset: Float) {
                    // A hidden sheet stops at the bottom of its parent, which isn't the screen's
                    bottomSheet.translationY = if (slideOffset < 0f) -slideOffset * bottomSpace else 0f
                    bottomSheet.invalidateOutline()
                    // Comes back along with the sheet on its way out, instead of after it's gone
                    if (isShowing) setNavHidden(slideOffset > NAV_SHOWN_BELOW)
                    // It slows down at the end, and what's behind would stay dimmed with nothing over it
                    val isLeaving = slideOffset < lastOffset && slideOffset < CLOSED_BELOW &&
                        sheetBehavior.state == BottomSheetBehavior.STATE_SETTLING
                    if (isLeaving && isShowing) bottomSheet.post { if (isShowing) cancel() }
                    lastOffset = slideOffset
                }

                override fun onStateChanged(bottomSheet: View, newState: Int) {
                    bottomSheet.invalidateOutline()
                }
            },
        )
    }

    /**
     * How far a view at the bottom of the sheet has to move to stay at the bottom of the card. Once
     * the card is on its way out, the view leaves along with it.
     */
    protected fun pinnedTranslationY(): Float {
        val sheet = binding.root.parent as? View ?: return 0f
        val peekHeight = when {
            sheetBehavior.skipCollapsed -> sheet.height
            sheetBehavior.peekHeight > 0 -> min(sheetBehavior.peekHeight, sheet.height)
            else -> 0
        }
        return (availableHeight - sheet.height - min(sheet.top, availableHeight - peekHeight)).toFloat()
    }

    private fun setNavHidden(isHidden: Boolean) {
        if (isHidingNav == isHidden) return
        isHidingNav = isHidden
        if (isHidden) mainNav?.onModalShown() else mainNav?.onModalHidden()
    }

    override fun onStart() {
        super.onStart()
        setNavHidden(true)
        recyclerView?.let { recyclerView ->
            recyclerView.addOnScrollListener(
                object : RecyclerView.OnScrollListener() {
                    override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                        super.onScrollStateChanged(recyclerView, newState)
                        if (newState == RecyclerView.SCROLL_STATE_IDLE ||
                            newState == RecyclerView.SCROLL_STATE_SETTLING
                        ) {
                            sheetBehavior.isDraggable = true
                        } else {
                            sheetBehavior.isDraggable = !recyclerView.canScrollVertically(-1)
                        }
                    }
                },
            )
        }
    }

    override fun onStop() {
        super.onStop()
        setNavHidden(false)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        window?.let { window ->
            val wic = WindowInsetsControllerCompat(window, binding.root)
            wic.isAppearanceLightNavigationBars = isLight
        }
    }

    abstract fun createBinding(inflater: LayoutInflater): VB

    private companion object {
        /** From 0, while collapsed, to -1 once the sheet is gone */
        const val NAV_SHOWN_BELOW = -0.5f
        const val CLOSED_BELOW = -0.85f
    }
}
