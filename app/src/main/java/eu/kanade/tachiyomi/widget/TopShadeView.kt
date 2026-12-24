package eu.kanade.tachiyomi.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.ViewTreeObserver
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.base.ExpandedAppBarLayout
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.powerManager
import kotlin.math.max

/**
 * Smoked glass behind the clock and the top bar, for what scrolls under them. It fades out completely
 * before its end, so that no line marks where it stops.
 */
class TopShadeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var appBar: ExpandedAppBarLayout? = null

    /** Content to blur, next to this view in the same parent */
    var backdropSource: BackdropSourceLayout? = null

    /** How much of the status bar can be seen, from 0 to 1 */
    var statusBarShown = 1f
        set(value) {
            field = value
            invalidate()
        }

    private val glass = GlassSurface(this)
    private val area = RectF()
    private val smokeColor = context.getResourceColor(R.attr.colorSurface)
    private val fadeLength = 56f.dpToPx

    /** How far it goes on below the bar, so that the bar floats over it */
    private val overlap = 32f.dpToPx
    private val layerPaint = Paint()
    private val fadeMatrix = Matrix()
    private val fade = LinearGradient(
        0f,
        0f,
        0f,
        fadeLength,
        IntArray(FADE_STEPS + 1) { Color.argb(255 - (255 * smootherStep(it / FADE_STEPS.toFloat())).toInt(), 0, 0, 0) },
        null,
        Shader.TileMode.CLAMP,
    )
    private val fadePaint = Paint().apply {
        shader = fade
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }

    private var strength = 0f
    private var isPowerSaving = context.powerManager.isPowerSaveMode

    /** How much of the clock or of the bar is over the page, from 0 to 1. Without either there's nothing to set apart */
    val barsShown: Float
        get() {
            val appBar = appBar ?: return statusBarShown
            val barShown = (appBar.y + appBar.height - appBar.paddingTop) / fadeLength
            return max(barShown.coerceIn(0f, 1f), statusBarShown)
        }

    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        update()
        true
    }

    private fun update() {
        val appBar = appBar ?: return
        val statusBarHeight = appBar.paddingTop.toFloat()
        val barBottom = appBar.y + appBar.height
        val newStrength = if (appBar.isVisible) {
            appBar.lift * appBar.alpha.coerceIn(0f, 1f) * barsShown
        } else {
            0f
        }
        val bottom = max(barBottom, statusBarHeight) + overlap
        if (newStrength != strength || bottom != area.bottom || area.right != width.toFloat()) {
            strength = newStrength
            area.set(0f, 0f, width.toFloat(), bottom)
            invalidate()
        }
        val source = backdropSource ?: return
        val isBlurred = strength > 0f && isAttachedToWindow && !isPowerSaving && GlassSurface.isSupported
        source.setBackdropUser(this, isBlurred)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isBlurred) {
            glass.record(source, area, source.x - x, source.y - y)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(preDrawListener)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        // Battery saver may have been toggled in the meantime
        if (hasWindowFocus) isPowerSaving = context.powerManager.isPowerSaveMode
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(preDrawListener)
        backdropSource?.setBackdropUser(this, false)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (strength <= 0f || area.isEmpty) return
        layerPaint.alpha = (strength * 255).toInt()
        val layer = canvas.saveLayer(area, layerPaint)
        val isBlurred = glass.drawBackdrop(canvas, backdropSource)
        canvas.clipRect(area)
        canvas.drawColor(ColorUtils.setAlphaComponent(smokeColor, if (isBlurred) GLASS_SMOKE else PLAIN_SMOKE))
        fadeMatrix.setTranslate(0f, area.bottom - fadeLength)
        fade.setLocalMatrix(fadeMatrix)
        canvas.drawRect(area, fadePaint)
        canvas.restoreToCount(layer)
    }

    private companion object {
        const val FADE_STEPS = 16

        /** Opacity over the blurred content, and without it */
        const val GLASS_SMOKE = 150
        const val PLAIN_SMOKE = 225

        /** Flat at both ends, so the fade has no visible start either */
        fun smootherStep(t: Float) = t * t * t * (t * (t * 6f - 15f) + 10f)
    }
}
