package yokai.presentation.settings.appearance

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.Themes
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.widget.floatingIndicatorColor
import eu.kanade.tachiyomi.widget.floatingSelectedItemColor
import yokai.presentation.theme.customColorScheme

/** What's needed of a theme to show how the app looks with it */
@Immutable
data class PreviewColors(
    val background: Color,
    val text: Color,
    val bars: Color,
    val selection: Color,
    val onSelection: Color,
    val accent: Color,
    val onAccent: Color,
)

/** Colours of the theme in use */
fun Context.previewColors() = PreviewColors(
    background = color(R.attr.background),
    text = color(R.attr.colorOnBackground),
    bars = color(R.attr.colorFloatingSurface),
    selection = Color(floatingIndicatorColor()),
    onSelection = Color(floatingSelectedItemColor()),
    accent = color(R.attr.colorSecondary),
    onAccent = color(R.attr.colorOnSecondary),
)

/** Colours of a theme that may not be the one in use */
fun Context.previewColorsOf(theme: Themes, isDark: Boolean, isAmoled: Boolean, customColor: Int): PreviewColors {
    // Its resources only have the right colours while it's in use
    if (theme == Themes.CUSTOM) return customColorScheme(customColor, isDark).toPreviewColors(this, isDark && isAmoled)
    val configuration = Configuration(resources.configuration)
    configuration.uiMode = if (isDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    val themed = createConfigurationContext(configuration)
    themed.setTheme(theme.styleRes)
    if (isDark && isAmoled) themed.theme.applyStyle(R.style.ThemeOverlay_Tachiyomi_Amoled, true)
    return themed.previewColors()
}

/** The same choices as in the styles Theme.Tachiyomi.Custom and ThemeOverlay.Tachiyomi.Amoled */
fun ColorScheme.toPreviewColors(context: Context, isAmoled: Boolean): PreviewColors {
    val bars = when {
        isAmoled -> Color(context.getColor(R.color.floatingSurfaceAmoled))
        surface.luminance() > 0.5f -> surfaceContainerHighest
        else -> surfaceContainerHigh
    }
    val base = if (isAmoled) ColorUtils.setAlphaComponent(primary.toArgb(), 51) else secondaryContainer.toArgb()
    return PreviewColors(
        background = if (isAmoled) Color.Black else surface,
        text = onSurface,
        bars = bars,
        selection = Color(floatingIndicatorColor(bars.toArgb(), base, primary.toArgb())),
        onSelection = primary,
        accent = primary,
        onAccent = onPrimary,
    )
}

private fun Context.color(attribute: Int) = Color(getResourceColor(attribute))
