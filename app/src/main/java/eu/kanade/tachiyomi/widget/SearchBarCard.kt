package eu.kanade.tachiyomi.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import com.google.android.material.card.MaterialCardView

/** Card of the search bar and of the tabs below it: a capsule of frosted glass, the same as the bottom navigation */
class SearchBarCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : MaterialCardView(context, attrs) {

    private val glass = GlassSurface(this)
    private val area = RectF()
    private val path = Path()
    private var isShownToUser = false

    /** Content to blur behind the bar */
    var backdropSource: BackdropSourceLayout? = null
        set(value) {
            field?.setBackdropUser(this, false)
            field = value
            updateBlurState()
        }

    /** For when the app bar around it isn't transparent, so there's nothing to see through it */
    var isSolid = false
        set(value) {
            if (field == value) return
            field = value
            updateBlurState()
        }

    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        // Any frame may have moved the content, and the blurred copy isn't refreshed by itself
        recordBackdrop()
        true
    }

    init {
        setCardBackgroundColor(Color.TRANSPARENT)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
            }
        }
        clipToOutline = true
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        area.set(0f, 0f, width.toFloat(), height.toFloat())
        path.reset()
        path.addRoundRect(area, height / 2f, height / 2f, Path.Direction.CW)
        invalidateOutline()
        invalidate()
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
            !isSolid && isShownToUser && isAttachedToWindow && GlassSurface.isAvailable(context),
        )
        invalidate()
    }

    private fun recordBackdrop() {
        val source = backdropSource?.takeIf { !isSolid && it.isBackdropEnabled } ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        var x = -source.x
        var y = -source.y
        var current: View = this
        while (current !== source.parent) {
            x += current.x
            y += current.y
            current = current.parent as? View ?: return
        }
        glass.record(source, area, -x, -y)
    }

    override fun dispatchDraw(canvas: Canvas) {
        glass.draw(canvas, path, backdropSource, if (isSolid) 1f else 0f)
        super.dispatchDraw(canvas)
    }
}
