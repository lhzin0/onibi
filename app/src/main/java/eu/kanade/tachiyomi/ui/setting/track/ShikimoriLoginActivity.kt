package eu.kanade.tachiyomi.ui.setting.track

import android.net.Uri

class ShikimoriLoginActivity : BaseOAuthLoginActivity() {

    override val service get() = trackManager.shikimori

    override fun loginWith(data: Uri?): (suspend () -> Unit)? =
        data?.getQueryParameter("code")?.let { { service.login(it) } }
}
