package eu.kanade.tachiyomi.ui.library.display

import android.view.View
import android.view.View.inflate
import androidx.core.view.isVisible
import com.bluelinelabs.conductor.Controller
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.library.LibraryController
import eu.kanade.tachiyomi.ui.setting.controllers.SettingsLibraryController
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import eu.kanade.tachiyomi.widget.TabbedBottomSheetDialog
import yokai.i18n.MR

open class TabbedLibraryDisplaySheet(val controller: Controller) :
    TabbedBottomSheetDialog(controller.activity!!) {

    private val displayView: LibraryDisplayView = inflate(
        controller.activity!!,
        R.layout.library_display_layout,
        null,
    ) as LibraryDisplayView
    private val badgesView: LibraryBadgesView = inflate(
        controller.activity!!,
        R.layout.library_badges_layout,
        null,
    ) as LibraryBadgesView
    private val categoryView: LibraryCategoryView = inflate(
        controller.activity!!,
        R.layout.library_category_layout,
        null,
    ) as LibraryCategoryView

    init {
        (controller as? LibraryController)?.let { libraryController ->
            displayView.controller = libraryController
            badgesView.controller = libraryController
            categoryView.controller = libraryController
        }
        displayView.mainView = controller.view
        val openSettings = {
            controller.router.pushController(SettingsLibraryController().withFadeTransaction())
        }
        setPanelTitle(MR.strings.display_options, openSettings.takeIf { controller !is SettingsLibraryController })
        categoryView.binding.addCategoriesButton.isVisible = controller is LibraryController
    }

    override fun dismiss() {
        super.dismiss()
        (controller as? LibraryController)?.displaySheet = null
    }

    override fun getTabViews(): List<View> = listOf(
        displayView,
        badgesView,
        categoryView,
    )

    override fun getTabTitles(): List<StringResource> = listOf(
        MR.strings.display,
        MR.strings.badges,
        MR.strings.categories,
    )
}
