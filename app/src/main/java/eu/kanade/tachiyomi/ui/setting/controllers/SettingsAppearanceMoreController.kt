package eu.kanade.tachiyomi.ui.setting.controllers

import androidx.core.view.doOnNextLayout
import androidx.core.view.isVisible
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.preference.changesIn
import eu.kanade.tachiyomi.ui.base.SmallToolbarInterface
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.setting.SettingsLegacyController
import eu.kanade.tachiyomi.ui.setting.bindTo
import eu.kanade.tachiyomi.ui.setting.composePreference
import eu.kanade.tachiyomi.ui.setting.defaultValue
import eu.kanade.tachiyomi.ui.setting.intListPreference
import eu.kanade.tachiyomi.ui.setting.onChange
import eu.kanade.tachiyomi.ui.setting.preferenceCategory
import eu.kanade.tachiyomi.ui.setting.rowIcon
import eu.kanade.tachiyomi.ui.setting.switchPreference
import eu.kanade.tachiyomi.util.system.SideNavMode
import eu.kanade.tachiyomi.util.system.coverThemeOptions
import eu.kanade.tachiyomi.util.system.isTablet
import eu.kanade.tachiyomi.util.system.labelRes
import eu.kanade.tachiyomi.util.view.activityBinding
import eu.kanade.tachiyomi.util.view.moveRecyclerViewUp
import yokai.i18n.MR
import yokai.presentation.settings.appearance.MoreOptionsPreview
import eu.kanade.tachiyomi.data.preference.PreferenceKeys as Keys
import eu.kanade.tachiyomi.ui.setting.titleMRes as titleRes

/** What's rarely changed about the appearance */
class SettingsAppearanceMoreController : SettingsLegacyController(), SmallToolbarInterface {

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.apply {
        titleRes = MR.strings.more_options

        composePreference("more_options_preview", isOnCard = false) { MoreOptionsPreview() }

        preferenceCategory {
            titleRes = MR.strings.bars

            switchPreference {
                rowIcon = R.drawable.ic_title_24dp
                bindTo(preferences.useLargeToolbar())
                titleRes = MR.strings.expanded_toolbar

                onChange {
                    val useLarge = it as Boolean
                    activityBinding?.appBar?.setToolbarModeBy(this@SettingsAppearanceMoreController, !useLarge)
                    activityBinding?.appBar?.hideBigView(!useLarge, !useLarge)
                    activityBinding?.toolbar?.alpha = 1f
                    activityBinding?.toolbar?.translationY = 0f
                    activityBinding?.toolbar?.isVisible = true
                    activityBinding?.appBar?.doOnNextLayout {
                        listView.requestApplyInsets()
                        listView.post {
                            if (useLarge) {
                                moveRecyclerViewUp(true)
                            } else {
                                activityBinding?.appBar?.updateAppBarAfterY(listView)
                            }
                        }
                    }
                    true
                }
            }

            switchPreference {
                rowIcon = R.drawable.ic_eye_off_24dp
                key = Keys.hideBottomNavOnScroll
                titleRes = MR.strings.hide_bottom_nav
                defaultValue = true
            }

            intListPreference(activity) {
                rowIcon = R.drawable.ic_view_sidebar_24dp
                key = Keys.sideNavMode
                titleRes = MR.strings.use_side_navigation
                val values = SideNavMode.entries
                entriesRes = values.map { it.stringRes }.toTypedArray()
                entryValues = values.map { it.prefValue }
                defaultValue = SideNavMode.DEFAULT.prefValue

                onChange {
                    (activity as? MainActivity)?.recreateFully() ?: activity?.recreate()
                    true
                }
            }

            intListPreference(activity) {
                rowIcon = R.drawable.ic_align_vertical_center_24dp
                key = Keys.sideNavIconAlignment
                titleRes = MR.strings.side_nav_icon_alignment
                entriesRes = arrayOf(MR.strings.top, MR.strings.center, MR.strings.bottom)
                entryRange = 0..2
                defaultValue = 1
                // Phones only have it when asked to
                preferences.sideNavMode().changesIn(viewScope) { mode ->
                    isVisible = mode == SideNavMode.ALWAYS.prefValue || context.isTablet()
                }
            }
        }

        preferenceCategory {
            titleRes = MR.strings.manga_page

            switchPreference {
                rowIcon = R.drawable.ic_view_agenda_24dp
                bindTo(preferences.groupedChapterCards())
                titleRes = MR.strings.grouped_chapter_cards
            }

            switchPreference {
                rowIcon = R.drawable.ic_outline_photo_24dp
                key = Keys.renderDescriptionImages
                titleRes = MR.strings.render_description_images
                defaultValue = true
            }

            intListPreference(activity) {
                rowIcon = R.drawable.ic_appearance_outline_24dp
                key = Keys.coverThemeStyle
                titleRes = MR.strings.cover_theme_style
                entriesRes = coverThemeOptions.map { it.labelRes() }.toTypedArray()
                entryRange = 0..(coverThemeOptions.size - 1)
                defaultValue = coverThemeOptions.indexOf(null)
                preferences.themeMangaDetails().changesIn(viewScope) { enabled ->
                    isVisible = enabled
                }
            }
        }

        preferenceCategory {
            titleRes = MR.strings.colors

            switchPreference {
                rowIcon = R.drawable.ic_drop_24dp
                key = Keys.tintedControls
                titleRes = MR.strings.tinted_controls
                defaultValue = false

                onChange {
                    (activity as? MainActivity)?.recreateFully() ?: activity?.recreate()
                    true
                }
            }
        }
    }
}
