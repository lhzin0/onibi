package eu.kanade.tachiyomi.ui.more.stats

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.animation.PathInterpolator
import androidx.core.graphics.ColorUtils
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.max

/** Chapters read on each day of a week */
class WeekBarsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private class Day(val letter: String, val count: Int, val isToday: Boolean)

    private var days = emptyList<Day>()

    /** How much of the height each of the bars takes. They go from the ones of the last week to these */
    private var bars = FloatArray(0)
    private var barsBefore = FloatArray(0)
    private val change = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 300L
        interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
        addUpdateListener { invalidate() }
    }

    private fun barOf(index: Int): Float {
        val before = barsBefore.getOrElse(index) { 0f }
        return before + (bars[index] - before) * change.animatedFraction
    }

    private val accent = context.getResourceColor(R.attr.colorSecondary)
    private val onBackground = context.getResourceColor(R.attr.colorOnBackground)
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f, resources.displayMetrics)
    }
    private val textHeight = textPaint.fontMetrics.let { it.descent - it.ascent }

    fun setWeek(start: LocalDate, counts: List<Int>, today: LocalDate) {
        val locale = resources.configuration.locales[0]
        barsBefore = FloatArray(bars.size) { barOf(it) }
        val most = max(counts.maxOrNull() ?: 0, 1)
        bars = FloatArray(counts.size) { counts[it] / most.toFloat() }
        days = counts.mapIndexed { index, count ->
            val date = start.plusDays(index.toLong())
            val letter = date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale).uppercase(locale)
            Day(letter, count, date == today)
        }
        contentDescription = counts.withIndex().joinToString { (index, count) ->
            val name = start.plusDays(index.toLong()).dayOfWeek.getDisplayName(TextStyle.FULL, locale)
            "$name: $count"
        }
        change.start()
    }

    override fun onDetachedFromWindow() {
        change.end()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = (BARS_HEIGHT.dpToPx + 2 * (textHeight + TEXT_GAP.dpToPx)).toInt()
        setMeasuredDimension(getDefaultSize(suggestedMinimumWidth, widthMeasureSpec), resolveSize(height, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        if (days.isEmpty()) return
        val column = width / days.size.toFloat()
        val barWidth = (column * 0.56f).coerceAtMost(30f.dpToPx)
        val top = textHeight + TEXT_GAP.dpToPx
        val bottom = height - textHeight - TEXT_GAP.dpToPx
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        days.forEachIndexed { index, day ->
            val x = column * ((if (isRtl) days.lastIndex - index else index) + 0.5f)
            // Days without anything read keep a dot in their place
            val barHeight = max((bottom - top) * barOf(index), MIN_BAR.dpToPx)
            barPaint.color = when {
                day.count == 0 -> ColorUtils.setAlphaComponent(onBackground, 46)
                day.isToday -> accent
                else -> ColorUtils.setAlphaComponent(accent, 140)
            }
            val radius = minOf(barWidth, barHeight, 20f.dpToPx) / 2f
            canvas.drawRoundRect(x - barWidth / 2f, bottom - barHeight, x + barWidth / 2f, bottom, radius, radius, barPaint)
            textPaint.color = onBackground
            textPaint.isFakeBoldText = day.isToday
            if (day.count > 0) {
                canvas.drawText(day.count.toString(), x, bottom - barHeight - TEXT_GAP.dpToPx - textPaint.fontMetrics.descent, textPaint)
            }
            textPaint.color = if (day.isToday) accent else ColorUtils.setAlphaComponent(onBackground, 200)
            canvas.drawText(day.letter, x, height - textPaint.fontMetrics.descent, textPaint)
        }
    }

    private companion object {
        const val BARS_HEIGHT = 84f
        const val TEXT_GAP = 5f
        const val MIN_BAR = 6f
    }
}
