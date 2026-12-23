package eu.kanade.tachiyomi.ui.reader

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.util.AttributeSet
import com.google.android.material.slider.LabelFormatter
import com.google.android.material.slider.Slider
import com.google.android.material.slider.TickVisibilityMode
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Seekbar to show current chapter progress.
 */
class ReaderSlider @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : Slider(context, attrs) {

    /**
     * Whether the seekbar should draw from right to left.
     */
    var isRTL: Boolean
        set(value) {
            layoutDirection = if (value) LAYOUT_DIRECTION_RTL else LAYOUT_DIRECTION_LTR
        }
        get() = layoutDirection == LAYOUT_DIRECTION_RTL

    /** What the thumb says for a value. The usual thumb is shown without it, as text doesn't fit a vertical one */
    var thumbText: ((Float) -> String)? = null
        set(value) {
            field = value
            updateThumb()
        }

    private val defaultThumbWidth = thumbWidth
    private val defaultThumbHeight = thumbHeight
    private val defaultGap = thumbTrackGapSize
    private val defaultTrackHeight = trackHeight
    private val defaultStopSize = trackStopIndicatorSize
    private val defaultTickMode = tickVisibilityMode

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getResourceColor(R.attr.colorOnSecondary)
        textAlign = Paint.Align.CENTER
        textSize = 13f * resources.displayMetrics.density * resources.configuration.fontScale
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val boundingBox: Rect = Rect()
    private val exclusions = listOf(boundingBox)

    /** Fits the thumb to its text. To be called once the values change */
    fun updateThumb() {
        val text = thumbText
        if (text == null) {
            labelBehavior = LabelFormatter.LABEL_FLOATING
            tickVisibilityMode = defaultTickMode
            trackStopIndicatorSize = defaultStopSize
            trackHeight = defaultTrackHeight
            thumbTrackGapSize = defaultGap
            thumbHeight = defaultThumbHeight
            thumbWidth = defaultThumbWidth
        } else {
            labelBehavior = LabelFormatter.LABEL_GONE
            tickVisibilityMode = TickVisibilityMode.TICK_VISIBILITY_HIDDEN
            trackStopIndicatorSize = 0
            trackHeight = 6.dpToPx
            thumbTrackGapSize = 0
            thumbHeight = 30.dpToPx
            val textWidth = max(textPaint.measureText(text(valueTo)), textPaint.measureText(text(value)))
            thumbWidth = textWidth.roundToInt() + 24.dpToPx
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val text = thumbText?.invoke(value) ?: return
        val progress = (value - valueFrom) / (valueTo - valueFrom)
        val x = trackSidePadding + trackWidth * if (isRTL) 1f - progress else progress
        canvas.drawText(text, x, height / 2f - (textPaint.ascent() + textPaint.descent()) / 2f, textPaint)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (Build.VERSION.SDK_INT >= 29 && changed) {
            boundingBox.set(left, top, right, bottom)
            systemGestureExclusionRects = exclusions
        }
    }
}
