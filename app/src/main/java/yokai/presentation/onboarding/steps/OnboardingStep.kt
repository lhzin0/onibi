package yokai.presentation.onboarding.steps

import androidx.compose.runtime.Composable

internal interface OnboardingStep {

    val isComplete: Boolean

    /** Called when leaving for what comes after it */
    fun onNext() {}

    @Composable
    fun Content()
}
