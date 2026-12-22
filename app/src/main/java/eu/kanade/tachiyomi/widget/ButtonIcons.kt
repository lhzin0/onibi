package eu.kanade.tachiyomi.widget

import com.google.android.material.button.MaterialButton

/** Leaves more to the texts of buttons side by side, where there's no room for the icons without cutting them */
fun hideIconsIfNarrow(vararg buttons: MaterialButton) {
    val configuration = buttons.first().resources.configuration
    if (configuration.screenWidthDp / configuration.fontScale < 300) buttons.forEach { it.icon = null }
}
