package eu.kanade.tachiyomi.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.RenderNode
import android.os.Build
import android.util.AttributeSet
import android.view.View
import androidx.annotation.RequiresApi
import com.bluelinelabs.conductor.ChangeHandlerFrameLayout

/** Controller container whose content shows through [FloatingBottomNavigationView] */
class BackdropSourceLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : ChangeHandlerFrameLayout(context, attrs), BackdropSource {

    private val recorder = BackdropRecorder(this)

    override val isBackdropEnabled get() = recorder.isBackdropEnabled

    @get:RequiresApi(Build.VERSION_CODES.S)
    override val backdropNode: RenderNode? get() = recorder.backdropNode

    override fun setBackdropUser(user: View, isActive: Boolean) = recorder.setBackdropUser(user, isActive)

    override fun dispatchDraw(canvas: Canvas) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && recorder.canRecord(canvas)) {
            recorder.draw(canvas) { super.dispatchDraw(it) }
        } else {
            super.dispatchDraw(canvas)
        }
    }
}
