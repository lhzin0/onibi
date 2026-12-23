package eu.kanade.tachiyomi.ui.setting.controllers

import androidx.compose.runtime.Composable
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.ui.base.controller.BaseComposeController
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.Themes
import eu.kanade.tachiyomi.util.system.isInNightMode
import uy.kohesive.injekt.injectLazy
import yokai.presentation.settings.appearance.CustomColorScreen

class CustomColorController : BaseComposeController() {

    private val preferences: PreferencesHelper by injectLazy()

    @Composable
    override fun ScreenContent() {
        CustomColorScreen(
            onApply = {
                preferences.customThemeColor().set(it)
                val isDark = activity?.isInNightMode() == true
                (if (isDark) preferences.darkTheme() else preferences.lightTheme()).set(Themes.CUSTOM)
                router.popCurrentController()
                (activity as? MainActivity)?.recreateFully() ?: activity?.recreate()
            },
        )
    }
}
