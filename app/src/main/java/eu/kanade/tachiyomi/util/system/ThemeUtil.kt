package eu.kanade.tachiyomi.util.system

import android.content.Context
import android.content.res.Resources
import androidx.annotation.ColorInt
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit
import androidx.core.view.WindowInsetsControllerCompat
import androidx.preference.PreferenceManager
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.preference.PreferenceKeys
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.ui.reader.settings.ReaderBackgroundColor
import yokai.presentation.theme.applyCustomColors
import android.graphics.Color as AColor

object ThemeUtil {

    /** Migration method */
    fun convertNewThemes(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val lightTheme = prefs.getString(PreferenceKeys.lightTheme, "DEFAULT")
        val darkTheme = prefs.getString(PreferenceKeys.darkTheme, "DEFAULT")

        prefs.edit {
            putString(
                PreferenceKeys.lightTheme,
                when (lightTheme) {
                    "SPRING" -> Themes.SPRING_AND_DUSK
                    "STRAWBERRY_DAIQUIRI" -> Themes.STRAWBERRIES
                    else -> null
                }?.name,
            )
            putString(
                PreferenceKeys.darkTheme,
                when (darkTheme) {
                    "DUSK" -> Themes.SPRING_AND_DUSK
                    "CHOCOLATE_STRAWBERRIES" -> Themes.STRAWBERRIES
                    else -> null
                }?.name,
            )
        }
    }

    fun readerBackgroundColor(theme: Int, default: Int = AColor.WHITE): Int {
        return when (ReaderBackgroundColor.fromPreference(theme)) {
            ReaderBackgroundColor.GRAY -> AColor.rgb(32, 33, 37)
            ReaderBackgroundColor.BLACK -> AColor.BLACK
            ReaderBackgroundColor.WHITE -> AColor.WHITE
            else -> default
        }
    }

    @Composable
    fun readerContentColor(theme: Int, default: Color = Color.Black): Color {
        return when (ReaderBackgroundColor.fromPreference(theme)) {
            ReaderBackgroundColor.GRAY -> Color.White
            ReaderBackgroundColor.BLACK -> Color.White
            ReaderBackgroundColor.WHITE -> Color.Black
            else -> default
        }
    }

    /** The [default] is a color of the theme, which can't be told from a background that isn't */
    @ColorInt
    fun readerContentColor(theme: Int, @ColorInt default: Int): Int =
        when (ReaderBackgroundColor.fromPreference(theme)) {
            ReaderBackgroundColor.GRAY, ReaderBackgroundColor.BLACK -> android.graphics.Color.WHITE
            ReaderBackgroundColor.WHITE -> android.graphics.Color.BLACK
            else -> default
        }
}

fun AppCompatActivity.setThemeByPref(preferences: PreferencesHelper) {
    val prefTheme = getPrefTheme(preferences)
    if (prefTheme == Themes.CUSTOM) applyCustomColors(preferences.customThemeColor().get())
    setTheme(prefTheme.styleRes)
    val wic = WindowInsetsControllerCompat(window, window.decorView)
    wic.isAppearanceLightStatusBars = !isDarkMode(preferences)
    wic.isAppearanceLightNavigationBars = !isDarkMode(preferences)
}

fun AppCompatActivity.getThemeWithExtras(theme: Resources.Theme, preferences: PreferencesHelper, oldTheme: Resources.Theme?): Resources.Theme {
    val useAmoled = isDarkMode(preferences) && preferences.themeDarkAmoled().get()
    if (oldTheme != null && useAmoled) {
        val array = oldTheme.obtainStyledAttributes(intArrayOf(R.attr.background))
        val bg = array.getColor(0, 0)
        array.recycle()
        if (bg == AColor.BLACK) {
            return oldTheme
        }
    }
    if (preferences.tintedControls().get()) {
        getPrefTheme(preferences).tintedControlsOverlay()?.let { theme.applyStyle(it, true) }
    }
    if (useAmoled) {
        theme.applyStyle(R.style.ThemeOverlay_Tachiyomi_Amoled, true)
    }
    return theme
}

/** The context of the application only knows what the system wants, which isn't always what the user chose here */
fun Context.isDarkMode(preferences: PreferencesHelper) = when (preferences.nightMode().get()) {
    AppCompatDelegate.MODE_NIGHT_YES -> true
    AppCompatDelegate.MODE_NIGHT_NO -> false
    else -> applicationContext.isInNightMode()
}

fun Context.getPrefTheme(preferences: PreferencesHelper): Themes {
    // Using a try catch in case I start to remove themes
    return try {
        (
            if (isDarkMode(preferences)) {
                preferences.darkTheme()
            } else {
                preferences.lightTheme()
            }
            ).get()
    } catch (e: Exception) {
        ThemeUtil.convertNewThemes(preferences.context)
        getPrefTheme(preferences)
    }
}
