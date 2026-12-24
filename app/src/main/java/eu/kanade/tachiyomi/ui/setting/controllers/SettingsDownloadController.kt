package eu.kanade.tachiyomi.ui.setting.controllers

import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.database.models.Category
import eu.kanade.tachiyomi.data.preference.changesIn
import eu.kanade.tachiyomi.ui.base.SmallToolbarInterface
import eu.kanade.tachiyomi.ui.setting.SettingsLegacyController
import eu.kanade.tachiyomi.ui.setting.bindTo
import eu.kanade.tachiyomi.ui.setting.defaultValue
import eu.kanade.tachiyomi.ui.setting.infoPreference
import eu.kanade.tachiyomi.ui.setting.intListPreference
import eu.kanade.tachiyomi.ui.setting.multiSelectListPreferenceMat
import eu.kanade.tachiyomi.ui.setting.preferenceCategory
import eu.kanade.tachiyomi.ui.setting.rowIcon
import eu.kanade.tachiyomi.ui.setting.switchPreference
import eu.kanade.tachiyomi.ui.setting.triStateListPreference
import kotlinx.coroutines.runBlocking
import uy.kohesive.injekt.injectLazy
import yokai.domain.category.interactor.GetCategories
import yokai.domain.download.DownloadPreferences
import yokai.i18n.MR
import yokai.util.lang.getString
import eu.kanade.tachiyomi.data.preference.PreferenceKeys as Keys
import eu.kanade.tachiyomi.ui.setting.summaryMRes as summaryRes
import eu.kanade.tachiyomi.ui.setting.titleMRes as titleRes

class SettingsDownloadController : SettingsLegacyController(), SmallToolbarInterface {

    private val getCategories: GetCategories by injectLazy()

    private val downloadPreferences: DownloadPreferences by injectLazy()

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.apply {
        titleRes = MR.strings.downloads

        // FIXME: Don't do blocking
        val dbCategories = runBlocking { getCategories.await() }
        val categories = listOf(Category.createDefault(context)) + dbCategories

        preferenceCategory {
            titleRes = MR.strings.network_and_space

            switchPreference {
                rowIcon = R.drawable.ic_wifi_24dp
                key = Keys.downloadOnlyOverWifi
                titleRes = MR.strings.only_download_over_wifi
                defaultValue = true
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_dynamic_feed_24dp
                bindTo(downloadPreferences.parallelSourceLimit())
                titleRes = MR.strings.pref_download_concurrent_sources
                entries = (1..10).map { it.toString() }
                entryValues = (1..10).toList()
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_collections_24dp
                bindTo(downloadPreferences.parallelPageLimit())
                titleRes = MR.strings.pref_download_concurrent_pages
                summaryRes = MR.strings.pref_download_concurrent_pages_summary
                entries = (1..15).map { it.toString() }
                entryValues = (1..15).toList()
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_sd_card_alert_24dp
                bindTo(downloadPreferences.pauseBelowFreeSpaceMb())
                titleRes = MR.strings.pause_downloads_low_space
                entries = listOf(
                    context.getString(MR.strings.disabled),
                    "500 MB",
                    "1 GB",
                    "2 GB",
                    "5 GB",
                )
                entryValues = listOf(0, 500, 1024, 2048, 5120)
            }
        }

        preferenceCategory {
            titleRes = MR.strings.automatic_downloads

            switchPreference {
                rowIcon = R.drawable.ic_download_line_24dp
                bindTo(preferences.downloadNewChapters())
                titleRes = MR.strings.download_new_chapters
            }
            triStateListPreference(activity) {
                rowIcon = R.drawable.ic_label_outline_24dp
                preferences.apply {
                    bindTo(downloadNewChaptersInCategories(), excludeCategoriesInDownloadNew())
                }
                titleRes = MR.strings.categories
                entries = categories.map { it.name }
                entryValues = categories.map { it.id.toString() }
                allSelectionRes = MR.strings.all

                preferences.downloadNewChapters().changesIn(viewScope) { isVisible = it }
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_auto_stories_24dp
                bindTo(preferences.autoDownloadWhileReading())
                titleRes = MR.strings.auto_download_while_reading
                entries = listOf(
                    context.getString(MR.strings.never),
                    context.getString(MR.plurals.next_unread_chapters, 2, 2),
                    context.getString(MR.plurals.next_unread_chapters, 3, 3),
                    context.getString(MR.plurals.next_unread_chapters, 5, 5),
                    context.getString(MR.plurals.next_unread_chapters, 10, 10),
                )
                entryValues = listOf(0, 2, 3, 5, 10)
            }
            switchPreference {
                rowIcon = R.drawable.ic_cloud_download_24dp
                bindTo(downloadPreferences.downloadAheadOnline())
                titleRes = MR.strings.download_ahead_online
                summaryRes = MR.strings.download_ahead_online_summary
                preferences.autoDownloadWhileReading().changesIn(viewScope) { isVisible = it != 0 }
            }
            infoPreference(MR.strings.download_ahead_info).apply {
                downloadPreferences.downloadAheadOnline().changesIn(viewScope) { isVisible = !it }
            }
        }

        preferenceCategory {
            titleRes = MR.strings.removal

            intListPreference(activity) {
                rowIcon = R.drawable.ic_auto_delete_24dp
                bindTo(preferences.removeAfterReadSlots())
                titleRes = MR.strings.remove_after_read
                entriesRes = arrayOf(
                    MR.strings.never,
                    MR.strings.last_read_chapter,
                    MR.strings.second_to_last,
                    MR.strings.third_to_last,
                    MR.strings.fourth_to_last,
                    MR.strings.fifth_to_last,
                )
                entryRange = -1..4
                defaultValue = -1
            }
            multiSelectListPreferenceMat(activity) {
                rowIcon = R.drawable.ic_label_outline_24dp
                bindTo(preferences.removeExcludeCategories())
                titleRes = MR.strings.pref_remove_exclude_categories
                entries = categories.map { it.name }
                entryValues = categories.map { it.id.toString() }
                noSelectionRes = MR.strings.none
                preferences.removeAfterReadSlots().changesIn(viewScope) { isVisible = it != -1 }
            }
            switchPreference {
                rowIcon = R.drawable.ic_done_all_24dp
                key = Keys.removeAfterMarkedAsRead
                titleRes = MR.strings.remove_when_marked_as_read
                defaultValue = false
            }
            switchPreference {
                rowIcon = R.drawable.ic_bookmark_border_24dp
                bindTo(preferences.removeBookmarkedChapters())
                titleRes = MR.strings.allow_deleting_bookmarked_chapters
            }
            intListPreference(activity) {
                rowIcon = R.drawable.ic_delete_sweep_24dp
                bindTo(preferences.deleteRemovedChapters())
                titleRes = MR.strings.delete_removed_chapters
                summary = activity?.getString(MR.strings.delete_downloaded_if_removed_online)
                entriesRes = arrayOf(
                    MR.strings.ask_on_chapters_page,
                    MR.strings.always_keep,
                    MR.strings.always_delete,
                )
                entryRange = 0..2
            }
        }

        preferenceCategory {
            titleRes = MR.strings.files

            switchPreference {
                rowIcon = R.drawable.ic_folder_zip_24dp
                bindTo(preferences.saveChaptersAsCBZ())
                titleRes = MR.strings.save_chapters_as_cbz
            }
            switchPreference {
                rowIcon = R.drawable.ic_content_cut_24dp
                bindTo(preferences.splitTallImages())
                titleRes = MR.strings.split_tall_images
                summaryRes = MR.strings.split_tall_images_summary
            }
            switchPreference {
                rowIcon = R.drawable.ic_fingerprint_24dp
                bindTo(downloadPreferences.downloadWithId())
                title = context.getString(MR.strings.download_with_id)
                summaryRes = MR.strings.download_with_id_details
            }
        }
    }
}
