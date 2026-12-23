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
        if (login == null || !trackPreferences.finishLogin(service)) {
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

/** Opens the page to log in to [service], whose result comes back to its [BaseOAuthLoginActivity] */
fun Context.openTrackerLogin(service: TrackService, url: Uri) {
    Injekt.get<TrackPreferences>().startLogin(service)
    openInBrowser(url, service.getLogoColor(), true)
}
