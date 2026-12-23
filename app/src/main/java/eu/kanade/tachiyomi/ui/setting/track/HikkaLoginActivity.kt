package eu.kanade.tachiyomi.ui.setting.track

import android.net.Uri

class HikkaLoginActivity : BaseOAuthLoginActivity() {

    override val service get() = trackManager.hikka

    override fun loginWith(data: Uri?): (suspend () -> Unit)? =
        data?.getQueryParameter("reference")?.let { { service.login(it) } }
}
