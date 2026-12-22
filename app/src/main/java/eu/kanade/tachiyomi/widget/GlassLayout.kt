package eu.kanade.tachiyomi.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.util.AttributeSet
import android.widget.FrameLayout
import kotlin.math.min

/** Floating capsule of frosted glass around its content */
class GlassLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    private val glass = GlassLayer(this) {
        val area = RectF(0f, 0f, width.toFloat(), height.toFloat())
        it.setShape(area, min(area.width(), area.height()) / 2f)
    }

    init {
        outlineProvider = glass.outlineProvider
        clipToOutline = true
    }

    override fun dispatchDraw(canvas: Canvas) {
        glass.draw(canvas)
        super.dispatchDraw(canvas)
    }
}
