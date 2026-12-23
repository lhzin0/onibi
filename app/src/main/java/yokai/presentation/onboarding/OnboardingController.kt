package yokai.presentation.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.ui.base.controller.BaseComposeController
import uy.kohesive.injekt.injectLazy
import yokai.domain.base.BasePreferences

class OnboardingController :
    BaseComposeController() {

    val basePreferences by injectLazy<BasePreferences>()

    @Composable
    override fun ScreenContent() {
        val hasShownOnboarding by basePreferences.hasShownOnboarding().collectAsState()

        val finishOnboarding: () -> Unit = {
            basePreferences.hasShownOnboarding().set(true)
            router.popCurrentController()
            // The bar has only just got a size, and leaves out the buttons it was given before that
            view?.post { activity?.invalidateOptionsMenu() }
        }

        BackHandler(
            enabled = !hasShownOnboarding,
            onBack = {
                // Prevent exiting if onboarding hasn't been completed
            },
        )

        OnboardingScreen(
            onComplete = finishOnboarding,
        )
    }
}
