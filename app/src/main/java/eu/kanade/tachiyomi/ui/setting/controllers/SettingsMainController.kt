package eu.kanade.tachiyomi.ui.setting.controllers

import android.app.ActivityManager
import android.content.ClipboardManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.core.content.getSystemService
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePaddingRelative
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
import eu.kanade.tachiyomi.ui.base.SmallToolbarInterface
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
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.isTablet
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.view.fadeTransactionHandler
import eu.kanade.tachiyomi.util.view.isControllerVisible
import eu.kanade.tachiyomi.util.view.openInBrowser
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import eu.kanade.tachiyomi.widget.GlassHostLayout
import kotlinx.coroutines.launch
import yokai.i18n.MR
import yokai.presentation.settings.ComposableSettings
import yokai.util.lang.getString
import eu.kanade.tachiyomi.ui.setting.titleMRes as titleRes

class SettingsMainController : SettingsLegacyController(), SmallToolbarInterface {

    private var searchBar: View? = null

    init {
        setHasOptionsMenu(true)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup, savedInstanceState: Bundle?): View {
        val content = super.onCreateView(inflater, container, savedInstanceState)
        val root = GlassHostLayout(content.context)
        root.addView(content)
        inflater.inflate(R.layout.settings_search_bar, root)
        searchBar = root.findViewById<View>(R.id.settings_search_bar).apply {
            if (context.isTablet()) updateLayoutParams { width = 480.dpToPx }
            setOnClickListener { openSearch() }
            setOnLongClickListener {
                val clipboard = context.getSystemService<ClipboardManager>()
                openSearch(clipboard?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty())
                true
            }
        }
        return root
    }

    override fun onDestroyView(view: View) {
        searchBar = null
        super.onDestroyView(view)
    }

    override fun onInsetsApplied(insets: WindowInsetsCompat) {
        val bar = searchBar ?: return
        val margin = bar.resources.getDimensionPixelSize(R.dimen.floating_nav_bottom_margin)
        val systemBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
        bar.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = margin + systemBottom }
        bar.doOnLayout { listView.updatePaddingRelative(bottom = systemBottom + margin + it.height) }
    }

    override fun setupPreferenceScreen(screen: PreferenceScreen) = with(screen) {
        titleRes = MR.strings.settings

        val tintColor = context.getResourceColor(R.attr.colorSecondary)

        preferenceCategory {
            preference {
                iconRes = R.drawable.ic_tune_24dp
                iconTint = tintColor
                titleRes = MR.strings.general
                onClick { navigateTo(SettingsGeneralController()) }
            }
            preference {
                iconRes = R.drawable.ic_appearance_outline_24dp
                iconTint = tintColor
                titleRes = MR.strings.appearance
                onClick { navigateTo(SettingsAppearanceController()) }
            }
        }
        preferenceCategory {
            preference {
                iconRes = R.drawable.ic_library_outline_24dp
                iconTint = tintColor
                titleRes = MR.strings.library
                onClick { navigateTo(SettingsLibraryController()) }
            }
            preference {
                iconRes = R.drawable.ic_read_outline_24dp
                iconTint = tintColor
                titleRes = MR.strings.reader
                onClick { navigateTo(SettingsReaderController()) }
            }
            preference {
                iconRes = R.drawable.ic_file_download_24dp
                iconTint = tintColor
                titleRes = MR.strings.downloads
                onClick { navigateTo(SettingsDownloadController()) }
            }
            preference {
                iconRes = R.drawable.ic_browse_outline_24dp
                iconTint = tintColor
                titleRes = MR.strings.browse
                onClick { navigateTo(SettingsBrowseController()) }
            }
        }
        preferenceCategory {
            preferenceLongClickable {
                iconRes = R.drawable.ic_sync_24dp
                iconTint = tintColor
                titleRes = MR.strings.tracking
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
                    onClick { navigateTo(SettingsConnectionsController()) }
                }
            }
        }
        preferenceCategory {
            preference {
                iconRes = R.drawable.ic_storage_24dp
                iconTint = tintColor
                titleRes = MR.strings.data_and_storage
                onClick { navigateTo(SettingsDataController()) }
            }
            preference {
                iconRes = R.drawable.ic_security_24dp
                iconTint = tintColor
                titleRes = MR.strings.security
                onClick { navigateTo(SettingsSecurityController()) }
            }
            preferenceLongClickable {
                iconRes = R.drawable.ic_code_24dp
                iconTint = tintColor
                titleRes = MR.strings.advanced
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
        // It has its own bar
        menu.removeItem(R.id.action_search)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_help -> openInBrowser(URL_HELP)
        }
        return super.onOptionsItemSelected(item)
    }

    private fun openSearch(query: String = "") {
        // Two taps in a row
        if (!isControllerVisible) return
        val isLowRam = activity?.getSystemService<ActivityManager>()?.isLowRamDevice == true
        router.pushController(
            RouterTransaction.with(SettingsSearchController().apply { this.query = query })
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
