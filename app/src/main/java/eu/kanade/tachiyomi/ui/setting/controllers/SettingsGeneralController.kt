package eu.kanade.tachiyomi.ui.setting.controllers

import android.app.Activity
import android.content.Intent
import android.content.res.XmlResourceParser
import android.os.Build
import android.provider.Settings
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationManagerCompat
import androidx.core.os.LocaleListCompat
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.updater.AppDownloadInstallJob
import eu.kanade.tachiyomi.ui.base.SmallToolbarInterface
import eu.kanade.tachiyomi.ui.setting.SettingsLegacyController
import eu.kanade.tachiyomi.ui.setting.bindTo
import eu.kanade.tachiyomi.ui.setting.defaultValue
import eu.kanade.tachiyomi.ui.setting.infoPreference
import eu.kanade.tachiyomi.ui.setting.intListPreference
import eu.kanade.tachiyomi.ui.setting.listPreference
import eu.kanade.tachiyomi.ui.setting.onChange
import eu.kanade.tachiyomi.ui.setting.onClick
import eu.kanade.tachiyomi.ui.setting.preference
import eu.kanade.tachiyomi.ui.setting.preferenceCategory
import eu.kanade.tachiyomi.ui.setting.rowIcon
import eu.kanade.tachiyomi.ui.setting.switchPreference
import eu.kanade.tachiyomi.util.lang.addBetaTag
import eu.kanade.tachiyomi.util.system.LocaleHelper
import eu.kanade.tachiyomi.util.system.systemLangContext
import yokai.domain.base.BasePreferences
import yokai.i18n.MR
import yokai.util.lang.getString
import java.util.*
import eu.kanade.tachiyomi.data.preference.PreferenceKeys as Keys
import eu.kanade.tachiyomi.ui.setting.summaryMRes as summaryRes
import eu.kanade.tachiyomi.ui.setting.titleMRes as titleRes

class SettingsGeneralController : SettingsLegacyController(), SmallToolbarInterface {

    private val isUpdaterEnabled = BuildConfig.INCLUDE_UPDATER

    private var notificationsPref: Preference? = null

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.apply {
        titleRes = MR.strings.general

        preferenceCategory {
            titleRes = MR.strings.navigation

            intListPreference(activity) {
                rowIcon = R.drawable.ic_home_outline_24dp
                key = Keys.startingTab
                titleRes = MR.strings.starting_screen
                summaryRes = when (preferences.startingTab().get()) {
                    -1 -> MR.strings.library
                    -2 -> MR.strings.recents
                    -3 -> MR.strings.browse
                    else -> MR.strings.last_used_library_recents
                }
                entriesRes = arrayOf(
                    MR.strings.last_used_library_recents,
                    MR.strings.library,
                    MR.strings.recents,
                    MR.strings.browse,
                )
                entryValues = (0 downTo -3).toList()
                defaultValue = 0
                customSelectedValue = when (val value = preferences.startingTab().get()) {
                    in -3..-1 -> value
                    else -> 0
                }

                onChange { newValue ->
                    summaryRes = when (newValue) {
                        0, 1 -> MR.strings.last_used_library_recents
                        -1 -> MR.strings.library
                        -2 -> MR.strings.recents
                        -3 -> MR.strings.browse
                        else -> MR.strings.last_used_library_recents
                    }
                    customSelectedValue = when (newValue) {
                        in -3..-1 -> newValue as Int
                        else -> 0
                    }
                    true
                }
            }
            switchPreference {
                rowIcon = R.drawable.ic_keyboard_return_24dp
                key = Keys.backToStart
                titleRes = MR.strings.back_to_start
                summaryRes = MR.strings.pressing_back_to_start
                defaultValue = true
            }
            listPreference(activity) {
                rowIcon = R.drawable.ic_recents_outline_24dp
                bindTo(basePreferences.longTapRecentsNavBehaviour())
                titleRes = MR.strings.recents_long_tap

                val values = BasePreferences.LongTapRecents.entries.toList()
                entriesRes = values.map { it.titleResId }.toTypedArray()
                entryValues = values.map { it.name }.toTypedArray().toList()
            }
            listPreference(activity) {
                rowIcon = R.drawable.ic_browse_outline_24dp
                bindTo(basePreferences.longTapBrowseNavBehaviour())
                titleRes = MR.strings.browse_long_tap

                val values = BasePreferences.LongTapBrowse.entries.toList()
                entriesRes = values.map { it.titleResId }.toTypedArray()
                entryValues = values.map { it.name }.toTypedArray().toList()
            }
        }

        preferenceCategory {
            titleRes = MR.strings.language_and_region

            listPreference(activity) {
                rowIcon = R.drawable.ic_translate_24dp
                bindTo(preferences.appLanguage())
                isPersistent = false
                title = context.getString(MR.strings.language).let {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        it.addBetaTag(context)
                    } else {
                        it
                    }
                }
                dialogTitleRes = MR.strings.language

                val langs = mutableListOf<Language>()
                val parser = context.resources.getXml(R.xml.locales_config)
                var eventType = parser.eventType
                while (eventType != XmlResourceParser.END_DOCUMENT) {
                    if (eventType == XmlResourceParser.START_TAG && parser.name == "locale") {
                        for (i in 0..<parser.attributeCount) {
                            if (parser.getAttributeName(i) == "name") {
                                val langTag = parser.getAttributeValue(i)
                                val displayName = LocaleHelper.getLocalizedDisplayName(langTag)
                                if (displayName.isNotEmpty()) {
                                    langs.add(Language(langTag, displayName, LocaleHelper.getDisplayName(langTag)))
                                }
                            }
                        }
                    }
                    eventType = parser.next()
                }

                langs.sortBy { it.localizedDisplayName }
                langs.add(0, Language("", context.systemLangContext.getString(MR.strings.system_default), null))

                entries = langs.map { it.localizedDisplayName }
                entryValues = langs.map { it.tag }
                defaultValue = ""

                val locale = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
                if (locale != null) {
                    langs.find { it.tag == locale }?.let { tempValue = langs.indexOf(it) }
                }

                onChange {
                    val value = it as String
                    val appLocale: LocaleListCompat = if (value.isBlank()) {
                        preferences.appLanguage().delete()
                        LocaleListCompat.getEmptyLocaleList()
                    } else {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            preferences.appLanguage().set(value)
                        }
                        LocaleListCompat.forLanguageTags(value)
                    }
                    AppCompatDelegate.setApplicationLocales(appLocale)
                    true
                }
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                infoPreference(MR.strings.language_requires_app_restart)
            }
            listPreference(activity) {
                rowIcon = R.drawable.ic_calendar_text_outline_24dp
                key = Keys.dateFormat
                titleRes = MR.strings.date_format
                val now = Date()
                entryValues =
                    listOf("", "MM/dd/yy", "dd/MM/yy", "yyyy-MM-dd", "dd MMM yyyy", "MMM dd, yyyy")
                entries = entryValues.map { value ->
                    val displayName = value.ifEmpty { context.getString(MR.strings.system_default) }
                    val formattedDate = preferences.dateFormat(value).format(now)
                    "$displayName ($formattedDate)"
                }
                defaultValue = ""
            }
        }

        preferenceCategory {
            titleRes = MR.strings.notifications_and_updates

            preference {
                rowIcon = R.drawable.ic_notifications_outline_24dp
                key = "pref_manage_notifications"
                titleRes = MR.strings.pref_manage_notifications
                notificationsPref = this
                updateNotificationsSummary()
                onClick {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    startActivity(intent)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isUpdaterEnabled) {
                intListPreference(activity) {
                    rowIcon = R.drawable.ic_system_update_24dp
                    key = Keys.shouldAutoUpdate
                    titleRes = MR.strings.auto_update_app
                    entryRange = 0..2
                    entriesRes =
                        arrayOf(MR.strings.over_any_network, MR.strings.over_wifi_only, MR.strings.dont_auto_update)
                    defaultValue = AppDownloadInstallJob.ONLY_ON_UNMETERED
                }
            }
        }

        preferenceCategory {
            titleRes = MR.strings.app_shortcuts

            switchPreference {
                rowIcon = R.drawable.ic_library_outline_24dp
                key = Keys.showSeriesInShortcuts
                titleRes = MR.strings.show_recent_series
                summaryRes = MR.strings.includes_recently_read_updated_added
                defaultValue = true
            }
            switchPreference {
                rowIcon = R.drawable.ic_extension_24dp
                key = Keys.showSourcesInShortcuts
                titleRes = MR.strings.show_recent_sources
                defaultValue = true
            }
            switchPreference {
                rowIcon = R.drawable.ic_start_reading_24dp
                key = Keys.openChapterInShortcuts
                titleRes = MR.strings.series_opens_new_chapters
                summaryRes = MR.strings.no_new_chapters_open_details
                defaultValue = true
            }
        }
    }

    data class Language(
        val tag: String,
        val localizedDisplayName: String,
        val displayName: String?,
    )

    override fun onActivityResumed(activity: Activity) {
        super.onActivityResumed(activity)
        updateNotificationsSummary()
    }

    /** The system drops the notifications of an app without the permission, and nothing else would tell */
    private fun updateNotificationsSummary() {
        val preference = notificationsPref ?: return
        val areOn = NotificationManagerCompat.from(preference.context).areNotificationsEnabled()
        preference.summary = if (areOn) null else preference.context.getString(MR.strings.notifications_are_off)
    }
}
