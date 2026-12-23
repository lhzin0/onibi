package eu.kanade.tachiyomi.ui.setting.controllers

import androidx.compose.runtime.Composable
import eu.kanade.tachiyomi.ui.base.controller.BaseComposeController
import yokai.presentation.settings.appearance.AppIconScreen

class AppIconController : BaseComposeController() {

    @Composable
    override fun ScreenContent() {
        AppIconScreen()
    }
}
