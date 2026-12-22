package eu.kanade.tachiyomi.widget

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import androidx.core.view.children
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import eu.kanade.tachiyomi.util.system.dpToPx

/**
 * The buttons of a floating bar. When they don't fit with their icons and texts, as with large fonts,
 * only the texts are kept, other than the last one, which is an action and only keeps its icon.
 */
class CapsuleRow @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    LinearLayout(context, attrs) {

    private var isCompact = false
    private var iconSize = 0
    private var iconPadding = 0
    private var labels = emptyMap<MaterialButton, CharSequence>()

    private val buttons get() = children.filterIsInstance<MaterialButton>()

    override fun onFinishInflate() {
        super.onFinishInflate()
        labels = buttons.associateWith { it.text }
        iconSize = buttons.firstOrNull()?.iconSize ?: 0
        iconPadding = buttons.firstOrNull()?.iconPadding ?: 0
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            val fullWidth = buttons.filter { it.isVisible }.sumOf {
                it.paddingStart + it.paddingEnd + iconSize + iconPadding +
                    it.paint.measureText(labels[it].toString()).toDouble()
            }
            setCompact(fullWidth > MeasureSpec.getSize(widthMeasureSpec))
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun setCompact(compact: Boolean) {
        if (compact == isCompact) return
        isCompact = compact
        val action = buttons.last()
        buttons.filter { it != action }.forEach {
            // The icons get replaced as the selection changes, so they're not removed
            it.iconSize = if (compact) 1.dpToPx else iconSize
            it.iconPadding = if (compact) 0 else iconPadding
        }
        action.iconPadding = if (compact) 0 else iconPadding
        action.text = if (compact) null else labels[action]
        action.contentDescription = if (compact) labels[action] else null
    }
}
