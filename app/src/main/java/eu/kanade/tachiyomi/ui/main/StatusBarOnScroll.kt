package eu.kanade.tachiyomi.ui.main

import android.animation.ValueAnimator
import android.app.Activity
import android.os.Build
import android.view.View
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsCompat.Type.statusBars
import androidx.core.view.WindowInsetsControllerCompat
import eu.kanade.tachiyomi.ui.base.ExpandedAppBarLayout
import eu.kanade.tachiyomi.util.system.dpToPx
import kotlin.math.abs
import kotlin.math.sign

/**
 * Hides the status bar as a page is scrolled down, and brings it back as it's scrolled up.
 *
 * Pages where a part of the top bar never leaves don't ask for it, see [ExpandedAppBarLayout.staysBelowClock].
 *
 * Pages keep the room of the status bar either way, or everything would jump each time.
 *
 * shortcut: only from Android 11, as hiding it before that resizes the window. The shade behind it still
 * keeps the clock readable there.
 *
 * @param onShownChanged gets how much of the bar is shown, from 0 to 1, as it changes
 */
class StatusBarOnScroll(private val activity: Activity, private val onShownChanged: (Float) -> Unit) {

    private val isSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    private val direction = ScrollDirection(TOGGLE_DISTANCE.dpToPx)
    private val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
    private var animator: ValueAnimator? = null
    private var shown = 1f
    private var isHidden = false

    /** @param root holds every page, and gets the insets as if the status bar was always there */
    fun attach(root: View) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        // Otherwise the window ends below the camera once the bar is gone
        activity.window.attributes = activity.window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        // The window outlives a change of theme, and would keep the bar hidden
        controller.show(statusBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets -> insets.withStatusBar() }
        ViewCompat.setWindowInsetsAnimationCallback(
            root,
            object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                override fun onProgress(
                    insets: WindowInsetsCompat,
                    runningAnimations: List<WindowInsetsAnimationCompat>,
                ) = insets.withStatusBar()
            },
        )
    }

    private fun WindowInsetsCompat.withStatusBar() = WindowInsetsCompat.Builder(this)
        .setInsets(statusBars(), getInsetsIgnoringVisibility(statusBars()))
        .build()

    /** @param dy how far the content went, positive when going down the page */
    fun onScrolled(dy: Int) {
        when (direction.add(dy)) {
            1 -> setHidden(true)
            -1 -> setHidden(false)
        }
    }

    fun show() {
        direction.reset()
        setHidden(false)
    }

    fun hide() {
        direction.reset()
        setHidden(true)
    }

    private fun setHidden(hide: Boolean) {
        if (!isSupported || hide == isHidden) return
        isHidden = hide
        if (hide) controller.hide(statusBars()) else controller.show(statusBars())
        animator?.cancel()
        animator = ValueAnimator.ofFloat(shown, if (hide) 0f else 1f).apply {
            duration = 200L
            addUpdateListener {
                shown = it.animatedValue as Float
                onShownChanged(shown)
            }
            start()
        }
    }

    private companion object {
        const val TOGGLE_DISTANCE = 12
    }
}

/** Tells a scroll in one direction from a finger that trembles: it only counts after [distance] without turning */
class ScrollDirection(private val distance: Int) {
    private var run = 0

    /** @return 1 or -1 once the scroll has gone far enough down or up, and 0 until then */
    fun add(dy: Int): Int {
        if (dy != 0 && dy.sign != run.sign) run = 0
        run = (run + dy).coerceIn(-distance, distance)
        return if (abs(run) >= distance) run.sign else 0
    }

    fun reset() {
        run = 0
    }
}
