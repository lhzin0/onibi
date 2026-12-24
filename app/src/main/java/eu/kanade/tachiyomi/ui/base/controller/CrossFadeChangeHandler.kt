package eu.kanade.tachiyomi.ui.base.controller

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import androidx.core.animation.doOnCancel
import androidx.core.animation.doOnEnd
import androidx.interpolator.view.animation.LinearOutSlowInInterpolator
import com.bluelinelabs.conductor.ControllerChangeHandler
import com.bluelinelabs.conductor.changehandler.AnimatorChangeHandler
import eu.kanade.tachiyomi.ui.main.MainActivity
import kotlin.math.roundToLong

class CrossFadeChangeHandler : AnimatorChangeHandler {
    constructor() : super()
    constructor(removesFromViewOnPush: Boolean) : super(removesFromViewOnPush)
    constructor(duration: Long) : super(duration)
    constructor(duration: Long, removesFromViewOnPush: Boolean) : super(
        duration,
        removesFromViewOnPush,
    )

    override fun getAnimator(
        container: ViewGroup,
        from: View?,
        to: View?,
        isPush: Boolean,
        toAddedToContainer: Boolean,
    ): Animator {
        // The page follows the finger until it's let go, or an animation was cut short
        val animatorSet = if (!isPush && from != null && from.x != 0f) {
            finishMoving(from, to, toAddedToContainer)
        } else {
            slide(from, to, isPush, toAddedToContainer)
        }
        animatorSet.doOnCancel { to?.x = 0f }
        animatorSet.doOnEnd { to?.x = 0f }
        return animatorSet
    }

    /**
     * The page below stays opaque while the one above fades. With both see-through at once, the window would show
     * behind them, and the screen would blink when they have a color of their own.
     */
    private fun slide(from: View?, to: View?, isPush: Boolean, toAddedToContainer: Boolean): AnimatorSet {
        val animatorSet = AnimatorSet()
        val direction = if (isPush) 1f else -1f
        val duration = if (isPush) PUSH_DURATION else POP_DURATION
        if (to != null) {
            val distance = to.width * (if (isPush) FRONT_DISTANCE else BACK_DISTANCE)
            if (isPush) {
                animatorSet.play(fade(to, if (toAddedToContainer) 0f else to.alpha, 1f, FADE_IN_DURATION))
            } else {
                to.alpha = 1f
            }
            animatorSet.play(move(to, direction * distance, 0f, duration))
        }
        if (from != null) {
            val distance = from.width * (if (isPush) BACK_DISTANCE else FRONT_DISTANCE)
            val fade = fade(from, from.alpha, 0f, FADE_OUT_DURATION)
            // By then the page above covers it, unless that one has no background
            if (isPush) fade.startDelay = FADE_IN_DURATION - FADE_OUT_DURATION / 2
            animatorSet.play(fade)
            animatorSet.play(move(from, 0f, -direction * distance, duration))
        }
        return animatorSet
    }

    private fun fade(view: View, from: Float, to: Float, duration: Long) =
        ObjectAnimator.ofFloat(view, View.ALPHA, from, to).also {
            it.duration = duration
            it.interpolator = LinearInterpolator()
        }

    private fun move(view: View, from: Float, to: Float, duration: Long) =
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, from, to).also {
            it.duration = duration
            it.interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
        }

    private fun finishMoving(from: View, to: View?, toAddedToContainer: Boolean): AnimatorSet {
        val animatorSet = AnimatorSet()
        val end = from.width * 0.2f
        animatorSet.play(ObjectAnimator.ofFloat(from, View.ALPHA, 0f))
        animatorSet.play(ObjectAnimator.ofFloat(from, View.TRANSLATION_X, end))
        if (to != null) {
            animatorSet.play(ObjectAnimator.ofFloat(to, View.ALPHA, if (toAddedToContainer) 0f else to.alpha, 1f))
            animatorSet.play(
                ObjectAnimator.ofFloat(to, View.TRANSLATION_X, from.translationX - to.width * 0.2f, 0f),
            )
        }
        animatorSet.duration = if (end == 0f) 150L else ((end - from.x) / end * 150f).roundToLong().coerceIn(0L, 150L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            animatorSet.interpolator = if (MainActivity.backVelocity != 0f) {
                DecelerateInterpolator(MainActivity.backVelocity)
            } else {
                LinearOutSlowInInterpolator()
            }
        }
        return animatorSet
    }

    override fun resetFromView(from: View) {
        from.translationX = 0f
    }

    override fun copy(): ControllerChangeHandler =
        CrossFadeChangeHandler(animationDuration, removesFromViewOnPush)

    private companion object {
        const val PUSH_DURATION = 300L
        const val POP_DURATION = 250L
        const val FADE_IN_DURATION = 160L
        const val FADE_OUT_DURATION = 120L

        /** How far the page on top goes, as a part of its width, and the one below it */
        const val FRONT_DISTANCE = 0.12f
        const val BACK_DISTANCE = 0.05f
    }
}
