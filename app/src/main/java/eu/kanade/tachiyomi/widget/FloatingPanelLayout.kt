package eu.kanade.tachiyomi.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.graphics.withSave
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.google.android.material.bottomsheet.BottomSheetBehavior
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
 * over the content of [GlassHostLayout], turning opaque as a sheet of full height expands.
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

    /** Space taken below the panel by the bottom bar, or the system bars without one */
    var bottomSpace = gap
        private set

    private val glass = GlassLayer(this, ::updateSurface)

    /** Bar this makes a single piece with, if any */
    private var joinedBar: FloatingBottomNavigationView? = null
    private val location = IntArray(2)

    /** Whether a frame went by since this was added to the screen */
    private var isSettled = false

    init {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, cornerRadius)
            }
        }
        clipToOutline = true
    }

    private fun join(bar: FloatingBottomNavigationView?) {
        if (bar === joinedBar) return
        joinedBar?.leavePanel(this)
        joinedBar = bar
        if (bar == null) return
        // The surface is taller than the panel
        clipToOutline = false
        outlineProvider = glass.outlineProvider
        elevation = bar.elevation
        (parent as? ViewGroup)?.clipChildren = false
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

        val params = sheet.layoutParams as? LayoutParams
        val peekHeight = (params?.behavior as? BottomSheetBehavior<*>)?.peekHeight ?: 0
        val travel = min(sheet.height, height) - peekHeight
        val expandedTop = max(height - sheet.height, 0)
        val solidity = if (params?.height == LayoutParams.MATCH_PARENT && travel > 0) {
            (1f - (sheet.top - expandedTop).toFloat() / travel).coerceIn(0f, 1f)
        } else {
            0f
        }
        val bar = joinedBar
        if (bar == null) {
            glass.setShape(area, cornerRadius, solidity)
            return
        }
        if (area.isEmpty) {
            bar.leavePanel(this)
            glass.setShape(area, 0f)
            return
        }
        area.left = 0f
        area.right = width.toFloat()
        area.bottom = height + bar.capsuleHeight * (1f - bar.hiddenFraction)
        glass.setShape(area, min(bar.capsuleHeight, area.height()) / 2f, solidity)

        getLocationInWindow(location)
        val surfaceBottom = location[1] + area.bottom
        bar.getLocationInWindow(location)
        bar.joinPanel(this, if (wasSettled) shownAlpha() else 0f, surfaceBottom - location[1])
    }

    /** How much of this can be seen, as screens fade in and out */
    private fun shownAlpha() = generateSequence<View>(this) { it.parent as? View }
        .takeWhile { it !is BackdropSourceLayout }
        .fold(1f) { alpha, view -> if (view.isVisible) alpha * view.alpha else 0f }

    override fun dispatchDraw(canvas: Canvas) {
        glass.draw(canvas)
        if (joinedBar == null) {
            super.dispatchDraw(canvas)
            return
        }
        canvas.withSave {
            clipRect(0, 0, width, height)
            glass.clip(this)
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
        val travel = joinedBar?.capsuleHeight ?: max(barHeight - bottomInset, 0).toFloat()
        translationY = min(bottomBar?.translationY ?: 0f, travel)
    }

    /** Fades and scales the panel in as [slideOffset] goes from hidden (-1) to collapsed (0) */
    fun setReveal(slideOffset: Float) {
        if (slideOffset.isNaN()) return
        val reveal = (1f + slideOffset).coerceIn(0f, 1f)
        if (joinedBar != null) {
            // The surface grows out of the bar, so only what's on it fades
            getChildAt(0)?.alpha = min(1f, reveal * 1.5f)
            return
        }
        pivotX = width / 2f
        pivotY = height.toFloat()
        alpha = min(1f, reveal * 1.5f)
        scaleX = 0.94f + 0.06f * reveal
        scaleY = scaleX
    }
}
