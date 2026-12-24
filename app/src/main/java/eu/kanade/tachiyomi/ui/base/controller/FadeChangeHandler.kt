package eu.kanade.tachiyomi.ui.base.controller

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.view.View
import android.view.ViewGroup
import com.bluelinelabs.conductor.ControllerChangeHandler
import com.bluelinelabs.conductor.changehandler.AnimatorChangeHandler
import com.bluelinelabs.conductor.changehandler.FadeChangeHandler

/**
 * A variation of the original [FadeChangeHandler] that will cross fade two views, but keep
 * the from view's alpha as 0
 */
class FadeChangeHandler : AnimatorChangeHandler {
    constructor() : super()
    constructor(removesFromViewOnPush: Boolean) : super(removesFromViewOnPush)
    constructor(duration: Long) : super(duration)
    constructor(duration: Long, removesFromViewOnPush: Boolean) : super(duration, removesFromViewOnPush)

    override fun getAnimator(
        container: ViewGroup,
        from: View?,
        to: View?,
        isPush: Boolean,
        toAddedToContainer: Boolean,
    ): Animator {
        val animator = AnimatorSet()
        // The page below stays opaque while the one above fades, or the window would show behind both
        if (to != null) {
            if (isPush || from == null) {
                val start = if (toAddedToContainer) 0F else to.alpha
                animator.play(ObjectAnimator.ofFloat(to, View.ALPHA, start, 1f).setDuration(FADE_IN_DURATION))
            } else {
                to.alpha = 1f
            }
        }
        if (from != null && (!isPush || removesFromViewOnPush)) {
            val fade = ObjectAnimator.ofFloat(from, View.ALPHA, 0f).setDuration(FADE_OUT_DURATION)
            if (isPush && to != null) fade.startDelay = FADE_IN_DURATION - FADE_OUT_DURATION / 2
            animator.play(fade)
        }
        return animator
    }

    override fun resetFromView(from: View) {}

    override fun copy(): ControllerChangeHandler = eu.kanade.tachiyomi.ui.base.controller.FadeChangeHandler(
        animationDuration,
        removesFromViewOnPush,
    )

    private companion object {
        const val FADE_IN_DURATION = 160L
        const val FADE_OUT_DURATION = 120L
    }
}
