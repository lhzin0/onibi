package eu.kanade.tachiyomi.ui.setting.controllers

import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.preference.changesIn
import eu.kanade.tachiyomi.ui.base.SmallToolbarInterface
import eu.kanade.tachiyomi.ui.reader.settings.PageLayout
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation
import eu.kanade.tachiyomi.ui.setting.SettingsLegacyController
import eu.kanade.tachiyomi.ui.setting.bindTo
import eu.kanade.tachiyomi.ui.setting.composePreference
import eu.kanade.tachiyomi.ui.setting.defaultValue
import eu.kanade.tachiyomi.ui.setting.infoPreference
import eu.kanade.tachiyomi.ui.setting.intListPreference
import eu.kanade.tachiyomi.ui.setting.listPreference
import eu.kanade.tachiyomi.ui.setting.preference
import eu.kanade.tachiyomi.ui.setting.preferenceCategory
import eu.kanade.tachiyomi.ui.setting.rowIcon
import eu.kanade.tachiyomi.ui.setting.switchPreference
import eu.kanade.tachiyomi.util.lang.addBetaTag
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.view.activityBinding
import uy.kohesive.injekt.injectLazy
import yokai.domain.ui.settings.ReaderPreferences
import yokai.domain.ui.settings.ReaderPreferences.CutoutBehaviour
import yokai.i18n.MR
import yokai.presentation.settings.appearance.PagedPreview
import yokai.presentation.settings.appearance.TapZonesSection
import yokai.util.lang.getString
import eu.kanade.tachiyomi.data.preference.PreferenceKeys as Keys
import eu.kanade.tachiyomi.ui.setting.summaryMRes as summaryRes
import eu.kanade.tachiyomi.ui.setting.titleMRes as titleRes

/** What only matters to the modes that go page by page. Opened from [SettingsReaderController] */
class SettingsReaderPagedController : SettingsLegacyController(), SmallToolbarInterface {

    private val readerPreferences: ReaderPreferences by injectLazy()

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.apply {
        titleRes = MR.strings.page_by_page

        composePreference("paged_preview", isOnCard = false) { PagedPreview() }

        preferenceCategory {
            composePreference(Keys.navigationModePager, MR.strings.tap_zones) { TapZonesSection(isPaged = true) }
            listPreference(activity) {
                rowIcon = R.drawable.ic_swap_horiz_24dp
                key = Keys.pagerNavInverted
                titleRes = MR.strings.invert_tapping
                entriesRes = arrayOf(
                    MR.strings.none,
                    MR.strings.horizontally,
                    MR.strings.vertically,
                    MR.strings.both_axes,
                )
                entryValues = listOf(
                    ViewerNavigation.TappingInvertMode.NONE.name,
                    ViewerNavigation.TappingInvertMode.HORIZONTAL.name,
                    ViewerNavigation.TappingInvertMode.VERTICAL.name,
                    ViewerNavigation.TappingInvertMode.BOTH.name,
                )
                defaultValue = ViewerNavigation.TappingInvertMode.NONE.name
            }
            switchPreference {
                rowIcon = R.drawable.ic_open_with_24dp
                bindTo(preferences.navigateToPan())
                titleRes = MR.strings.navigate_pan
            }
        }

        preferenceCategory {
            titleRes = MR.strings.page

            intListPreference(activity) {
                rowIcon = R.drawable.ic_fit_screen_24dp
                key = Keys.imageScaleType
                titleRes = MR.strings.scale_type
                entriesRes = arrayOf(
                    MR.strings.fit_screen,
                    MR.strings.stretch,
                    MR.strings.fit_width,
                    MR.strings.fit_height,
                    MR.strings.original_size,
                    MR.strings.smart_fit,
                )
                entryRange = 1..6
                defaultValue = 1
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_center_focus_24dp
                key = Keys.zoomStart
                titleRes = MR.strings.zoom_start_position
                entriesRes = arrayOf(
                    MR.strings.automatic,
                    MR.strings.left,
                    MR.strings.right,
                    MR.strings.center,
                )
                entryRange = 1..4
                defaultValue = 1
            }
            switchPreference {
                rowIcon = R.drawable.ic_zoom_out_map_24dp
                bindTo(preferences.landscapeZoom())
                titleRes = MR.strings.zoom_double_page_spreads
                visibleIf(preferences.imageScaleType()) { it == 1 }
            }
            switchPreference {
                rowIcon = R.drawable.ic_crop_24dp
                key = Keys.cropBorders
                titleRes = MR.strings.crop_borders
                defaultValue = false
            }
            listPreference(activity) {
                rowIcon = R.drawable.ic_smartphone_24dp
                bindTo(readerPreferences.pagerCutoutBehavior())
                titleRes = MR.strings.cutout_area_behavior
                val values = CutoutBehaviour.entries
                entriesRes = values.map { it.titleResId }.toTypedArray()
                entryValues = values.map { it.name }

                // Calling this once to show only on cutout
                isVisible = DeviceUtil.hasCutout(activity).ordinal >= DeviceUtil.CutoutSupport.LEGACY.ordinal

                // Calling this a second time in case activity is recreated while on this page
                // Keep the first so it shouldn't animate hiding the preference for phones without
                // cutouts
                activityBinding?.root?.post {
                    isVisible = DeviceUtil.hasCutout(activity).ordinal >= DeviceUtil.CutoutSupport.LEGACY.ordinal
                }
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_flash_on_24dp
                bindTo(preferences.pageFlashMode())
                titleRes = MR.strings.page_flash
                summaryRes = MR.strings.page_flash_summary
                entriesRes = arrayOf(
                    MR.strings.disabled,
                    MR.strings.page_flash_white,
                    MR.strings.page_flash_black,
                    MR.strings.page_flash_white_then_black,
                )
                entryValues = listOf(0, 1, 2, 3)
                defaultValue = 0
            }
        }

        preferenceCategory {
            titleRes = MR.strings.double_pages

            intListPreference(activity) {
                rowIcon = R.drawable.ic_book_open_variant_24dp
                key = Keys.pageLayout
                title = context.getString(MR.strings.page_layout).addBetaTag(context)
                dialogTitleRes = MR.strings.page_layout
                val enumConstants = PageLayout.entries
                entriesRes = enumConstants.map { it.fullStringRes }.toTypedArray()
                entryValues = enumConstants.map { it.value }
                defaultValue = PageLayout.AUTOMATIC.value
            }
            infoPreference(MR.strings.automatic_can_still_switch).apply {
                preferences.pageLayout().changesIn(viewScope) { isVisible = it == PageLayout.AUTOMATIC.value }
            }
            switchPreference {
                rowIcon = R.drawable.ic_book_open_split_24dp
                key = Keys.automaticSplitsPage
                titleRes = MR.strings.split_double_pages_portrait
                defaultValue = false
                preferences.pageLayout().changesIn(viewScope) { isVisible = it == PageLayout.AUTOMATIC.value }
            }
            switchPreference {
                rowIcon = R.drawable.ic_swap_horiz_24dp
                key = Keys.invertDoublePages
                titleRes = MR.strings.invert_double_pages
                defaultValue = false
                preferences.pageLayout().changesIn(viewScope) { isVisible = it != PageLayout.SINGLE_PAGE.value }
            }
        }
    }
}
