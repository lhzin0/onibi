package eu.kanade.tachiyomi.widget

import android.graphics.Canvas
import android.graphics.RenderNode
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi

/** Exposes what a view draws as a [RenderNode], so that a [GlassSurface] above it can blur it */
interface BackdropSource {
    val isBackdropEnabled: Boolean

    /** The recorded content, or null when there's nothing usable to draw */
    @get:RequiresApi(Build.VERSION_CODES.S)
    val backdropNode: RenderNode?

    /** Recording is on for as long as any [user] needs it */
    fun setBackdropUser(user: View, isActive: Boolean)
}

class BackdropRecorder(private val view: View) : BackdropSource {

    private var contentNode: RenderNode? = null
    private val activeUsers = mutableSetOf<View>()

    val users: Set<View> get() = activeUsers

    override val isBackdropEnabled get() = activeUsers.isNotEmpty()

    override fun setBackdropUser(user: View, isActive: Boolean) {
        val wasEnabled = isBackdropEnabled
        val changed = if (isActive) activeUsers.add(user) else activeUsers.remove(user)
        if (!changed) return
        if (wasEnabled && !isBackdropEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            contentNode?.discardDisplayList()
        }
        view.invalidate()
    }

    @get:RequiresApi(Build.VERSION_CODES.S)
    override val backdropNode: RenderNode?
        get() = contentNode?.takeIf { isBackdropEnabled && it.hasDisplayList() }

    fun canRecord(canvas: Canvas) =
        isBackdropEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && canvas.isHardwareAccelerated

    /** Draws [content] through the recorded node */
    @RequiresApi(Build.VERSION_CODES.S)
    inline fun draw(canvas: Canvas, content: (Canvas) -> Unit) {
        val node = prepareNode()
        val recordingCanvas = node.beginRecording()
        try {
            // Views only do this for their own node, and without it their children lose their shadows
            recordingCanvas.enableZ()
            content(recordingCanvas)
            recordingCanvas.disableZ()
        } finally {
            node.endRecording()
        }
        canvas.drawRenderNode(node)
    }

    @PublishedApi
    @RequiresApi(Build.VERSION_CODES.S)
    internal fun prepareNode(): RenderNode {
        val node = contentNode ?: RenderNode("BackdropSource").also { contentNode = it }
        node.setPosition(0, 0, view.width, view.height)
        return node
    }
}
