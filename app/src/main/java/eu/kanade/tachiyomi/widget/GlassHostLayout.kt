package eu.kanade.tachiyomi.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.RenderNode
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.ViewParent
import androidx.annotation.RequiresApi
import androidx.coordinatorlayout.widget.CoordinatorLayout

/**
 * Root of a screen with glass surfaces of its own (see [GlassLayer]).
 *
 * What's below the first of them is what shows through all of them. The surfaces, and anything
 * above, are drawn apart: they can't be part of what they blur.
 */
class GlassHostLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : CoordinatorLayout(context, attrs), BackdropSource {

    private val recorder = BackdropRecorder(this)
    private val childrenAbove = mutableListOf<View>()
    private var isRecording = false

    /** Makes the surfaces more opaque, from 0 for the usual glass to 1, over content of any color */
    var glassSolidity = 0f

    override val isBackdropEnabled get() = recorder.isBackdropEnabled

    @get:RequiresApi(Build.VERSION_CODES.S)
    override val backdropNode: RenderNode? get() = recorder.backdropNode

    override fun setBackdropUser(user: View, isActive: Boolean) = recorder.setBackdropUser(user, isActive)

    override fun dispatchDraw(canvas: Canvas) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !recorder.canRecord(canvas)) {
            super.dispatchDraw(canvas)
            return
        }
        childrenAbove.clear()
        isRecording = true
        recorder.draw(canvas) { super.dispatchDraw(it) }
        isRecording = false
        canvas.enableZ()
        childrenAbove.forEach { drawChild(canvas, it, drawingTime) }
        canvas.disableZ()
        childrenAbove.clear()
    }

    override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean {
        if (isRecording && (childrenAbove.isNotEmpty() || recorder.users.any { it.isInside(child) })) {
            childrenAbove.add(child)
            return false
        }
        return super.drawChild(canvas, child, drawingTime)
    }

    private fun View.isInside(ancestor: View) =
        this === ancestor || generateSequence(parent, ViewParent::getParent).any { it === ancestor }
}
