package eu.kanade.tachiyomi.ui.setting.controllers

import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.preference.changesIn
import eu.kanade.tachiyomi.ui.base.SmallToolbarInterface
import eu.kanade.tachiyomi.ui.reader.settings.ReaderBottomButton
import eu.kanade.tachiyomi.ui.reader.settings.ReadingModeType
import eu.kanade.tachiyomi.ui.setting.SettingsLegacyController
import eu.kanade.tachiyomi.ui.setting.bindTo
import eu.kanade.tachiyomi.ui.setting.composePreference
import eu.kanade.tachiyomi.ui.setting.defaultValue
import eu.kanade.tachiyomi.ui.setting.infoPreference
import eu.kanade.tachiyomi.ui.setting.intListPreference
import eu.kanade.tachiyomi.ui.setting.multiSelectListPreferenceMat
import eu.kanade.tachiyomi.ui.setting.preferenceCategory
import eu.kanade.tachiyomi.ui.setting.rowIcon
import eu.kanade.tachiyomi.ui.setting.switchPreference
import eu.kanade.tachiyomi.util.system.isTablet
import yokai.i18n.MR
import yokai.presentation.settings.appearance.ReaderPreview
import eu.kanade.tachiyomi.data.preference.PreferenceKeys as Keys
import eu.kanade.tachiyomi.ui.setting.summaryMRes as summaryRes
import eu.kanade.tachiyomi.ui.setting.titleMRes as titleRes

/** What shows over the pages, and what they answer to. Opened from [SettingsReaderController] */
class SettingsReaderControlsController : SettingsLegacyController(), SmallToolbarInterface {

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.apply {
        titleRes = MR.strings.bars_and_controls

        composePreference("reader_bars_preview", isOnCard = false) { ReaderPreview(hasBars = true) }

        preferenceCategory {
            titleRes = MR.strings.bars

            multiSelectListPreferenceMat(activity) {
                rowIcon = R.drawable.ic_apps_24dp
                key = Keys.readerBottomButtons
                titleRes = MR.strings.display_buttons_bottom_reader
                val enumConstants = ReaderBottomButton.entries
                entriesRes = ReaderBottomButton.entries.map { it.stringRes }.toTypedArray()
                entryValues = enumConstants.map { it.value }
                allSelectionRes = MR.strings.display_options
                allIsAlwaysSelected = true
                showAllLast = true
                val defaults = ReaderBottomButton.BUTTONS_DEFAULTS.toMutableList()
                if (context.isTablet()) {
                    defaults.add(ReaderBottomButton.ShiftDoublePage.value)
                }
                defaultValue = defaults
            }
            infoPreference(MR.strings.certain_buttons_can_be_found)
            multiSelectListPreferenceMat(activity) {
                rowIcon = R.drawable.ic_linear_scale_24dp
                key = Keys.readerVerticalSeekbarModes
                titleRes = MR.strings.vertical_seekbar
                val modes = ReadingModeType.entries.filter { it != ReadingModeType.DEFAULT }
                entriesRes = modes.map { it.stringRes }.toTypedArray()
                entryValues = modes.map { it.prefValue.toString() }
                defaultValue = preferences.readerVerticalSeekbarModes().get().toList()
            }
            switchPreference {
                rowIcon = R.drawable.ic_align_left_24dp
                bindTo(preferences.readerVerticalSeekbarDockLeft())
                titleRes = MR.strings.vertical_seekbar_dock_left

                preferences.readerVerticalSeekbarModes().changesIn(viewScope) { isVisible = it.isNotEmpty() }
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_height_24dp
                bindTo(preferences.readerVerticalSeekbarHeightPercent())
                titleRes = MR.strings.vertical_seekbar_height
                entryValues = (65..100 step 5).toList()
                entries = entryValues.map { "$it%" }

                preferences.readerVerticalSeekbarModes().changesIn(viewScope) { isVisible = it.isNotEmpty() }
            }
        }

        preferenceCategory {
            titleRes = MR.strings.actions

            switchPreference {
                rowIcon = R.drawable.ic_volume_up_24dp
                key = Keys.readWithVolumeKeys
                titleRes = MR.strings.volume_keys
                defaultValue = false
            }
            switchPreference {
                rowIcon = R.drawable.ic_swap_vert_24dp
                key = Keys.readWithVolumeKeysInverted
                titleRes = MR.strings.invert_volume_keys
                defaultValue = false

                preferences.readWithVolumeKeys().changesIn(viewScope) { isVisible = it }
            }
            switchPreference {
                rowIcon = R.drawable.ic_touch_app_24dp
                key = Keys.readWithLongTap
                titleRes = MR.strings.show_on_long_press
                defaultValue = true
            }
            switchPreference {
                rowIcon = R.drawable.ic_create_new_folder_24dp
                bindTo(preferences.folderPerManga())
                titleRes = MR.strings.save_pages_separately
                summaryRes = MR.strings.create_folders_by_manga_title
            }
        }
    }
}
