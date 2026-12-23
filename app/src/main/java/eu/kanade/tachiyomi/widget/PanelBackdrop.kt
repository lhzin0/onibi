package eu.kanade.tachiyomi.widget

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.dpToPx
import kotlin.math.roundToInt

private const val BLUR_STEPS = 12
private const val BLUR_RADIUS = 20f
private const val DIM = 0.35f

/**
 * Blurs and slightly dims a screen as a panel opens above it, like what's behind the other floating
 * menus. It fades out instead when blurring isn't available.
 *
 * @param progress from 0, with the panel closed, to 1
 */
fun View.setBehindPanel(progress: Float) {
    val shown = progress.coerceIn(0f, 1f)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !GlassSurface.isAvailable(context)) {
        alpha = 1f - shown
        return
    }
    alpha = 1f - DIM * shown
    // Each radius is a new effect, so a few steps are enough
    val step = (shown * BLUR_STEPS).roundToInt()
    if (step == (getTag(R.id.panel_blur_step) as? Int ?: 0)) return
    setTag(R.id.panel_blur_step, step)
    val radius = (BLUR_RADIUS * step / BLUR_STEPS).dpToPx
    setRenderEffect(if (step == 0) null else RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
}
