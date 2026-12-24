package eu.kanade.tachiyomi.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.view.View
import androidx.annotation.ColorInt
import androidx.annotation.RequiresApi
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withClip
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.powerManager

/**
 * Paints a floating surface: the blurred content behind it, a tint of the theme and a thin edge.
 * Without a backdrop the tint is opaque.
 *
 * @param isButton whether it only holds icons, so that it can let more through.
 *
 * [record] has to be called before each frame, as the blurred copy isn't refreshed by itself.
 */
class GlassSurface(private val view: View, private val isButton: Boolean = false) {

    @ColorInt
    val color = view.context.getResourceColor(R.attr.colorFloatingSurface)

    private val windowColor = view.context.getResourceColor(R.attr.colorSurface)
    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = GlassEdge(color)
    private val shapeBounds = RectF()
    private val bounds = Rect()
    private var blurNode: RenderNode? = null

    /** Whether the blurred copy has nothing but the color of the window */
    private var isPlain = false

    /** Copies what [source] shows behind [area]. [offsetX] and [offsetY] go from [view] to [source] */
    @RequiresApi(Build.VERSION_CODES.S)
    fun record(source: BackdropSource, area: RectF, offsetX: Float, offsetY: Float) {
        val content = source.backdropNode
        if (content == null || area.isEmpty) {
            // The source records itself later in this same frame, so draw again to pick it up
            if (view.isHardwareAccelerated && !area.isEmpty) view.postInvalidateOnAnimation()
            return
        }
        val node = blurNode ?: RenderNode("GlassSurface").also {
            val radius = BLUR_RADIUS.dpToPx
            it.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
            blurNode = it
            view.invalidate()
        }
        area.roundOut(bounds)
        val isSamePlace = !node.setPosition(bounds)
        // Bars leave the screen as a page is scrolled, and would keep blurring all of it on every frame
        val isApart = bounds.right <= offsetX || bounds.left >= offsetX + content.width ||
            bounds.bottom <= offsetY || bounds.top >= offsetY + content.height
        if (isApart && isPlain && isSamePlace && node.hasDisplayList()) return
        isPlain = isApart
        val canvas = node.beginRecording()
        try {
            canvas.drawColor(windowColor)
            if (!isApart) {
                canvas.translate(offsetX - bounds.left, offsetY - bounds.top)
                canvas.drawRenderNode(content)
            }
        } finally {
            node.endRecording()
        }
    }

    /** Only the blurred content, for a view with a tint of its own. @return whether there was any */
    fun drawBackdrop(canvas: Canvas, source: BackdropSource?): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || source?.isBackdropEnabled != true) return false
        val node = blurNode?.takeIf { it.hasDisplayList() && canvas.isHardwareAccelerated } ?: return false
        canvas.drawRenderNode(node)
        return true
    }

    /** @param solidity from 0, for the usual glass, to 1 for an opaque surface */
    fun draw(canvas: Canvas, shape: Path, source: BackdropSource?, solidity: Float = 0f) {
        var alpha = 255
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && source?.isBackdropEnabled == true && solidity < 1f) {
            val node = blurNode?.takeIf { it.hasDisplayList() }
            // A picture of the screen, such as the one that animates it as it closes, can't have the
            // blur. What's behind shows through all the same, or the surface would suddenly darken.
            val isPicture = !canvas.isHardwareAccelerated
            if (node != null || isPicture) {
                if (!isPicture) canvas.withClip(shape) { drawRenderNode(node!!) }
                val tint = if (isButton) level.buttonTint else tintAlpha(color)
                alpha = (tint + (255 - tint) * solidity).toInt()
            }
        }
        tintPaint.color = ColorUtils.setAlphaComponent(color, alpha)
        canvas.drawPath(shape, tintPaint)
        shape.computeBounds(shapeBounds, true)
        // Half of the stroke falls outside
        canvas.withClip(shape) { drawPath(shape, edge.paint(shapeBounds.top, shapeBounds.bottom, scale = 2f)) }
    }

    companion object {
        private const val BLUR_RADIUS = 20f

        /** Kept here since every frame needs it. Surfaces on screen may only notice once recreated */
        var level = GlassLevel.DEFAULT

        /** Whether blurring is wanted, available, and worth its cost */
        fun isAvailable(context: Context) = isSupported && !context.powerManager.isPowerSaveMode

        /** Leaves out the battery saver, which has to be asked to the system */
        val isSupported get() = level != GlassLevel.OFF && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        /** Opacity of the tint over the blurred content */
        fun tintAlpha(@ColorInt surface: Int) = if (isLight(surface)) level.lightTint else level.darkTint

        /** For the round buttons over the backdrop of a page, which is blurred already */
        @ColorInt
        fun buttonColor(context: Context) =
            ColorUtils.setAlphaComponent(context.getResourceColor(R.attr.colorFloatingSurface), level.buttonTint)

        private fun isLight(@ColorInt surface: Int) = ColorUtils.calculateLuminance(surface) > 0.5
    }
}
