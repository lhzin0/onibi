package eu.kanade.tachiyomi.widget

import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewParent
import android.view.ViewTreeObserver
import androidx.core.view.isVisible

/**
 * Glass background of [view], showing what's behind it in the closest [GlassHostLayout]. It's an
 * opaque surface when there's none, or when blurring isn't available.
 *
 * @param updateShape called before each frame, to pass the current shape to [setShape]
 */
class GlassLayer(private val view: View, private val updateShape: (GlassLayer) -> Unit) {

    private val surface = GlassSurface(view)
    private val area = RectF()
    private val path = Path()
    private var radius = 0f
    private var host: GlassHostLayout? = null
    private var canBlur = false

    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        update()
        true
    }

    private val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
        // Battery saver may have been toggled in the meantime
        if (hasFocus) canBlur = GlassSurface.isAvailable(view.context)
    }

    val outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            if (area.isEmpty) {
                outline.setEmpty()
            } else {
                outline.setRoundRect(area.left.toInt(), area.top.toInt(), area.right.toInt(), area.bottom.toInt(), radius)
            }
        }
    }

    init {
        view.addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    host = generateSequence(view.parent, ViewParent::getParent)
                        .firstNotNullOfOrNull { it as? GlassHostLayout }
                    canBlur = GlassSurface.isAvailable(view.context)
                    view.viewTreeObserver.addOnPreDrawListener(preDrawListener)
                    view.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)
                }

                override fun onViewDetachedFromWindow(v: View) {
                    view.viewTreeObserver.removeOnPreDrawListener(preDrawListener)
                    view.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
                    host?.setBackdropUser(view, false)
                    host = null
                }
            },
        )
    }

    fun setShape(newArea: RectF, newRadius: Float) {
        if (newArea == area && newRadius == radius) return
        area.set(newArea)
        radius = newRadius
        path.reset()
        path.addRoundRect(area, radius, radius, Path.Direction.CW)
        view.invalidateOutline()
        view.invalidate()
    }

    private fun update() {
        updateShape(this)
        val host = host ?: return
        val isActive = canBlur && !area.isEmpty && isVisibleIn(host)
        host.setBackdropUser(view, isActive)
        if (isActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            var x = 0f
            var y = 0f
            var current = view
            while (current !== host) {
                x += current.x
                y += current.y
                current = current.parent as? View ?: return
            }
            surface.record(host, area, -x, -y)
        }
    }

    /**
     * Whether [view] is drawn along with [host]. Not the same as [View.isShown], which is also false
     * while the activity is animated as it opens or closes, through a copy of its hidden content.
     * A view that's gone is still drawn for as long as it has an animation, and one that shows [host]
     * while being recorded as part of it never stops drawing itself.
     */
    private fun isVisibleIn(host: View) =
        generateSequence(view) { it.parent as? View }.takeWhile { it !== host }.all { it.isVisible || it.animation != null }

    fun draw(canvas: Canvas) {
        if (!area.isEmpty) surface.draw(canvas, path, host, host?.glassSolidity ?: 0f)
    }

    /** Limits what's drawn next to the shape, for a surface that isn't clipped to its outline */
    fun clip(canvas: Canvas) {
        canvas.clipPath(path)
    }
}
