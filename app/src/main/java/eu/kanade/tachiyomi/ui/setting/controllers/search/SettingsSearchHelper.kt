package eu.kanade.tachiyomi.ui.setting.controllers.search

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import androidx.preference.Preference
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceManager
import com.bluelinelabs.conductor.Controller
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.setting.SettingsLegacyController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsAppearanceController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsAppearanceMoreController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsBrowseController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsDataController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsDownloadController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsGeneralController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsLibraryController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsReaderController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsReaderControlsController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsReaderPagedController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsReaderStripController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsSecurityController
import eu.kanade.tachiyomi.ui.setting.controllers.legacy.SettingsAdvancedLegacyController
import eu.kanade.tachiyomi.ui.setting.controllers.legacy.SettingsDataLegacyController
import eu.kanade.tachiyomi.ui.setting.controllers.legacy.SettingsSecurityLegacyController
import eu.kanade.tachiyomi.util.system.isLTR
import kotlinx.coroutines.cancel
import kotlinx.coroutines.yield
import yokai.i18n.MR
import yokai.util.lang.getString

object SettingsSearchHelper {
    private var prefSearchResultList: List<SettingsSearchResult> = emptyList()

    /**
     * All subclasses of `SettingsController` should be listed here, in order to have their preferences searchable.
     * The ones made with Compose can't be read this way, so it's their older versions that are.
     */
    private val pages = listOf(
        Page(::SettingsGeneralController),
        Page(::SettingsAppearanceController),
        Page(::SettingsAppearanceMoreController, parentRes = MR.strings.appearance),
        Page(::SettingsLibraryController),
        Page(::SettingsReaderController),
        Page(::SettingsReaderPagedController, parentRes = MR.strings.reader),
        Page(::SettingsReaderStripController, parentRes = MR.strings.reader),
        Page(::SettingsReaderControlsController, parentRes = MR.strings.reader),
        Page(::SettingsDownloadController),
        Page(::SettingsBrowseController),
        Page(::SettingsDataLegacyController, ::SettingsDataController),
        Page(::SettingsSecurityLegacyController, ::SettingsSecurityController),
        Page(::SettingsAdvancedLegacyController),
    )

    /**
     * Must be called from the main thread to populate `prefSearchResultList`. It makes every page of settings, so the
     * screen gets to draw after each one of them.
     */
    @SuppressLint("RestrictedApi")
    suspend fun loadPreferences(context: Context) {
        val preferenceManager = PreferenceManager(context)
        prefSearchResultList = buildList {
            pages.forEach { page ->
                val ctrl = page.newReadController()
                val settingsPrefScreen =
                    ctrl.setupPreferenceScreen(preferenceManager.createPreferenceScreen(context))
                val title = settingsPrefScreen.title.toString()
                val breadcrumbs = if (page.parentRes == null) {
                    title
                } else {
                    addLocalizedBreadcrumb(context.getString(page.parentRes), title, ctrl.resources)
                }
                val prefCount = settingsPrefScreen.preferenceCount
                for (i in 0 until prefCount) {
                    val rootPref = settingsPrefScreen.getPreference(i)
                    if (rootPref.title == null) continue // no title, not a preference. (note: only info notes appear to not have titles)
                    addLegacySettingSearchResult(page, ctrl.resources, rootPref, breadcrumbs)
                }
                // It's never shown, so nothing else would stop its rows from listening
                ctrl.viewScope.cancel()
                yield()
            }
        }
    }

    fun getFilteredResults(query: String): List<SettingsSearchResult> {
        return prefSearchResultList.filter {
            val inTitle = it.title.contains(query, true)
            val inSummary = it.summary.contains(query, true)
            val inBreadcrumb = it.breadcrumb.replace(">", "").contains(query, true)

            return@filter inTitle || inSummary || inBreadcrumb
        }
    }

    /**
     * Extracts the data needed from a `Preference` to create a `SettingsSearchResult`, and then adds it to this list
     * Future enhancement: make bold the text matched by the search query.
     */
    private fun MutableList<SettingsSearchResult>.addLegacySettingSearchResult(
        page: Page,
        resources: Resources?,
        pref: Preference,
        breadcrumbs: String = "",
    ) {
        when {
            pref is PreferenceGroup -> {
                val breadcrumbsStr = if (pref.title.isNullOrBlank()) {
                    breadcrumbs
                } else {
                    addLocalizedBreadcrumb(breadcrumbs, "${pref.title}", resources)
                }

                for (x in 0 until pref.preferenceCount) {
                    val subPref = pref.getPreference(x)
                    addLegacySettingSearchResult(page, resources, subPref, breadcrumbsStr) // recursion
                }
            }

            (pref.title != null && pref.isVisible) -> {
                // Is an actual preference
                val title = pref.title.toString()
                // ListPreferences occasionally run into ArrayIndexOutOfBoundsException issues
                val summary = try {
                    pref.summary?.toString() ?: ""
                } catch (e: Throwable) {
                    ""
                }

                add(
                    SettingsSearchResult(
                        key = pref.key,
                        title = title,
                        summary = summary,
                        breadcrumb = breadcrumbs,
                        newController = page.newController,
                    ),
                )
            }
        }
    }

    private fun addLocalizedBreadcrumb(path: String, node: String, resources: Resources?): String {
        return if ((resources ?: Resources.getSystem()).isLTR) {
            // This locale reads left to right.
            "$path > $node"
        } else {
            // This locale reads right to left.
            "$node < $path"
        }
    }

    data class SettingsSearchResult(
        val key: String?,
        val title: String,
        val summary: String,
        val breadcrumb: String,
        val newController: () -> Controller,
    )

    /**
     * @param newReadController the page that the options are read from
     * @param newController the one that opens
     * @param parentRes page that it's opened from, when not from the main one
     */
    private class Page(
        val newReadController: () -> SettingsLegacyController,
        val newController: () -> Controller = newReadController,
        val parentRes: StringResource? = null,
    )
}
