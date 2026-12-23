package yokai.presentation.onboarding.steps

import android.app.Activity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import yokai.presentation.settings.appearance.ThemeSection
import yokai.presentation.theme.Size

internal class ThemeStep : OnboardingStep {
    override val isComplete: Boolean = true

    @Composable
    override fun Content() {
        val context = LocalContext.current
        Box(Modifier.padding(vertical = Size.medium)) {
            ThemeSection(
                onThemeChanged = { (context as? Activity)?.let { ActivityCompat.recreate(it) } },
                onCustomColorClick = null,
            )
        }
    }
}
