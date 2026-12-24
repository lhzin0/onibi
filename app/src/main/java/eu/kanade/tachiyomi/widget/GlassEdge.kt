package eu.kanade.tachiyomi.widget

import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import eu.kanade.tachiyomi.util.system.dpToPx

/**
 * The hairline around the glass of [surface]. It only hints at where the surface ends, with light that falls from
 * above on the dark ones and a shade below the light ones, for it not to look like a frame.
 */
class GlassEdge(@ColorInt val surface: Int) {

    val width = WIDTH.dpToPx.coerceAtLeast(1f)

    private val shader =
        LinearGradient(0f, 0f, 0f, 1f, topColor(surface), bottomColor(surface), Shader.TileMode.CLAMP)
    private val matrix = Matrix()
    private var top = Float.NaN
    private var bottom = Float.NaN

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@GlassEdge.width
    }

    /** @param scale of the stroke, for when some of it isn't going to be seen */
    fun paint(top: Float, bottom: Float, scale: Float = 1f): Paint {
        paint.strokeWidth = width * scale
        if (top != this.top || bottom != this.bottom) {
            this.top = top
            this.bottom = bottom
            matrix.setScale(1f, (bottom - top).coerceAtLeast(1f))
            matrix.postTranslate(0f, top)
            shader.setLocalMatrix(matrix)
            paint.shader = shader
        }
        return paint
    }

    companion object {
        const val WIDTH = 0.5f

        @ColorInt
        fun topColor(@ColorInt surface: Int) = if (isLight(surface)) black(10) else white(30)

        @ColorInt
        fun bottomColor(@ColorInt surface: Int) = if (isLight(surface)) black(28) else white(10)

        private fun black(alpha: Int) = ColorUtils.setAlphaComponent(Color.BLACK, alpha)
        private fun white(alpha: Int) = ColorUtils.setAlphaComponent(Color.WHITE, alpha)
        private fun isLight(@ColorInt surface: Int) = ColorUtils.calculateLuminance(surface) > 0.5
    }
}
