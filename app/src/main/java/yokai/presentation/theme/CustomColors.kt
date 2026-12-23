package yokai.presentation.theme

import android.app.Activity
import androidx.annotation.ColorInt
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.hct.Hct
import eu.kanade.tachiyomi.R

/** Makes [R.style.Theme_Tachiyomi_Custom], which has to be set afterwards, use the colours that go with [seed] */
fun Activity.applyCustomColors(@ColorInt seed: Int) {
    // Tells the library whether it's light or dark
    setTheme(R.style.Theme_Tachiyomi)
    DynamicColors.applyToActivityIfAvailable(this, DynamicColorsOptions.Builder().setContentBasedSource(seed).build())
}

/** The same colours as [applyCustomColors], for showing them before they're used */
fun customColorScheme(@ColorInt seed: Int, isDark: Boolean): ColorScheme =
    dynamicColorScheme(seedColor = Color(seed), isDark = isDark, isAmoled = false, style = PaletteStyle.Content)

/** A colour to choose from, equally vivid and bright for every [hue] */
@ColorInt
fun seedOfHue(hue: Float): Int = Hct.from(hue.toDouble(), SEED_CHROMA, SEED_TONE).toInt()

fun hueOf(@ColorInt color: Int): Float = Hct.fromInt(color).hue.toFloat()

private const val SEED_CHROMA = 60.0
private const val SEED_TONE = 65.0
