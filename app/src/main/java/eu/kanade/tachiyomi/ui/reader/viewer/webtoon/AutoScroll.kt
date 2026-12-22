package eu.kanade.tachiyomi.ui.reader.viewer.webtoon

import android.view.Choreographer
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.min

/** Turns the time between frames into whole pixels, carrying over what's left of each */
class AutoScrollStepper(private val density: Float) {

    private var lastFrameNanos = 0L
    private var remainder = 0f

    fun reset() {
        lastFrameNanos = 0L
        remainder = 0f
    }

    /** @return how much to scroll for the frame at [frameNanos], going at the given [speed] */
    fun step(frameNanos: Long, speed: Int): Int {
        val elapsed = if (lastFrameNanos == 0L) 0L else frameNanos - lastFrameNanos
        lastFrameNanos = frameNanos
        // After a hiccup, carry on from where it was instead of jumping ahead
        val seconds = min(elapsed, MAX_FRAME_NANOS) / 1_000_000_000f
        val distance = speed.coerceIn(MIN_SPEED, MAX_SPEED) * DP_PER_SECOND * density * seconds + remainder
        remainder = distance - distance.toInt()
        return distance.toInt()
    }

    companion object {
        const val MIN_SPEED = 1
        const val MAX_SPEED = 10
        const val DEFAULT_SPEED = 3
        private const val DP_PER_SECOND = 30f
        private const val MAX_FRAME_NANOS = 50_000_000L
    }
}

/** Scrolls [recycler] down by itself, at a steady pace, for as long as it's running */
class AutoScroll(
    private val recycler: WebtoonRecyclerView,
    private val hasMoreToLoad: () -> Boolean,
    private val onEndReached: () -> Unit,
) {

    var speed = AutoScrollStepper.DEFAULT_SPEED

    var isRunning = false
        private set

    private val stepper = AutoScrollStepper(recycler.resources.displayMetrics.density)
    private val frameCallback = Choreographer.FrameCallback(::onFrame)

    fun start() {
        if (isRunning) return
        isRunning = true
        stepper.reset()
        recycler.keepScreenOn = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stop() {
        if (!isRunning) return
        isRunning = false
        recycler.keepScreenOn = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    private fun onFrame(frameNanos: Long) {
        if (!isRunning) return
        // Wait for the finger, for the scroll it leaves behind, and for anything opened above
        val isHeld = recycler.isTouched ||
            recycler.scrollState != RecyclerView.SCROLL_STATE_IDLE ||
            !recycler.hasWindowFocus()
        if (isHeld) {
            stepper.reset()
        } else {
            val distance = stepper.step(frameNanos, speed)
            when {
                recycler.canScrollVertically(1) -> if (distance > 0) recycler.scrollBy(0, distance)

                // The next chapter may still be on its way
                !hasMoreToLoad() -> {
                    stop()
                    onEndReached()
                    return
                }
            }
        }
        // Whatever was reached by scrolling may have stopped it
        if (isRunning) Choreographer.getInstance().postFrameCallback(frameCallback)
    }
}
