package eu.kanade.tachiyomi.widget

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.View
import android.view.ViewTreeObserver
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import eu.kanade.tachiyomi.R

/**
 * Small blurred copy of what an activity shows, for the glass of the windows above it.
 *
 * Those can't use a [BackdropSource], as a render node isn't meant to be drawn by several windows.
 * The copy follows the activity while there's glass on screen, at a pace that keeps it cheap.
 */
class WindowBackdrop private constructor(private val activity: Activity) {

    val decorView: View = activity.window.decorView
    private val users = mutableSetOf<WindowGlassDrawable>()
    private var copiedAt = 0L
    private var isCopying = false
    private var isOutdated = false

    /** What the activity is copied to, kept as there may be ten copies a second */
    private var copyTarget: Bitmap? = null

    /** Null until the first copy is done */
    var bitmap: Bitmap? = null
        private set

    /** How much the windows above darken the activity. Menus opened from a dialog are above it too */
    val dimAmount: Float get() = users.maxOfOrNull { it.windowDimAmount } ?: 0f

    private val copyRunnable = Runnable { copy() }
    private val drawListener = ViewTreeObserver.OnDrawListener { requestCopy() }

    fun addUser(user: WindowGlassDrawable) {
        if (!users.add(user) || users.size > 1) return
        decorView.viewTreeObserver.addOnDrawListener(drawListener)
        prepare()
    }

    fun removeUser(user: WindowGlassDrawable) {
        if (!users.remove(user) || users.isNotEmpty()) return
        decorView.viewTreeObserver.removeOnDrawListener(drawListener)
        mainHandler.removeCallbacks(copyRunnable)
        isOutdated = false
        bitmap = null
        copyTarget = null
    }

    /** Has a copy ready, if possible, by the time a window that's about to open is drawn */
    fun prepare() {
        if (!GlassSurface.isAvailable(activity)) return
        if (bitmap == null || SystemClock.uptimeMillis() - copiedAt > MAX_AGE) copy()
    }

    private fun requestCopy() {
        if (isOutdated) return
        isOutdated = true
        val elapsed = SystemClock.uptimeMillis() - copiedAt
        mainHandler.postDelayed(copyRunnable, (MIN_INTERVAL - elapsed).coerceAtLeast(0L))
    }

    private fun copy() {
        // Tries again once the current one is done
        if (isCopying) return
        isOutdated = false
        val width = decorView.width / COPY_SCALE
        val height = decorView.height / COPY_SCALE
        if (width < BLUR_SCALE || height < BLUR_SCALE || !decorView.isAttachedToWindow) return
        isCopying = true
        copiedAt = SystemClock.uptimeMillis()
        val copy = copyTarget?.takeIf { it.width == width && it.height == height }
            ?: createBitmap(width, height).also { copyTarget = it }
        try {
            PixelCopy.request(
                activity.window,
                copy,
                { result ->
                    val blurred = if (result == PixelCopy.SUCCESS) blur(copy) else null
                    mainHandler.post { onCopied(blurred) }
                },
                blurHandler,
            )
        } catch (_: IllegalArgumentException) {
            // The window has no surface to copy, or not anymore
            isCopying = false
        }
    }

    private fun onCopied(blurred: Bitmap?) {
        isCopying = false
        if (blurred != null) {
            bitmap = blurred
            users.forEach(WindowGlassDrawable::invalidateSelf)
        }
        if (isOutdated) {
            isOutdated = false
            requestCopy()
        }
    }

    companion object {
        /** The copy is reduced in two steps, so that thin lines don't flicker as they move */
        private const val COPY_SCALE = 4
        private const val BLUR_SCALE = 3
        private const val BLUR_RADIUS = 3
        private const val MIN_INTERVAL = 100L
        private const val MAX_AGE = 300L

        private val mainHandler = Handler(Looper.getMainLooper())
        private val blurHandler by lazy { Handler(HandlerThread("WindowBackdrop").apply { start() }.looper) }

        fun of(context: Context): WindowBackdrop? {
            val activity = activityOf(context) ?: return null
            val decorView = activity.window.decorView
            return decorView.getTag(R.id.window_backdrop) as? WindowBackdrop
                ?: WindowBackdrop(activity).also { decorView.setTag(R.id.window_backdrop, it) }
        }

        private fun activityOf(context: Context) =
            generateSequence(context) { (it as? ContextWrapper)?.baseContext }.firstNotNullOfOrNull { it as? Activity }

        /** Reduces [source] further, and blurs it by averaging each pixel with its neighbours */
        internal fun blur(source: Bitmap): Bitmap {
            val small = source.scale(source.width / BLUR_SCALE, source.height / BLUR_SCALE)
            val width = small.width
            val height = small.height
            var pixels = IntArray(width * height)
            small.getPixels(pixels, 0, width, 0, 0, width, height)
            small.recycle()
            // Three passes are about as smooth as a gaussian blur
            repeat(3) {
                pixels = blurRows(pixels, width, height, BLUR_RADIUS)
                pixels = blurRows(pixels, height, width, BLUR_RADIUS)
            }
            return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        }
    }
}

/** Blurs the rows of an image, returning it transposed: a second call does its columns */
internal fun blurRows(pixels: IntArray, width: Int, height: Int, radius: Int): IntArray {
    val result = IntArray(pixels.size)
    val count = 2 * radius + 1
    for (y in 0 until height) {
        for (x in 0 until width) {
            var red = 0
            var green = 0
            var blue = 0
            for (offset in -radius..radius) {
                val pixel = pixels[y * width + (x + offset).coerceIn(0, width - 1)]
                red += pixel shr 16 and 0xFF
                green += pixel shr 8 and 0xFF
                blue += pixel and 0xFF
            }
            result[x * height + y] =
                (0xFF shl 24) or (red / count shl 16) or (green / count shl 8) or (blue / count)
        }
    }
    return result
}
