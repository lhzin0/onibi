package eu.kanade.tachiyomi.widget

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import com.google.android.material.button.MaterialButton
import com.google.android.material.tabs.TabLayout
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.getResourceColor
import android.R as AR

private const val MIN_INDICATOR_CONTRAST = 1.2

/** Where the selection is on a track of its own, or has no icon to help it */
private const val STRONG_INDICATOR_CONTRAST = 2.0
private const val MIN_TEXT_CONTRAST = 4.5

/** The theme's colour for the selected item, strengthened where it would blend into a floating surface */
@ColorInt
fun Context.floatingIndicatorColor(isStrong: Boolean = false): Int {
    val minContrast = if (isStrong) STRONG_INDICATOR_CONTRAST else MIN_INDICATOR_CONTRAST
    val surface = getResourceColor(R.attr.colorFloatingSurface).opaque()
    val base = getResourceColor(R.attr.colorSecondaryContainer)
    val accent = getResourceColor(R.attr.colorSecondary)
    // Some of these colours are translucent: what matters is how they end up looking
    val candidates = (0..if (isStrong) 25 else 10)
        .map { ColorUtils.compositeColors(ColorUtils.blendARGB(base, accent, it * 0.04f), surface) }
    return candidates.firstOrNull { ColorUtils.calculateContrast(it, surface) >= minContrast } ?: candidates.last()
}

/** Colour for text over [floatingIndicatorColor]: the theme's own one, as long as it can be read */
@ColorInt
fun Context.onFloatingIndicatorColor(isStrong: Boolean = false): Int {
    val indicator = floatingIndicatorColor(isStrong)
    val candidates = listOf(R.attr.colorOnSecondaryContainer, R.attr.colorOnBackground)
        .map { getResourceColor(it).opaque() } + listOf(Color.WHITE, Color.BLACK)
    return candidates.firstOrNull { ColorUtils.calculateContrast(it, indicator) >= MIN_TEXT_CONTRAST }
        ?: candidates.maxBy { ColorUtils.calculateContrast(it, indicator) }
}

fun MaterialButton.useFloatingSelectionColors() {
    val states = arrayOf(intArrayOf(AR.attr.state_checked), intArrayOf())
    backgroundTintList = ColorStateList(states, intArrayOf(context.floatingIndicatorColor(isStrong = true), Color.TRANSPARENT))
    val content = ColorStateList(
        states,
        intArrayOf(context.onFloatingIndicatorColor(isStrong = true), context.getResourceColor(R.attr.tabBarIconInactive)),
    )
    setTextColor(content)
    iconTint = content
}

fun TabLayout.useFloatingSelectionColors() {
    setSelectedTabIndicatorColor(context.floatingIndicatorColor(isStrong = true))
    setTabTextColors(
        context.getColorStateList(R.color.panel_tab_text).defaultColor,
        context.onFloatingIndicatorColor(isStrong = true),
    )
}

private fun Int.opaque() = ColorUtils.setAlphaComponent(this, 255)
