package eu.kanade.tachiyomi.ui.setting

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import kotlin.math.min
import android.R as AR

/** Puts the preferences on cards, one for each run of them between categories */
@SuppressLint("RestrictedApi")
class PreferenceCardDecoration(context: Context) : RecyclerView.ItemDecoration() {

    private val margin = context.resources.getDimensionPixelSize(R.dimen.settings_card_margin)
    private val radius = context.resources.getDimension(R.dimen.settings_card_corner)
    private val gap = 10.dpToPx
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getResourceColor(R.attr.colorSettingsCard)
    }
    private val dividerPaint = Paint().apply {
        color = context.getColorStateList(R.color.panel_card_surface).defaultColor
        strokeWidth = 1f.dpToPx
    }
    private val area = RectF()
    private val titleBounds = Rect()
    private val path = Path()

    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val adapter = parent.preferences ?: return
        val position = parent.preferencePosition(view)
        if (position < 0) return
        // Takes care of its own margins, such as to scroll up to the edges
        if ((adapter.getItem(position) as? ComposePreference)?.isOnCard == false) return
        outRect.set(margin, 0, margin, 0)
        if (!adapter.isRow(position)) {
            view.clipToOutline = false
            return
        }
        val isFirst = !adapter.isRow(position - 1)
        val isLast = !adapter.isRow(position + 1)
        // The title of a category brings its own space
        if (isFirst && !adapter.hasTitle(position - 1)) outRect.top = gap
        if (isLast && position == adapter.itemCount - 1) outRect.bottom = gap
        // Keeps the ripple inside of the card
        view.outlineProvider = RowOutline(isFirst, isLast, radius)
        view.clipToOutline = isFirst || isLast
    }

    override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val adapter = parent.preferences ?: return
        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            val position = parent.preferencePosition(child)
            if (position == RecyclerView.NO_POSITION && child.outlineProvider is RowOutline) {
                // Still there while it fades out
                area.set(child.left.toFloat(), child.top.toFloat(), child.right.toFloat(), child.bottom.toFloat())
                c.drawRect(area, paint)
                continue
            }
            if (!adapter.isRow(position)) continue
            val top = if (adapter.isRow(position - 1)) 0f else radius
            val bottom = if (adapter.isRow(position + 1)) 0f else radius
            area.set(child.left.toFloat(), child.top.toFloat(), child.right.toFloat(), child.bottom.toFloat())
            area.offset(child.translationX, child.translationY)
            if (top == 0f) {
                // Rows leave a gap between them while they move to where others were
                parent.preferenceView(child, position - 1)?.let { area.top = min(area.top, it.bottom + it.translationY) }
            }
            path.rewind()
            path.addRoundRect(
                area,
                floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom),
                Path.Direction.CW,
            )
            c.drawPath(path, paint)
            if (adapter.isRow(position + 1)) c.drawDivider(child)
        }
    }

    /** Lines up with the text of the row, leaving its icon out */
    private fun Canvas.drawDivider(row: View) {
        titleBounds.set(margin, 0, row.width - margin, 0)
        // Not isLaidOut, which a row that comes back to the screen as it was no longer is
        row.findViewById<View>(AR.id.title)?.takeIf { it.width > 0 }?.let { title ->
            titleBounds.set(0, 0, title.width, 0)
            (row as ViewGroup).offsetDescendantRectToMyCoords(title, titleBounds)
        }
        val isLtr = row.layoutDirection == View.LAYOUT_DIRECTION_LTR
        val startInset = if (isLtr) titleBounds.left else row.width - titleBounds.right
        val y = row.bottom + row.translationY
        drawRect(
            row.left + (if (isLtr) startInset else margin).toFloat(),
            y - dividerPaint.strokeWidth,
            row.right - (if (isLtr) margin else startInset).toFloat(),
            y,
            dividerPaint,
        )
    }

    /** They may come after something else, such as the header of the page */
    private val RecyclerView.preferences
        get() = (adapter as? ConcatAdapter)?.adapters?.lastOrNull() as? PreferenceGroupAdapter
            ?: adapter as? PreferenceGroupAdapter

    /** Negative for whatever isn't a preference */
    private fun RecyclerView.preferencePosition(view: View): Int {
        val position = getChildAdapterPosition(view)
        val itemsBefore = (adapter as? ConcatAdapter)?.adapters?.dropLast(1)?.sumOf { it.itemCount } ?: 0
        return if (position == RecyclerView.NO_POSITION) position else position - itemsBefore
    }

    /** The one that shows next to [neighbor], which most of the time is right before it */
    private fun RecyclerView.preferenceView(neighbor: View, position: Int): View? {
        val index = indexOfChild(neighbor)
        getChildAt(index - 1)?.let { if (preferencePosition(it) == position) return it }
        return (0 until childCount).firstNotNullOfOrNull { i ->
            getChildAt(i).takeIf { preferencePosition(it) == position }
        }
    }

    private fun PreferenceGroupAdapter.isRow(position: Int) =
        position in 0 until itemCount && getItem(position).let {
            it != null && it !is PreferenceCategory && (it as? ComposePreference)?.isOnCard != false
        }

    private fun PreferenceGroupAdapter.hasTitle(position: Int) =
        position in 0 until itemCount && !getItem(position)?.title.isNullOrBlank()

    /** Views only clip to evenly rounded outlines, so the corners that stay square are left outside of them */
    private class RowOutline(
        private val isFirst: Boolean,
        private val isLast: Boolean,
        private val radius: Float,
    ) : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            val hidden = radius.toInt() + 1
            outline.setRoundRect(
                0,
                if (isFirst) 0 else -hidden,
                view.width,
                if (isLast) view.height else view.height + hidden,
                radius,
            )
            outline.alpha = 0f
        }
    }
}
