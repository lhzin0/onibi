package eu.kanade.tachiyomi.widget

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.annotation.ColorInt
import androidx.core.content.res.use
import androidx.core.graphics.ColorUtils
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import kotlin.math.min

/**
 * A thin ring that fades out towards its tail, for when there's no telling how long something will take.
 *
 * It's the view that turns, so the ring is only drawn once, and it stands still while it can't be seen.
 */
class LoadingRing @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    @ColorInt
    private val color = context.obtainStyledAttributes(attrs, R.styleable.LoadingRing).use {
        it.getColor(R.styleable.LoadingRing_android_color, context.getResourceColor(R.attr.colorSecondary))
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val ring = RectF()
    private val turn = ObjectAnimator.ofFloat(this, ROTATION, 0f, 360f).apply {
        duration = TURN_DURATION
        interpolator = LinearInterpolator()
        repeatCount = ValueAnimator.INFINITE
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = DEFAULT_SIZE.dpToPx
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val size = min(w, h).toFloat()
        val width = strokeWidth(size)
        paint.strokeWidth = width
        ring.set(-size / 2f, -size / 2f, size / 2f, size / 2f)
        ring.offset(w / 2f, h / 2f)
        ring.inset(width / 2f, width / 2f)
        val transparent = ColorUtils.setAlphaComponent(color, Color.TRANSPARENT)
        paint.shader = SweepGradient(
            w / 2f,
            h / 2f,
            intArrayOf(transparent, transparent, color, color),
            floatArrayOf(0f, START_ANGLE / 360f, (START_ANGLE + SWEEP_ANGLE) / 360f, 1f),
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawArc(ring, START_ANGLE, SWEEP_ANGLE, false, paint)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) turn.start() else turn.cancel()
    }

    override fun onDetachedFromWindow() {
        turn.cancel()
        super.onDetachedFromWindow()
    }

    companion object {
        const val DEFAULT_SIZE = 32
        const val TURN_DURATION = 900L

        /** The rest of the turn has room for the rounded end */
        const val START_ANGLE = 40f
        const val SWEEP_ANGLE = 285f

        fun strokeWidth(size: Float) = size / 12f
    }
}
