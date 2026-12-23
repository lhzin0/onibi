package eu.kanade.tachiyomi.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import androidx.core.view.descendants
import androidx.core.view.isVisible
import com.google.android.material.navigation.NavigationBarItemView
import com.google.android.material.navigationrail.NavigationRailView
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.dpToPx
import android.R as AR

/**
 * [FloatingBottomNavigationView] for wide screens: a capsule around the items, beside the content.
 *
 * The view still spans the whole side, so that its width keeps meaning "space taken at the side of the
 * screen". Nothing goes under the capsule, so it's opaque.
 */
class FloatingNavigationRailView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : NavigationRailView(context, attrs) {

    private val capsule = RectF()
    private val capsulePath = Path()
    private val itemBounds = Rect()
    private val glass = GlassSurface(this)

    init {
        background = null
        elevation = 6f.dpToPx
        isItemActiveIndicatorEnabled = false
        val selection = GradientDrawable().apply {
            cornerRadius = 28f.dpToPx
            setColor(context.floatingIndicatorColor())
        }
        itemBackground = StateListDrawable().apply {
            addState(intArrayOf(AR.attr.state_checked), InsetDrawable(selection, 5.dpToPx, 0, 5.dpToPx, 0))
        }
        useFloatingSelectionColors()
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(
                    capsule.left.toInt(),
                    capsule.top.toInt(),
                    capsule.right.toInt(),
                    capsule.bottom.toInt(),
                    RADIUS.dpToPx,
                )
            }
        }
    }

    /** Leaves room around the capsule, besides what the system bars take */
    fun setSystemInsets(top: Int, bottom: Int) {
        val margin = resources.getDimensionPixelSize(R.dimen.floating_nav_side_margin)
        setPaddingRelative(margin, top + PADDING.dpToPx, 0, bottom + PADDING.dpToPx)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        capsule.setEmpty()
        descendants.filterIsInstance<NavigationBarItemView>().filter { it.isVisible }.forEach {
            itemBounds.set(0, 0, it.width, it.height)
            offsetDescendantRectToMyCoords(it, itemBounds)
            itemBounds.run { capsule.union(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()) }
        }
        if (!capsule.isEmpty) capsule.inset(0f, -PADDING.dpToPx.toFloat())
        capsulePath.reset()
        capsulePath.addRoundRect(capsule, RADIUS.dpToPx, RADIUS.dpToPx, Path.Direction.CW)
        invalidateOutline()
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        glass.draw(canvas, capsulePath, source = null)
        super.dispatchDraw(canvas)
    }

    private companion object {
        const val RADIUS = 32f
        const val PADDING = 8
    }
}
