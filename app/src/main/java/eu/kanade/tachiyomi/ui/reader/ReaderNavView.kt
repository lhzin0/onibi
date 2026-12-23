package eu.kanade.tachiyomi.ui.reader

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.os.Build
import android.util.AttributeSet
import android.widget.LinearLayout
import androidx.annotation.RequiresApi
import eu.kanade.tachiyomi.widget.GlassLayer
import kotlin.math.min

/** Seekbar and buttons to change chapters, in a capsule of its own unless the panel is behind it */
class ReaderNavView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    LinearLayout(context, attrs) {

    /** Whether this has a surface of its own */
    var isCapsule = false
        set(value) {
            field = value
            invalidate()
        }

    private val glass = GlassLayer(this) {
        val area = if (isCapsule) RectF(0f, 0f, width.toFloat(), height.toFloat()) else RectF()
        it.setShape(area, min(area.width(), area.height()) / 2f)
    }

    init {
        outlineProvider = glass.outlineProvider
    }

    override fun dispatchDraw(canvas: Canvas) {
        glass.draw(canvas)
        super.dispatchDraw(canvas)
    }

    override fun canScrollVertically(direction: Int): Boolean {
        return true
    }

    override fun shouldDelayChildPressedState(): Boolean {
        return true
    }

    @RequiresApi(Build.VERSION_CODES.S)
    override fun getScrollCaptureHint(): Int {
        return SCROLL_CAPTURE_HINT_EXCLUDE
    }
}
