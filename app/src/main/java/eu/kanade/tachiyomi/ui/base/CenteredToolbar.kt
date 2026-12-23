package eu.kanade.tachiyomi.ui.base

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.widget.ImageButton
import androidx.appcompat.widget.ActionMenuView
import androidx.appcompat.widget.SearchView
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePaddingRelative
import com.google.android.material.textview.MaterialTextView
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.contextCompatDrawable
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.widget.BackdropSourceLayout
import eu.kanade.tachiyomi.widget.GlassSurface
import kotlin.math.max
import kotlin.math.roundToInt

@SuppressLint("CustomViewStyleable")
class CenteredToolbar@JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    BaseToolbar(context, attrs) {

    /** Content to blur behind the glass */
    var backdropSource: BackdropSourceLayout? = null
        set(value) {
            field?.setBackdropUser(this, false)
            field = value
            updateBlurState()
        }

    /** Puts each part on its own glass, for pages that show their content behind the toolbar */
    var isFloating = false
        set(value) {
            if (field == value) return
            field = value
            updateTitleMargins()
            // Lines the glass up with the content of the page
            val sidePadding = if (value) GLASS_SIDE_PADDING.dpToPx.roundToInt() else 0
            updatePaddingRelative(start = sidePadding, end = sidePadding)
            updateBlurState()
        }

    private val controlsGlass = Glass(isButton = true)

    /** On its own, since it fades along with the title */
    private val titleGlass = Glass(isButton = false)
    private var titleAlpha = 0

    private var isShownToUser = false

    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        if (isFloating) updateGlass()
        true
    }

    /** Turn off where the actions would push the title away from the actual center */
    var centersTitle = true

    override fun onFinishInflate() {
        super.onFinishInflate()
        toolbarTitle = findViewById<MaterialTextView>(R.id.toolbar_title)
        toolbarTitle.setTextAppearance(titleTextAppearance)
        toolbarTitle.setTextColor(context.getResourceColor(R.attr.actionBarTintColor))
        collapseIcon = context.contextCompatDrawable(R.drawable.ic_arrow_back_24dp)?.apply {
            setTint(context.getResourceColor(R.attr.actionBarTintColor))
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(preDrawListener)
        updateBlurState()
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(preDrawListener)
        backdropSource?.setBackdropUser(this, false)
        super.onDetachedFromWindow()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        isShownToUser = isVisible
        updateBlurState()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        // Battery saver may have been toggled in the meantime
        if (hasWindowFocus) updateBlurState()
    }

    private fun updateBlurState() {
        backdropSource?.setBackdropUser(
            this,
            isFloating && isShownToUser && isAttachedToWindow && GlassSurface.isAvailable(context),
        )
        invalidate()
    }

    private fun updateGlass() {
        val areas = mutableListOf<RectF>()
        val button = children.firstOrNull { it is ImageButton && it.isVisible && it.width > 0 }
        button?.let { areas += capsule(it.centerX - GLASS_RADIUS.dpToPx, it.centerX + GLASS_RADIUS.dpToPx) }
        val menu = children.firstOrNull {
            it is ActionMenuView && it.isVisible && it.width > 0 && it.children.any { item -> item.isVisible }
        }
        menu?.let {
            // It reaches the edge of the screen, unlike the glass
            val halfWidth = max(it.width / 2f - GLASS_GAP.dpToPx, GLASS_RADIUS.dpToPx)
            areas += capsule(it.centerX - halfWidth, it.centerX + halfWidth)
        }
        children.firstOrNull { it is SearchView && it.isVisible && it.width > 0 }?.let { field ->
            // Takes what the others leave free
            val (before, after) = areas.partition { it.centerX() < field.centerX }
            areas += capsule(
                before.maxOfOrNull { it.right + GLASS_GAP.dpToPx } ?: field.left.toFloat(),
                after.minOfOrNull { it.left - GLASS_GAP.dpToPx } ?: field.right.toFloat(),
            )
        }
        val hasTitle = toolbarTitle.parent === this && toolbarTitle.isVisible && toolbarTitle.width > 0 &&
            !toolbarTitle.text.isNullOrEmpty()
        val newTitleAlpha =
            if (hasTitle) (Color.alpha(toolbarTitle.currentTextColor) * toolbarTitle.alpha).roundToInt() else 0
        val titleAreas = if (newTitleAlpha > 0) {
            listOf(
                capsule(toolbarTitle.left - TITLE_INSET.dpToPx, toolbarTitle.right + TITLE_INSET.dpToPx),
            )
        } else {
            emptyList()
        }
        if (newTitleAlpha != titleAlpha) {
            titleAlpha = newTitleAlpha
            invalidate()
        }
        controlsGlass.update(areas)
        titleGlass.update(titleAreas)
    }

    private val View.centerX get() = (left + right) / 2f

    private fun capsule(left: Float, right: Float): RectF {
        val centerY = paddingTop + (height - paddingTop - paddingBottom) / 2f
        return RectF(left, centerY - GLASS_RADIUS.dpToPx, right, centerY + GLASS_RADIUS.dpToPx)
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (isFloating) {
            controlsGlass.draw(canvas, 255)
            titleGlass.draw(canvas, titleAlpha)
        }
        super.dispatchDraw(canvas)
    }

    override fun setCustomTitle(title: CharSequence?) {
        super.setCustomTitle(title)
        toolbarTitle.updateLayoutParams<LayoutParams> {
            gravity = if (!onRoot || !centersTitle) Gravity.START else Gravity.CENTER
        }
        toolbarTitle.compoundDrawablePadding = if (!onRoot) 6.dpToPx else 0
    }

    /** Leaves room for the glass of the title between the ones of the buttons */
    private fun updateTitleMargins() {
        val margin = if (isFloating) TITLE_INSET.dpToPx.roundToInt() else 0
        toolbarTitle.updateLayoutParams<LayoutParams> {
            marginStart = margin
            marginEnd = margin
        }
    }

    /** Capsules that are drawn together */
    private inner class Glass(isButton: Boolean) {
        private val surface = GlassSurface(this@CenteredToolbar, isButton)
        private val path = Path()
        private val bounds = RectF()
        private var areas = emptyList<RectF>()

        fun update(newAreas: List<RectF>) {
            if (newAreas != areas) {
                areas = newAreas
                path.reset()
                bounds.setEmpty()
                val radius = GLASS_RADIUS.dpToPx
                newAreas.forEach {
                    path.addRoundRect(it, radius, radius, Path.Direction.CW)
                    bounds.union(it)
                }
                invalidate()
            }
            // Any frame may have moved the content, and the blurred copy isn't refreshed by itself
            val source = backdropSource?.takeIf { it.isBackdropEnabled } ?: return
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || bounds.isEmpty) return
            var x = -source.x
            var y = -source.y
            var current: View = this@CenteredToolbar
            while (current !== source.parent) {
                x += current.x
                y += current.y
                current = current.parent as? View ?: return
            }
            surface.record(source, bounds, -x, -y)
        }

        fun draw(canvas: Canvas, alpha: Int) {
            if (bounds.isEmpty || alpha <= 0) return
            val layer = if (alpha < 255) canvas.saveLayerAlpha(bounds, alpha) else null
            surface.draw(canvas, path, backdropSource)
            layer?.let(canvas::restoreToCount)
        }
    }

    private companion object {
        const val GLASS_RADIUS = 22f
        const val GLASS_GAP = 6f
        const val GLASS_SIDE_PADDING = 10f

        /** From the ends of the glass to the title */
        const val TITLE_INSET = 14f
    }
}
