package eu.kanade.tachiyomi.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.util.AttributeSet
import android.view.animation.PathInterpolator
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.animation.doOnEnd
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import eu.kanade.tachiyomi.util.system.dpToPx
import kotlin.math.roundToInt

/**
 * Opens and closes its content by the bottom edge. Only its height changes, so whatever comes after it moves along in
 * one piece, and the content fades towards the edge instead of being cut in the middle of a line.
 */
class RevealLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : ConstraintLayout(context, attrs) {

    /** From the height it had, to [to] or else to what the content takes */
    private class Movement(val from: Int, val to: Int?, val closed: Int, val animator: ValueAnimator) {
        fun height(content: Int) = from + (((to ?: content) - from) * animator.animatedFraction).roundToInt()
    }

    private var movement: Movement? = null

    /** 0 while closed, 1 once open */
    private var openness = 1f
    private val fadeLength = 40f.dpToPx
    private val erase = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    private val fadePaint = Paint().apply {
        shader = LinearGradient(0f, 0f, 0f, fadeLength, Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP)
        xfermode = erase
    }
    private val erasePaint = Paint().apply { xfermode = erase }

    /** [showContent] is only called when the content isn't there already, on its way out */
    fun open(showContent: () -> Unit) {
        val previous = movement
        val from = height
        if (previous?.to == null) showContent()
        move(from, to = null, closed = previous?.closed ?: from, OPEN_DURATION)
    }

    /** [hideContent] leaves only what fits in [closedHeight], after getting there */
    fun close(closedHeight: Int, hideContent: () -> Unit) {
        move(height, to = closedHeight, closed = closedHeight, CLOSE_DURATION, hideContent)
    }

    /** Goes straight to where it was headed */
    fun finish() {
        movement?.animator?.end()
    }

    private fun move(from: Int, to: Int?, closed: Int, duration: Long, onEnd: () -> Unit = {}) {
        movement?.animator?.run {
            removeAllListeners()
            cancel()
        }
        val animator = ValueAnimator.ofFloat(0f, 1f)
        movement = Movement(from, to, closed, animator)
        animator.duration = duration
        animator.interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
        animator.addUpdateListener { requestLayout() }
        animator.doOnEnd {
            movement = null
            openness = 1f
            onEnd()
            requestLayout()
            invalidate()
        }
        animator.start()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val movement = movement ?: return super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        // The content keeps its own size, no matter how much of it shows
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val content = measuredHeight
        val height = movement.height(content)
        openness = if (content > movement.closed) {
            ((height - movement.closed) / (content - movement.closed).toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        setMeasuredDimension(measuredWidth, height)
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (movement == null) return super.dispatchDraw(canvas)
        val right = width.toFloat()
        val bottom = height.toFloat()
        val edge = (bottom - fadeLength).coerceAtLeast(0f)
        canvas.withClip(0f, 0f, right, edge) { super.dispatchDraw(this) }
        canvas.withClip(0f, edge, right, bottom) {
            val layer = saveLayer(0f, edge, right, bottom, null)
            super.dispatchDraw(this)
            // Nothing below the lines that stay shows while closed, and there's nothing to fade once open
            fadePaint.alpha = (255 * ((1f - openness) * 4f).coerceAtMost(1f)).roundToInt()
            erasePaint.alpha = (255 * (1f - openness * 4f).coerceAtLeast(0f)).roundToInt()
            withTranslation(y = bottom - fadeLength) { drawRect(0f, 0f, right, fadeLength, fadePaint) }
            drawRect(0f, edge, right, bottom, erasePaint)
            restoreToCount(layer)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        finish()
    }

    private companion object {
        const val OPEN_DURATION = 300L
        const val CLOSE_DURATION = 250L
    }
}
