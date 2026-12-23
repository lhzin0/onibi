package eu.kanade.tachiyomi.ui.setting.controllers

import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.preference.changesIn
import eu.kanade.tachiyomi.ui.base.SmallToolbarInterface
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.setting.ComposePreference
import eu.kanade.tachiyomi.ui.setting.SettingsLegacyController
import eu.kanade.tachiyomi.ui.setting.add
import eu.kanade.tachiyomi.ui.setting.defaultValue
import eu.kanade.tachiyomi.ui.setting.onChange
import eu.kanade.tachiyomi.ui.setting.onClick
import eu.kanade.tachiyomi.ui.setting.preference
import eu.kanade.tachiyomi.ui.setting.preferenceCategory
import eu.kanade.tachiyomi.ui.setting.switchPreference
import eu.kanade.tachiyomi.util.system.isInNightMode
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import eu.kanade.tachiyomi.widget.GlassLevel
import eu.kanade.tachiyomi.widget.GlassSurface
import uy.kohesive.injekt.injectLazy
import yokai.domain.ui.UiPreferences
import yokai.i18n.MR
import yokai.presentation.settings.appearance.AppIconSection
import yokai.presentation.settings.appearance.CoverColor
import yokai.presentation.settings.appearance.OptionSection
import yokai.presentation.settings.appearance.ThemeSection
import yokai.presentation.settings.appearance.coverColorAsState
import yokai.presentation.settings.appearance.setCoverColor
import yokai.util.lang.getString
import eu.kanade.tachiyomi.data.preference.PreferenceKeys as Keys
import eu.kanade.tachiyomi.ui.setting.summaryMRes as summaryRes
import eu.kanade.tachiyomi.ui.setting.titleMRes as titleRes

/** What's changed the most about the appearance. The rest is in [SettingsAppearanceMoreController] */
class SettingsAppearanceController : SettingsLegacyController(), SmallToolbarInterface {

    private val uiPreferences: UiPreferences by injectLazy()

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.apply {
        titleRes = MR.strings.appearance

        composePreference("theme_preference", MR.strings.app_theme, isOnCard = false) {
            ThemeSection(
                onThemeChanged = ::recreateActivity,
                onCustomColorClick = { router.pushController(CustomColorController().withFadeTransaction()) },
            )
        }

        switchPreference {
            key = Keys.themeDarkAmoled
            titleRes = MR.strings.pure_black_dark_mode
            defaultValue = false

            // With the theme of the system, the light one may only be on for a while
            preferences.nightMode().changesIn(viewScope) { mode ->
                isVisible = mode != AppCompatDelegate.MODE_NIGHT_NO
            }

            onChange {
                if (context.isInNightMode()) recreateActivity()
                true
            }
        }

        composePreference("cover_color", MR.strings.cover_color_on_details) {
            OptionSection(
                title = stringResource(MR.strings.cover_color_on_details),
                options = listOf(MR.strings.cover_color_off, MR.strings.cover_color_buttons, MR.strings.cover_color_page)
                    .map { stringResource(it) },
                selected = preferences.coverColorAsState().ordinal,
                onSelect = { preferences.setCoverColor(CoverColor.entries[it]) },
            )
        }

        // Blurring needs Android 12
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            composePreference("glass_effect", MR.strings.glass_effect) {
                val level by uiPreferences.glassLevel().collectAsState()
                OptionSection(
                    title = stringResource(MR.strings.glass_effect),
                    options = GlassLevel.entries.map { stringResource(it.titleRes) },
                    selected = GlassLevel.fromPreference(level).ordinal,
                    onSelect = {
                        GlassSurface.level = GlassLevel.entries[it]
                        uiPreferences.glassLevel().set(GlassLevel.entries[it].prefValue)
                        recreateActivity()
                    },
                )
            }
        }

        preferenceCategory {
            composePreference("app_icon", MR.strings.app_icon) {
                AppIconSection(onShowAll = { router.pushController(AppIconController().withFadeTransaction()) })
            }
        }

        preferenceCategory {
            preference {
                key = "more_appearance_options"
                titleRes = MR.strings.more_options
                summaryRes = MR.strings.more_appearance_options_summary
                widgetLayoutResource = R.layout.pref_chevron
                onClick { router.pushController(SettingsAppearanceMoreController().withFadeTransaction()) }
            }
        }
    }

    private fun recreateActivity() {
        (activity as? MainActivity)?.recreateFully() ?: activity?.recreate()
    }

    private fun PreferenceGroup.composePreference(
        key: String,
        titleRes: StringResource,
        isOnCard: Boolean = true,
        content: @Composable () -> Unit,
    ) = add(
        ComposePreference(context, isOnCard, content).also {
            it.key = key
            it.title = context.getString(titleRes)
        },
    )
}
