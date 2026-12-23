package eu.kanade.tachiyomi.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.graphics.withSave
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.math.MathUtils.lerp
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.dpToPx
import kotlin.math.max
import kotlin.math.min

/**
 * Holds a bottom sheet that floats above [FloatingBottomNavigationView].
 *
 * It ends above the bar and clips its content to a rounded card, so the sheet inside only has to
 * grow upwards: its bottom edge and its width stay in place, and it can never go behind the bar.
 *
 * The panel paints the surface below the sheet, which should have no background of its own: glass
 * over the content of [GlassHostLayout].
 *
 * It can also make a single piece with the bar: the surface then goes on below the panel, behind the
 * bar's items, and shrinks back to the sheet as the bar hides.
 */
class FloatingPanelLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : CoordinatorLayout(context, attrs) {

    private val gap = resources.getDimensionPixelSize(R.dimen.floating_panel_gap)
    private val cornerRadius = resources.getDimension(R.dimen.floating_panel_corner)
    private val capsuleRadius = 40f.dpToPx

    /** Space taken below the panel by the bottom bar, or the system bars without one */
    var bottomSpace = gap
        private set

    private val glass = GlassLayer(this, ::updateSurface)

    /** Bar this makes a single piece with, if any */
    private var joinedBar: FloatingBottomNavigationView? = null
    private val location = IntArray(2)

    /** Follows the bar as it leaves */
    private var barOffset = 0f

    /** From 0, closed, to 1 once the sheet is hidden */
    private var hiddenSheet = 0f
    private var heightAbove = 0

    /** Where the sheet's own content ends, as the surface may go on below */
    private var contentBottom = 0f

    /** Whether a frame went by since this was added to the screen */
    private var isSettled = false

    init {
        outlineProvider = glass.outlineProvider
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // The surface goes out of the panel, behind the bar's items or on its way out of the screen
        (parent as? ViewGroup)?.clipChildren = false
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val isFirstTime = !isLaidOut
        super.onLayout(changed, l, t, r, b)
        // The sheet makes up for the moves it finds as the system bars come and go, and those are the panel's own
        if (isFirstTime) getChildAt(0)?.let { ViewCompat.setWindowInsetsAnimationCallback(it, null) }
    }

    private fun join(bar: FloatingBottomNavigationView?) {
        if (bar === joinedBar) return
        joinedBar?.leavePanel(this)
        joinedBar = bar
        if (bar == null) return
        elevation = bar.elevation
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        isSettled = false
        joinedBar?.leavePanel(this)
    }

    /** Follows the sheet, which moves without the panel being drawn again */
    private fun updateSurface(glass: GlassLayer) {
        // A screen that fades in only becomes transparent after this runs for its first frame. The
        // bar has to keep its own surface until then, or there would be none at all.
        val wasSettled = isSettled
        if (!wasSettled) {
            isSettled = true
            postInvalidateOnAnimation()
        }
        val sheet = getChildAt(0) ?: return
        val area = RectF(0f, 0f, sheet.width.toFloat(), sheet.height.toFloat())
        sheet.matrix.mapRect(area)
        area.offset(sheet.left.toFloat(), sheet.top.toFloat())
        area.bottom = min(area.bottom, height.toFloat())
        if (!sheet.isVisible || area.top >= area.bottom) area.setEmpty()

        // As the sheet hides it goes down whole, unless there's a bar for it to go into
        val sunk = max(sheet.top + sheet.peekHeight - height, 0)
        val bar = joinedBar
        if (bar == null) {
            if (!area.isEmpty) area.bottom += sunk
            glass.setShape(area, cornerFor(area.height(), capsuleRadius, cornerRadius))
            return
        }
        if (area.isEmpty) {
            bar.leavePanel(this)
            glass.setShape(area, 0f)
            return
        }
        area.left = 0f
        area.right = width.toFloat()
        val hidden = bar.hiddenFraction
        contentBottom = height + sunk * hidden
        area.bottom = contentBottom + bar.capsuleHeight * (1f - hidden)
        val barRadius = bar.capsuleHeight / 2f
        glass.setShape(area, cornerFor(area.height(), lerp(barRadius, capsuleRadius, hidden), barRadius))

        getLocationInWindow(location)
        val surfaceBottom = location[1] + area.bottom
        bar.getLocationInWindow(location)
        bar.joinPanel(this, if (wasSettled) shownAlpha() else 0f, surfaceBottom - location[1])
    }

    private val View.peekHeight
        get() = ((layoutParams as LayoutParams).behavior as? BottomSheetBehavior<*>)?.peekHeight ?: 0

    /** A capsule while there's room for no more than a row, like the other bars, and a card as it grows */
    private fun cornerFor(surfaceHeight: Float, capsuleRadius: Float, cardRadius: Float): Float {
        val growth = ((surfaceHeight - capsuleRadius * 2f) / (capsuleRadius * 2f)).coerceIn(0f, 1f)
        return min(surfaceHeight / 2f, lerp(capsuleRadius, cardRadius, growth))
    }

    /** How much of this can be seen, as screens fade in and out */
    private fun shownAlpha() = generateSequence<View>(this) { it.parent as? View }
        .takeWhile { it !is BackdropSourceLayout }
        .fold(1f) { alpha, view -> if (view.isVisible) alpha * view.alpha else 0f }

    override fun dispatchDraw(canvas: Canvas) {
        glass.draw(canvas)
        canvas.withSave {
            glass.clip(this)
            // What's below is for the bar's items
            if (joinedBar != null) clipRect(0f, 0f, width.toFloat(), contentBottom)
            super.dispatchDraw(this)
        }
    }

    /**
     * Fits the panel between the status bar and [bottomBar], following the latter as it hides.
     *
     * @param isJoined whether to make a single piece with the bar, rather than to float above it
     */
    fun place(bottomBar: View?, topInset: Int, bottomInset: Int, isJoined: Boolean = false) {
        join(if (isJoined) bottomBar as? FloatingBottomNavigationView else null)
        val barHeight = bottomBar?.height ?: bottomInset
        bottomSpace = if (joinedBar != null) barHeight else barHeight + gap
        val top = topInset + 8.dpToPx
        val params = layoutParams as MarginLayoutParams
        if (params.topMargin != top || params.bottomMargin != bottomSpace) {
            updateLayoutParams<ViewGroup.MarginLayoutParams> {
                topMargin = top
                bottomMargin = bottomSpace
            }
        }
        // Stay clear of the system bars once the bottom bar is gone
        barOffset = joinedBar?.run { capsuleHeight * slideFraction }
            ?: min(bottomBar?.translationY ?: 0f, max(barHeight - bottomInset, 0).toFloat())
        updateOffset()
    }

    /**
     * Brings the panel in as [slideOffset] goes from hidden (-1) to collapsed (0).
     *
     * @param heightAbove of a bar that sits on the panel, and has to leave the screen along with it
     */
    fun setReveal(slideOffset: Float, heightAbove: Int = 0) {
        if (slideOffset.isNaN()) return
        hiddenSheet = (-slideOffset).coerceIn(0f, 1f)
        this.heightAbove = heightAbove
        // The surface grows out of the bar, so only what's on it fades
        getChildAt(0)?.alpha = if (joinedBar == null) 1f else min(1f, (1f - hiddenSheet) * 1.5f)
        updateOffset()
    }

    /** The sheet only goes down by its own height, which leaves it above the bottom of the screen */
    private fun updateOffset() {
        val spaceBelow = joinedBar?.run { (height - capsuleHeight) * slideFraction } ?: (bottomSpace + heightAbove).toFloat()
        translationY = barOffset + hiddenSheet * spaceBelow
    }
}
