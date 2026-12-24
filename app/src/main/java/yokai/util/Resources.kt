package yokai.util

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap

/**
 * Create a painter from a drawable resource.
 * Use this only if [androidx.compose.ui.res.painterResource] doesn't work.
 *
 * The bitmap is only made once it's drawn, as most of them are for what rarely happens.
 *
 * @param id the resource identifier
 *
 * @return the painter associated with the resource
 */
@Composable
fun rememberResourceBitmapPainter(@DrawableRes id: Int): Painter {
    val context = LocalContext.current
    return remember(context, id) {
        LazyPainter {
            val drawable = ContextCompat.getDrawable(context, id)
                ?: throw Resources.NotFoundException()
            BitmapPainter(drawable.toBitmap().asImageBitmap())
        }
    }
}

/** Waits until it's needed to [create] what it paints */
internal class LazyPainter(create: () -> Painter) : Painter() {
    private val painter by lazy(LazyThreadSafetyMode.NONE, create)
    private var alpha = 1f
    private var colorFilter: ColorFilter? = null

    override val intrinsicSize get() = painter.intrinsicSize

    override fun applyAlpha(alpha: Float): Boolean {
        this.alpha = alpha
        return true
    }

    override fun applyColorFilter(colorFilter: ColorFilter?): Boolean {
        this.colorFilter = colorFilter
        return true
    }

    override fun DrawScope.onDraw() {
        with(painter) { draw(size, alpha, colorFilter) }
    }
}
