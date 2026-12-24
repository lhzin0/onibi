package eu.kanade.tachiyomi.ui.setting.controllers

import android.content.ComponentName
import android.content.Intent
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.preference.changesIn
import eu.kanade.tachiyomi.ui.base.SmallToolbarInterface
import eu.kanade.tachiyomi.ui.reader.settings.OrientationType
import eu.kanade.tachiyomi.ui.reader.settings.ReaderBackgroundColor
import eu.kanade.tachiyomi.ui.reader.settings.ReadingModeType
import eu.kanade.tachiyomi.ui.setting.SettingsLegacyController
import eu.kanade.tachiyomi.ui.setting.bindTo
import eu.kanade.tachiyomi.ui.setting.composePreference
import eu.kanade.tachiyomi.ui.setting.defaultValue
import eu.kanade.tachiyomi.ui.setting.intListPreference
import eu.kanade.tachiyomi.ui.setting.listPreference
import eu.kanade.tachiyomi.ui.setting.onClick
import eu.kanade.tachiyomi.ui.setting.preference
import eu.kanade.tachiyomi.ui.setting.preferenceCategory
import eu.kanade.tachiyomi.ui.setting.rowIcon
import eu.kanade.tachiyomi.ui.setting.switchPreference
import eu.kanade.tachiyomi.util.lang.addBetaTag
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import uy.kohesive.injekt.injectLazy
import yokai.domain.ui.settings.ReaderPreferences
import yokai.domain.ui.settings.ReaderPreferences.LandscapeCutoutBehaviour
import yokai.i18n.MR
import yokai.presentation.settings.appearance.ReaderPreview
import yokai.util.lang.getString
import eu.kanade.tachiyomi.data.preference.PreferenceKeys as Keys
import eu.kanade.tachiyomi.ui.setting.summaryMRes as summaryRes
import eu.kanade.tachiyomi.ui.setting.titleMRes as titleRes

class SettingsReaderController : SettingsLegacyController(), SmallToolbarInterface {

    private val readerPreferences: ReaderPreferences by injectLazy()

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.apply {
        titleRes = MR.strings.reader

        composePreference("reader_preview", isOnCard = false) { ReaderPreview(hasBars = false) }

        preferenceCategory {
            titleRes = MR.strings.general

            intListPreference(activity) {
                rowIcon = R.drawable.ic_reader_default_24dp
                key = Keys.defaultReadingMode
                titleRes = MR.strings.default_reading_mode
                entriesRes = ReadingModeType.entries.drop(1)
                    .map { value -> value.stringRes }.toTypedArray()
                entryValues = ReadingModeType.entries.drop(1)
                    .map { value -> value.flagValue }
                defaultValue = 2
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_screen_rotation_24dp
                key = Keys.defaultOrientationType
                titleRes = MR.strings.default_orientation
                val enumConstants = OrientationType.entries.drop(1)
                entriesRes = enumConstants.map { it.stringRes }.toTypedArray()
                entryValues = enumConstants.map { value -> value.flagValue }
                defaultValue = OrientationType.FREE.flagValue
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_format_color_fill_24dp
                key = Keys.readerTheme
                titleRes = MR.strings.background_color
                val enumConstants = ReaderBackgroundColor.entries
                entriesRes = enumConstants.map { it.longStringRes ?: it.stringRes }.toTypedArray()
                entryValues = enumConstants.map { it.prefValue }
                defaultValue = ReaderBackgroundColor.SMART_PAGE.prefValue
            }
            switchPreference {
                rowIcon = R.drawable.ic_numbers_24dp
                key = Keys.showPageNumber
                titleRes = MR.strings.show_page_number
                defaultValue = true
            }
            switchPreference {
                rowIcon = R.drawable.ic_brightness_day_24dp
                key = Keys.keepScreenOn
                titleRes = MR.strings.keep_screen_on
                defaultValue = true
            }
            switchPreference {
                rowIcon = R.drawable.ic_fullscreen_24dp
                key = Keys.fullscreen
                titleRes = MR.strings.fullscreen
                defaultValue = true
            }
            switchPreference {
                rowIcon = R.drawable.ic_smartphone_24dp
                bindTo(readerPreferences.cutoutShort())
                // FIXME: Transition from reader to homepage is broken when cutout short is disabled
                title = context.getString(MR.strings.pref_cutout_short).addBetaTag(context)

                preferences.fullscreen().changesIn(viewScope) {
                    isVisible = DeviceUtil.hasCutout(activity).ordinal >= DeviceUtil.CutoutSupport.MODERN.ordinal && it
                }
            }
            if (DeviceUtil.isVivo && DeviceUtil.hasCutout(activity) == DeviceUtil.CutoutSupport.LEGACY) {
                preference {
                    rowIcon = R.drawable.ic_smartphone_24dp
                    title = context.getString(MR.strings.pref_legacy_cutout).addBetaTag(context)
                    summaryRes = MR.strings.pref_legacy_cutout_info

                    onClick {
                        val intent = Intent().apply {
                            setComponent(
                                ComponentName(
                                    "com.android.settings",
                                    "com.vivo.settings.display.FullScreenDisplayActivity",
                                ),
                            )
                        }
                        startActivity(intent)
                    }
                }
            }
            listPreference(activity) {
                rowIcon = R.drawable.ic_stay_current_landscape_24dp
                bindTo(readerPreferences.landscapeCutoutBehavior())
                title =
                    "${context.getString(MR.strings.cutout_area_behavior)} (${context.getString(MR.strings.landscape)})"
                val values = LandscapeCutoutBehaviour.entries
                entriesRes = values.map { it.titleResId }.toTypedArray()
                entryValues = values.map { it.name }

                preferences.fullscreen().changesIn(viewScope) {
                    isVisible = DeviceUtil.hasCutout(activity).ordinal >= DeviceUtil.CutoutSupport.MODERN.ordinal && it
                }
            }
        }

        preferenceCategory {
            preference {
                key = "reader_pages"
                rowIcon = R.drawable.ic_reader_ltr_24dp
                titleRes = MR.strings.page_by_page
                summaryRes = MR.strings.page_by_page_summary
                widgetLayoutResource = R.layout.pref_chevron
                onClick { router.pushController(SettingsReaderPagedController().withFadeTransaction()) }
            }
            preference {
                key = "reader_strip"
                rowIcon = R.drawable.ic_reader_webtoon_24dp
                titleRes = MR.strings.long_strip
                summaryRes = MR.strings.long_strip_summary
                widgetLayoutResource = R.layout.pref_chevron
                onClick { router.pushController(SettingsReaderStripController().withFadeTransaction()) }
            }
            preference {
                key = "reader_bars_and_controls"
                rowIcon = R.drawable.ic_touch_app_24dp
                titleRes = MR.strings.bars_and_controls
                summaryRes = MR.strings.bars_and_controls_summary
                widgetLayoutResource = R.layout.pref_chevron
                onClick { router.pushController(SettingsReaderControlsController().withFadeTransaction()) }
            }
        }

        preferenceCategory {
            titleRes = MR.strings.chapters

            switchPreference {
                rowIcon = R.drawable.ic_eye_off_24dp
                key = Keys.skipRead
                titleRes = MR.strings.skip_read_chapters
                defaultValue = false
            }
            switchPreference {
                rowIcon = R.drawable.ic_filter_list_24dp
                key = Keys.skipFiltered
                titleRes = MR.strings.skip_filtered_chapters
                defaultValue = true
            }
            switchPreference {
                rowIcon = R.drawable.ic_content_copy_24dp
                bindTo(preferences.skipDupe())
                titleRes = MR.strings.skip_dupe_chapters
            }
            switchPreference {
                rowIcon = R.drawable.ic_auto_stories_24dp
                key = Keys.alwaysShowChapterTransition
                titleRes = MR.strings.always_show_chapter_transition
                summaryRes = MR.strings.if_disabled_transition_will_skip
                defaultValue = true
            }
        }

        preferenceCategory {
            titleRes = MR.strings.loading_and_animations

            intListPreference(activity) {
                rowIcon = R.drawable.ic_downloading_24dp
                key = Keys.preloadSize
                titleRes = MR.strings.page_preload_amount
                entryValues = listOf(4, 6, 8, 10, 12, 14, 16, 20)
                entries = entryValues.map { context.getString(MR.plurals.pages_plural, it, it) }
                defaultValue = 6
                summaryRes = MR.strings.amount_of_pages_to_preload
            }
            switchPreference {
                rowIcon = R.drawable.ic_wifi_24dp
                key = Keys.preloadOnlyOnWifi
                titleRes = MR.strings.preload_only_on_wifi
                summaryRes = MR.strings.preload_only_on_wifi_summary
                defaultValue = false
            }
            switchPreference {
                rowIcon = R.drawable.ic_animation_24dp
                key = Keys.enableTransitions
                titleRes = MR.strings.animate_page_transitions
                defaultValue = true
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_speed_24dp
                key = Keys.doubleTapAnimationSpeed
                titleRes = MR.strings.double_tap_anim_speed
                entries = listOf(
                    context.getString(MR.strings.no_animation),
                    context.getString(
                        MR.strings.fast,
                    ),
                    context.getString(MR.strings.normal),
                )
                entryValues = listOf(1, 250, 500) // using a value of 0 breaks the image viewer, so
                // min is 1
                defaultValue = 500
            }
        }
    }
}
