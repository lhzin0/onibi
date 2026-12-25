package yokai.presentation.settings.screen

import android.app.Activity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.fragment.app.FragmentActivity
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.preference.PreferenceValues
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.ui.security.SecureActivityDelegate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.isAuthenticationSupported
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import uy.kohesive.injekt.injectLazy
import yokai.i18n.MR
import yokai.presentation.component.preference.Preference
import yokai.presentation.settings.ComposableSettings
import yokai.presentation.settings.appearance.HiddenCoverSample
import yokai.util.lang.getString

object SettingsSecurityScreen : ComposableSettings() {

    private fun readResolve() = SettingsSecurityScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes(): StringResource = MR.strings.security

    @Composable
    override fun getPreferences(): List<Preference> {
        val securityPreferences: SecurityPreferences by injectLazy()
        val preferences: PreferencesHelper by injectLazy()

        val context = LocalContext.current
        val authSupported = remember { context.isAuthenticationSupported() }

        return buildList {
            if (authSupported) add(getLockGroup(securityPreferences, preferences))
            add(getPrivacyGroup(preferences))
        }
    }

    @Composable
    private fun getLockGroup(
        securityPreferences: SecurityPreferences,
        preferences: PreferencesHelper,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val useBiometricsPref = securityPreferences.useBiometrics()
        val useBiometrics by useBiometricsPref.collectAsState()

        return Preference.PreferenceGroup(
            title = "",
            preferenceItems = listOfNotNull(
                Preference.PreferenceItem.SwitchPreference(
                    pref = useBiometricsPref,
                    title = stringResource(MR.strings.lock_with_biometrics),
                    icon = ImageVector.vectorResource(R.drawable.ic_lock_24dp),
                    onValueChanged = {
                        (context as FragmentActivity).authenticate(
                            title = context.getString(MR.strings.lock_with_biometrics),
                            confirmationRequired = false,
                        )
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    pref = preferences.lockAfter(),
                    title = stringResource(MR.strings.lock_when_idle),
                    icon = ImageVector.vectorResource(R.drawable.ic_history_24dp),
                    entries = LockAfterValues.associateWith {
                        when (it) {
                            0 -> context.getString(MR.strings.always)
                            -1 -> context.getString(MR.strings.never)
                            else -> context.getString(MR.plurals.after_minutes, it, it)
                        }
                    }.toImmutableMap(),
                ).takeIf { useBiometrics },
            ).toImmutableList(),
        )
    }

    @Composable
    private fun getPrivacyGroup(preferences: PreferencesHelper): Preference.PreferenceGroup {
        val context = LocalContext.current
        val secureScreenSummary = stringResource(MR.strings.secure_screen_summary)

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.privacy),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.SwitchPreference(
                    pref = preferences.blurNsfwCovers(),
                    title = stringResource(MR.strings.blur_nsfw_covers),
                    subtitle = stringResource(MR.strings.blur_nsfw_covers_summary),
                    icon = ImageVector.vectorResource(R.drawable.ic_eye_off_24dp),
                ),
                Preference.PreferenceItem.CustomPreference(title = "") { HiddenCoverSample() },
                Preference.PreferenceItem.ListPreference(
                    pref = preferences.secureScreen(),
                    title = stringResource(MR.strings.secure_screen),
                    subtitleProvider = { value, entries -> entries[value]?.let { "$it. $secureScreenSummary" } },
                    icon = ImageVector.vectorResource(R.drawable.ic_security_24dp),
                    entries = PreferenceValues.SecureScreenMode.entries
                        .associateWith { stringResource(it.titleResId) }
                        .toImmutableMap(),
                    onValueChanged = {
                        // It's only saved after this, and that is where it's read from
                        preferences.secureScreen().set(it)
                        SecureActivityDelegate.setSecure(context as? Activity)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    pref = preferences.hideNotificationContent(),
                    title = stringResource(MR.strings.hide_notification_content),
                    icon = Icons.Outlined.Notifications,
                ),
            ),
        )
    }
}

private val LockAfterValues = listOf(0, 2, 5, 10, 20, 30, 60, 90, 120, -1)
