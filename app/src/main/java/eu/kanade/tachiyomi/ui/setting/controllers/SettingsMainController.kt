package eu.kanade.tachiyomi.ui.setting.controllers

import android.app.ActivityManager
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.core.content.getSystemService
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import com.bluelinelabs.conductor.Controller
import com.bluelinelabs.conductor.RouterTransaction
import com.bluelinelabs.conductor.changehandler.SimpleSwapChangeHandler
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.connections.discord.DiscordRPCService
import eu.kanade.tachiyomi.data.connections.discord.DiscordScreen
import eu.kanade.tachiyomi.data.connections.discord.DiscordSdk
import eu.kanade.tachiyomi.ui.main.FloatingSearchInterface
import eu.kanade.tachiyomi.ui.more.AboutController
import eu.kanade.tachiyomi.ui.setting.SettingsLegacyController
import eu.kanade.tachiyomi.ui.setting.controllers.legacy.SettingsAdvancedLegacyController
import eu.kanade.tachiyomi.ui.setting.controllers.legacy.SettingsTrackingLegacyController
import eu.kanade.tachiyomi.ui.setting.controllers.search.SettingsSearchController
import eu.kanade.tachiyomi.ui.setting.iconRes
import eu.kanade.tachiyomi.ui.setting.iconTint
import eu.kanade.tachiyomi.ui.setting.onClick
import eu.kanade.tachiyomi.ui.setting.onLongClick
import eu.kanade.tachiyomi.ui.setting.preference
import eu.kanade.tachiyomi.ui.setting.preferenceCategory
import eu.kanade.tachiyomi.ui.setting.preferenceLongClickable
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.view.activityBinding
import eu.kanade.tachiyomi.util.view.fadeTransactionHandler
import eu.kanade.tachiyomi.util.view.openInBrowser
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import kotlinx.coroutines.launch
import yokai.i18n.MR
import yokai.presentation.settings.ComposableSettings
import yokai.util.lang.getString
import eu.kanade.tachiyomi.ui.setting.summaryMRes as summaryRes
import eu.kanade.tachiyomi.ui.setting.titleMRes as titleRes

class SettingsMainController : SettingsLegacyController(), FloatingSearchInterface {

    init {
        setHasOptionsMenu(true)
    }

    override fun setupPreferenceScreen(screen: PreferenceScreen) = with(screen) {
        titleRes = MR.strings.settings

        val tintColor = context.getResourceColor(R.attr.colorSecondary)

        preferenceCategory {
            preference {
                iconRes = R.drawable.ic_tune_24dp
                iconTint = tintColor
                titleRes = MR.strings.general
                summaryRes = MR.strings.settings_general_summary
                onClick { navigateTo(SettingsGeneralController()) }
            }
            preference {
                iconRes = R.drawable.ic_appearance_outline_24dp
                iconTint = tintColor
                titleRes = MR.strings.appearance
                summaryRes = MR.strings.settings_appearance_summary
                onClick { navigateTo(SettingsAppearanceController()) }
            }
        }
        preferenceCategory {
            preference {
                iconRes = R.drawable.ic_library_outline_24dp
                iconTint = tintColor
                titleRes = MR.strings.library
                summaryRes = MR.strings.settings_library_summary
                onClick { navigateTo(SettingsLibraryController()) }
            }
            preference {
                iconRes = R.drawable.ic_read_outline_24dp
                iconTint = tintColor
                titleRes = MR.strings.reader
                summaryRes = MR.strings.settings_reader_summary
                onClick { navigateTo(SettingsReaderController()) }
            }
            preference {
                iconRes = R.drawable.ic_file_download_24dp
                iconTint = tintColor
                titleRes = MR.strings.downloads
                summaryRes = MR.strings.settings_downloads_summary
                onClick { navigateTo(SettingsDownloadController()) }
            }
            preference {
                iconRes = R.drawable.ic_browse_outline_24dp
                iconTint = tintColor
                titleRes = MR.strings.browse
                summaryRes = MR.strings.settings_browse_summary
                onClick { navigateTo(SettingsBrowseController()) }
            }
        }
        preferenceCategory {
            preferenceLongClickable {
                iconRes = R.drawable.ic_sync_24dp
                iconTint = tintColor
                titleRes = MR.strings.tracking
                summaryRes = MR.strings.settings_tracking_summary
                onClick { navigateTo(SettingsTrackingController()) }
                onLongClick {
                    navigateTo(SettingsTrackingLegacyController())
                    context.toast(MR.strings.tracking_legacy_notice)
                }
            }
            if (DiscordSdk.AVAILABLE) {
                preference {
                    iconRes = R.drawable.ic_link_24dp
                    iconTint = tintColor
                    titleRes = MR.strings.connections
                    summaryRes = MR.strings.settings_connections_summary
                    onClick { navigateTo(SettingsConnectionsController()) }
                }
            }
        }
        preferenceCategory {
            preference {
                iconRes = R.drawable.ic_storage_24dp
                iconTint = tintColor
                titleRes = MR.strings.data_and_storage
                summaryRes = MR.strings.settings_data_summary
                onClick { navigateTo(SettingsDataController()) }
            }
            preference {
                iconRes = R.drawable.ic_security_24dp
                iconTint = tintColor
                titleRes = MR.strings.security
                summaryRes = MR.strings.settings_security_summary
                onClick { navigateTo(SettingsSecurityController()) }
            }
            preferenceLongClickable {
                iconRes = R.drawable.ic_code_24dp
                iconTint = tintColor
                titleRes = MR.strings.advanced
                summaryRes = MR.strings.settings_advanced_summary
                onClick { navigateTo(SettingsAdvancedLegacyController()) }
                onLongClick {
                    navigateTo(SettingsAdvancedController())
                    context.toast(MR.strings.advanced_experimental_notice)
                }
            }
        }
        preferenceCategory {
            preference {
                iconRes = R.drawable.ic_info_outline_24dp
                iconTint = tintColor
                titleRes = MR.strings.about
                summaryRes = MR.strings.settings_about_summary
                onClick { navigateTo(AboutController()) }
            }
        }
        for (i in 0 until preferenceCount) {
            val group = getPreference(i) as PreferenceGroup
            for (j in 0 until group.preferenceCount) {
                group.getPreference(j).layoutResource = R.layout.pref_settings_main_item
            }
        }
        this
    }

    override fun onAttach(view: View) {
        super.onAttach(view)
        viewScope.launch {
            DiscordRPCService.setScreen(activity ?: return@launch, DiscordScreen.MORE)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.settings_main, menu)
        activityBinding?.searchToolbar?.searchQueryHint = applicationContext?.getString(MR.strings.search_settings)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_help -> openInBrowser(URL_HELP)
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onActionViewExpand(item: MenuItem?) {
        val isLowRam = activity?.getSystemService<ActivityManager>()?.isLowRamDevice == true
        router.pushController(
            RouterTransaction.with(SettingsSearchController())
                .pushChangeHandler(SimpleSwapChangeHandler(removesFromViewOnPush = isLowRam))
                .popChangeHandler(fadeTransactionHandler()),
        )
    }

    private fun navigateTo(controller: Controller) {
        router.pushController(controller.withFadeTransaction())
    }

    private companion object {
        private const val URL_HELP = "https://rokku-app.github.io/docs/guides/troubleshooting/"
    }
}
