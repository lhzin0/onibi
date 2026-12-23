package eu.kanade.tachiyomi.ui.setting.track

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.lifecycle.lifecycleScope
import eu.kanade.tachiyomi.data.track.TrackManager
import eu.kanade.tachiyomi.data.track.TrackPreferences
import eu.kanade.tachiyomi.data.track.TrackService
import eu.kanade.tachiyomi.ui.base.activity.BaseThemedActivity
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.launchUI
import eu.kanade.tachiyomi.util.system.openInBrowser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy
import java.security.SecureRandom
import java.util.Base64

abstract class BaseOAuthLoginActivity : BaseThemedActivity() {

    internal val trackManager: TrackManager by injectLazy()
    private val trackPreferences: TrackPreferences by injectLazy()

    abstract val service: TrackService

    /** The login that the result in [data] allows, or null if it was refused */
    abstract fun loginWith(data: Uri?): (suspend () -> Unit)?

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val view = ProgressBar(this)
        setContentView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )

        val login = loginWith(intent.data)
        // Any web page can open these links, so a result nobody asked for can't touch the account
        if (login == null || !trackPreferences.finishLogin(service, intent.data?.returnedState())) {
            returnToSettings()
            return
        }
        lifecycleScope.launchUI {
            // Being cut short, by a rotation for example, would count as a failed login
            withContext(NonCancellable + Dispatchers.IO) { login() }
            returnToSettings()
        }
    }

    private fun returnToSettings() {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivity(intent)
        finishAfterTransition()
    }
}

/** Services answer in the query, or in the fragment when what comes back is the token itself */
private fun Uri.returnedState(): String? =
    getQueryParameter("state") ?: Uri.Builder().encodedQuery(encodedFragment).build().getQueryParameter("state")

/**
 * Opens the page to log in to [service], whose result comes back to its [BaseOAuthLoginActivity]
 *
 * @param sendState false for services that don't return it, or that check their own
 */
fun Context.openTrackerLogin(service: TrackService, url: Uri, sendState: Boolean = true) {
    val state = if (sendState) randomState() else ""
    Injekt.get<TrackPreferences>().startLogin(service, state)
    val loginUrl = if (sendState) url.buildUpon().appendQueryParameter("state", state).build() else url
    openInBrowser(loginUrl, service.getLogoColor(), true)
}

private fun randomState(): String {
    val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}
