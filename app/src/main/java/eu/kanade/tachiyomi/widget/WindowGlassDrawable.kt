package eu.kanade.tachiyomi.widget

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.annotation.Keep
import androidx.core.content.res.use
import androidx.core.graphics.ColorUtils
import com.google.android.material.math.MathUtils.lerp
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.getResourceColor
import org.xmlpull.v1.XmlPullParser

/**
 * Frosted glass for the background of sheets, menus and dialogs, which are windows of their own:
 * the activity behind them blurred, a tint of the theme and, if it's rounded, a thin edge.
 *
 * All of it together is opaque, and lines up with any other in the same window. This way it also
 * works for the parts of a sheet that have to cover what scrolls below them.
 *
 * @see WindowBackdrop
 */
@Keep
class WindowGlassDrawable() : Drawable() {

    private var radius = 0f
    private val padding = Rect()
    private var context: Context? = null
    private var tint: Int? = null

    private val backdropPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var edge: GlassEdge? = null
    private val shape = RectF()
    private val matrix = Matrix()
    private var shaderBitmap: Bitmap? = null

    /** When the first copy came, if this had been drawn without it by then */
    private var clearingSince = 0L
    private var isDrawnOpaque = false

    private var host: View? = null
    private var view: View? = null
    private var backdrop: WindowBackdrop? = null
    private val location = IntArray(2)
    private val drawnLocation = IntArray(2)
    private val backdropLocation = IntArray(2)

    /** For windows whose views don't lead to the activity: the one in [context] is used instead */
    constructor(context: Context, radius: Float) : this() {
        this.context = context
        this.radius = radius
    }

    /**
     * For what isn't the background of a view, such as in Compose. It has to be drawn in the
     * coordinates of [host], and still needs a callback to know when to do it again.
     */
    constructor(host: View, radius: Float) : this(host.context, radius) {
        this.host = host
    }

    val windowDimAmount: Float
        get() {
            val params = view?.rootView?.layoutParams as? WindowManager.LayoutParams ?: return 0f
            return if (params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) params.dimAmount else 0f
        }

    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        // Sheets move without drawing their background again
        view?.getLocationOnScreen(location)
        if (!location.contentEquals(drawnLocation)) invalidateSelf()
        true
    }

    private val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = Unit
        override fun onViewDetachedFromWindow(v: View) = disconnect()
    }

    override fun inflate(r: Resources, parser: XmlPullParser, attrs: AttributeSet, theme: Resources.Theme?) {
        super.inflate(r, parser, attrs, theme)
        val array = theme?.obtainStyledAttributes(attrs, R.styleable.WindowGlassDrawable, 0, 0)
            ?: r.obtainAttributes(attrs, R.styleable.WindowGlassDrawable)
        array.use {
            radius = it.getDimension(R.styleable.WindowGlassDrawable_android_radius, 0f)
            padding.top = it.getDimensionPixelSize(R.styleable.WindowGlassDrawable_android_paddingTop, 0)
            padding.bottom = it.getDimensionPixelSize(R.styleable.WindowGlassDrawable_android_paddingBottom, 0)
        }
    }

    private fun connect() {
        val newView = host ?: generateSequence(callback) { (it as? Drawable)?.callback }.last() as? View
        if (newView === view) return
        disconnect()
        if (newView == null || !newView.isAttachedToWindow) return
        view = newView
        newView.addOnAttachStateChangeListener(attachListener)
        newView.viewTreeObserver.addOnPreDrawListener(preDrawListener)
        backdrop = WindowBackdrop.of(context ?: newView.context)
            ?.takeIf { GlassSurface.isAvailable(newView.context) }
            ?.also { it.addUser(this) }
    }

    private fun disconnect() {
        view?.removeOnAttachStateChangeListener(attachListener)
        view?.viewTreeObserver?.removeOnPreDrawListener(preDrawListener)
        backdrop?.removeUser(this)
        view = null
        backdrop = null
        shaderBitmap = null
        backdropPaint.shader = null
        clearingSince = 0L
        isDrawnOpaque = false
    }

    override fun draw(canvas: Canvas) {
        connect()
        val context = view?.context ?: context ?: return
        val surface = tint ?: context.getResourceColor(R.attr.colorFloatingSurface)
        shape.set(bounds)
        view?.getLocationOnScreen(drawnLocation)
        val bitmap = backdrop?.bitmap
        if (bitmap != null) {
            updateShader(bitmap)
            canvas.drawRoundRect(shape, radius, radius, backdropPaint)
            tintPaint.color = ColorUtils.setAlphaComponent(Color.BLACK, (backdrop!!.dimAmount * 255).toInt())
            canvas.drawRoundRect(shape, radius, radius, tintPaint)
        }
        tintPaint.color = ColorUtils.setAlphaComponent(
            surface,
            if (bitmap != null) lerp(255f, GlassSurface.tintAlpha(surface).toFloat(), clearness()).toInt() else 255,
        )
        isDrawnOpaque = isDrawnOpaque || bitmap == null
        canvas.drawRoundRect(shape, radius, radius, tintPaint)
        if (radius > 0f) {
            val edge = edge?.takeIf { it.surface == surface } ?: GlassEdge(surface).also { edge = it }
            val inset = edge.width / 2f
            shape.inset(inset, inset)
            canvas.drawRoundRect(shape, radius - inset, radius - inset, edge.paint(shape.top, shape.bottom))
        }
    }

    /** The copy may only come once the window is there already. The surface would blink if it changed at once. */
    private fun clearness(): Float {
        if (!isDrawnOpaque) return 1f
        val now = SystemClock.uptimeMillis()
        if (clearingSince == 0L) clearingSince = now
        val progress = ((now - clearingSince) / CLEAR_DURATION).coerceAtMost(1f)
        if (progress < 1f) invalidateSelf()
        return progress
    }

    private fun updateShader(bitmap: Bitmap) {
        val view = view ?: return
        val source = backdrop?.decorView ?: return
        if (bitmap !== shaderBitmap) {
            shaderBitmap = bitmap
            backdropPaint.shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        source.getLocationOnScreen(backdropLocation)
        matrix.setScale(source.width.toFloat() / bitmap.width, source.height.toFloat() / bitmap.height)
        matrix.postTranslate(
            (backdropLocation[0] - drawnLocation[0]).toFloat(),
            (backdropLocation[1] - drawnLocation[1]).toFloat(),
        )
        backdropPaint.shader.setLocalMatrix(matrix)
    }

    /** Replaces the surface's color. It's still the glass that decides how much of it is seen */
    override fun setTintList(tint: ColorStateList?) {
        this.tint = tint?.defaultColor
        invalidateSelf()
    }

    override fun getPadding(padding: Rect): Boolean {
        padding.set(this.padding)
        return padding.top != 0 || padding.bottom != 0
    }

    override fun getOutline(outline: Outline) = outline.setRoundRect(bounds, radius)

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        const val CLEAR_DURATION = 150f
    }
}
