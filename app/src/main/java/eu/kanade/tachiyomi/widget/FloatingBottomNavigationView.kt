package eu.kanade.tachiyomi.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.view.animation.PathInterpolator
import androidx.core.graphics.withSave
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.google.android.material.bottomnavigation.BottomNavigationView
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.main.ScrollDirection
import eu.kanade.tachiyomi.util.system.dpToPx
import kotlin.math.max
import kotlin.math.min
import android.R as AR

/**
 * Bottom navigation drawn as a floating capsule of frosted glass.
 *
 * The view itself still spans the full width down to the screen's edge: the space around the
 * capsule and the system inset are part of its padding. That way [getHeight], [getY] and
 * [getTranslationY] keep meaning "space taken at the bottom of the screen", which is what
 * controllers rely on to pad lists, place sheets and hide the bar while scrolling.
 *
 * Without blur support (below Android 12, or in battery saver) the capsule is opaque.
 */
class FloatingBottomNavigationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : BottomNavigationView(context, attrs) {

    private val sideMargin = resources.getDimensionPixelSize(R.dimen.floating_nav_side_margin)
    private val bottomMargin = resources.getDimensionPixelSize(R.dimen.floating_nav_bottom_margin)

    private val capsule = RectF()
    private val capsulePath = Path()

    private val glass = GlassSurface(this)

    /** Content to blur behind the capsule */
    var backdropSource: BackdropSourceLayout? = null
        set(value) {
            field?.setBackdropUser(this, false)
            field = value
            updateBlurState()
        }

    /** Height of the system bar below the capsule */
    var systemBottomInset = 0
        set(value) {
            field = value
            updatePadding(bottom = bottomMargin + value)
        }

    private var openModals = 0
    private var modalAnimator: ValueAnimator? = null

    /**
     * 0 while nothing covers the bar, 1 once a modal has pushed it off the screen. Only moves what is
     * drawn: [getTranslationY] belongs to the controllers, and is read as the space the bar takes.
     */
    private var modalOffset = 0f
        set(value) {
            field = value
            invalidateOutline()
            invalidate()
        }

    private val drawnOffset get() = modalOffset * height

    val capsuleHeight get() = capsule.height()

    /** From 0, in its place, to 1 once it can't be seen */
    val hiddenFraction get() = if (isVisible) max(modalOffset, slideFraction) else 1f

    /** How far the bar went on its way out as a page is scrolled, from 0 to 1 */
    val slideFraction get() = if (height == 0) 0f else (translationY / height).coerceIn(0f, 1f)

    private val scrollDirection = ScrollDirection(SLIDE_AFTER_DISTANCE.dpToPx)
    private var slideAnimator: ValueAnimator? = null
    private var isSliding = false

    /** Whether the bar is out of the screen, or on its way out */
    var isSlidOut = false
        private set

    /**
     * Hides the whole bar once a page is scrolled down, and brings it back as it's scrolled up.
     *
     * @param dy how far the content went, positive when going down the page
     * @param onSlide called for each frame of the animation
     */
    fun onScrolled(dy: Int, onSlide: () -> Unit) {
        when (scrollDirection.add(dy)) {
            1 -> slide(true, onSlide)
            -1 -> slide(false, onSlide)
        }
    }

    fun slideIn(onSlide: () -> Unit) {
        scrollDirection.reset()
        slide(false, onSlide)
    }

    private fun slide(out: Boolean, onSlide: () -> Unit) {
        if (out == isSlidOut) return
        isSlidOut = out
        slideAnimator?.cancel()
        slideAnimator = ValueAnimator.ofFloat(translationY, if (out) height.toFloat() else 0f).apply {
            duration = if (out) SLIDE_OUT_DURATION else SLIDE_IN_DURATION
            interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
            addUpdateListener {
                isSliding = true
                translationY = it.animatedValue as Float
                isSliding = false
                onSlide()
            }
            start()
        }
    }

    override fun setTranslationY(translationY: Float) {
        // Another page took over
        if (!isSliding) {
            slideAnimator?.cancel()
            scrollDirection.reset()
            isSlidOut = translationY > 0f
        }
        super.setTranslationY(translationY)
        if (joinedPanels.isNotEmpty()) invalidate()
    }

    private class JoinedPanel(val shownAlpha: Float, val bottom: Float)

    /** Panels whose surface goes on behind the items, in place of the bar's own */
    private val joinedPanels = mutableMapOf<View, JoinedPanel>()

    private val ownGlassAlpha get() = 1f - (joinedPanels.values.maxOfOrNull { it.shownAlpha } ?: 0f)

    /**
     * Draws only the items, as [panel] paints the surface below them.
     *
     * @param shownAlpha how much of the panel can be seen: the bar's own surface makes up for the rest
     * @param bottom where that surface ends, relative to this view
     */
    fun joinPanel(panel: View, shownAlpha: Float, bottom: Float) {
        val current = joinedPanels[panel]
        if (current?.shownAlpha == shownAlpha && current.bottom == bottom) return
        joinedPanels[panel] = JoinedPanel(shownAlpha, bottom)
        invalidateOutline()
        invalidate()
    }

    fun leavePanel(panel: View) {
        if (joinedPanels.remove(panel) == null) return
        invalidateOutline()
        invalidate()
    }

    /** The window only keeps the focus when no modal is left, so a missed [onModalHidden] can't hide the bar for good */
    private val restoreAfterModals = Runnable {
        if (hasWindowFocus() && openModals > 0) {
            openModals = 0
            animateModalOffset(0f)
        }
    }

    private var isShownToUser = false

    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        // Any frame may have moved the content, and the blurred copy isn't refreshed by itself.
        // Recording doesn't invalidate the view, so this doesn't cause frames on its own.
        val source = backdropSource?.takeIf { it.isBackdropEnabled }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && source != null) {
            // Both views share the same parent
            glass.record(source, capsule, source.x - x, source.y - y)
        }
        true
    }

    init {
        background = null
        elevation = 6f.dpToPx
        // The one of the library only goes behind the icon
        isItemActiveIndicatorEnabled = false
        val selection = GradientDrawable().apply {
            cornerRadius = 28f.dpToPx
            setColor(context.floatingIndicatorColor())
        }
        itemBackground = StateListDrawable().apply {
            addState(intArrayOf(AR.attr.state_checked), InsetDrawable(selection, 5.dpToPx))
        }
        useFloatingSelectionColors()
        updatePadding(left = sideMargin, right = sideMargin, bottom = bottomMargin)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(
                    capsule.left.toInt(),
                    (capsule.top + drawnOffset).toInt(),
                    capsule.right.toInt(),
                    (capsule.bottom + drawnOffset).toInt(),
                    capsule.height() / 2f,
                )
                outline.alpha = ownGlassAlpha
            }
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        capsule.set(
            paddingLeft.toFloat(),
            paddingTop.toFloat(),
            (width - paddingRight).toFloat(),
            (height - paddingBottom).toFloat(),
        )
        val radius = capsule.height() / 2f
        capsulePath.reset()
        capsulePath.addRoundRect(capsule, radius, radius, Path.Direction.CW)
        invalidateOutline()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(preDrawListener)
        updateBlurState()
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(preDrawListener)
        backdropSource?.setBackdropUser(this, false)
        super.onDetachedFromWindow()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        isShownToUser = isVisible
        updateBlurState()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        // Battery saver may have been toggled in the meantime
        if (hasWindowFocus) updateBlurState()
        removeCallbacks(restoreAfterModals)
        if (hasWindowFocus && openModals > 0) postDelayed(restoreAfterModals, 500L)
    }

    private fun updateBlurState() {
        backdropSource?.setBackdropUser(
            this,
            isShownToUser && isAttachedToWindow && GlassSurface.isAvailable(context),
        )
        invalidate()
    }

    fun onModalShown() {
        if (++openModals == 1) animateModalOffset(1f)
    }

    fun onModalHidden() {
        if (openModals > 0 && --openModals == 0) animateModalOffset(0f)
    }

    private fun animateModalOffset(target: Float) {
        modalAnimator?.cancel()
        modalAnimator = ValueAnimator.ofFloat(modalOffset, target).apply {
            duration = 200L
            addUpdateListener { modalOffset = it.animatedValue as Float }
            start()
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (modalOffset >= 1f) return
        canvas.withSave {
            // Items slide out below the surface they're on
            joinedPanels.values.filter { it.shownAlpha == 1f }.maxOfOrNull { it.bottom }
                ?.let { clipRect(0f, -height.toFloat(), width.toFloat(), it) }
            // On a panel, the items stay in their place and leave before it comes down over them
            val joined = 1f - ownGlassAlpha
            translate(0f, drawnOffset - joined * translationY)
            val itemsAlpha = 1f - joined * min(slideFraction * 3f, 1f)
            if (itemsAlpha < 1f) saveLayerAlpha(capsule, (itemsAlpha * 255).toInt())
            drawCapsule(this)
        }
    }

    private fun drawCapsule(canvas: Canvas) {
        val glassAlpha = ownGlassAlpha
        if (glassAlpha == 1f) {
            glass.draw(canvas, capsulePath, backdropSource)
        } else if (glassAlpha > 0f) {
            val layer = canvas.saveLayerAlpha(capsule, (glassAlpha * 255).toInt())
            glass.draw(canvas, capsulePath, backdropSource)
            canvas.restoreToCount(layer)
        }
        super.dispatchDraw(canvas)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // Let content next to the capsule be touched
        if (event.actionMasked == MotionEvent.ACTION_DOWN && !capsule.contains(event.x, event.y)) return false
        return super.dispatchTouchEvent(event)
    }

    private companion object {
        const val SLIDE_AFTER_DISTANCE = 12
        const val SLIDE_OUT_DURATION = 200L
        const val SLIDE_IN_DURATION = 250L
    }
}
