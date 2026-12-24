package eu.kanade.tachiyomi.widget

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.transition.TransitionValues
import android.transition.Visibility
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import androidx.annotation.Keep
import androidx.core.animation.doOnEnd

/**
 * Has the menus grow whole out of what they were opened from, and leave without getting in the way of what comes next.
 *
 * The one of the system uncovers them little by little, which cuts their text and leaves them without the rounded
 * corners until the end.
 */
@Keep
class MenuTransition(context: Context, attrs: AttributeSet?) : Visibility(context, attrs) {

    override fun onAppear(
        sceneRoot: ViewGroup,
        view: View,
        startValues: TransitionValues?,
        endValues: TransitionValues?,
    ): Animator {
        // Relative to the window of the menu
        epicenter?.let {
            view.pivotX = (it.exactCenterX() - view.left).coerceIn(0f, view.width.toFloat())
            view.pivotY = (it.exactCenterY() - view.top).coerceIn(0f, view.height.toFloat())
        }
        val fade = ObjectAnimator.ofFloat(view, View.ALPHA, 0f, 1f)
        fade.duration = FADE_IN_DURATION
        fade.interpolator = LinearInterpolator()
        return AnimatorSet().apply {
            playTogether(
                fade,
                *listOf(View.SCALE_X, View.SCALE_Y).map { scale ->
                    ObjectAnimator.ofFloat(view, scale, START_SCALE, 1f).apply {
                        duration = GROW_DURATION
                        interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
                    }
                }.toTypedArray(),
            )
            doOnEnd {
                view.alpha = 1f
                view.scaleX = 1f
                view.scaleY = 1f
            }
        }
    }

    override fun onDisappear(
        sceneRoot: ViewGroup,
        view: View,
        startValues: TransitionValues?,
        endValues: TransitionValues?,
    ): Animator = ObjectAnimator.ofFloat(view, View.ALPHA, view.alpha, 0f).apply {
        duration = FADE_OUT_DURATION
        interpolator = LinearInterpolator()
    }

    private companion object {
        const val START_SCALE = 0.88f
        const val GROW_DURATION = 220L
        const val FADE_IN_DURATION = 90L
        const val FADE_OUT_DURATION = 80L
    }
}
