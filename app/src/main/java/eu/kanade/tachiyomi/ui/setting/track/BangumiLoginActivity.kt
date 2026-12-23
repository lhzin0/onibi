package eu.kanade.tachiyomi.ui.setting.track

import android.net.Uri

class BangumiLoginActivity : BaseOAuthLoginActivity() {

    override val service get() = trackManager.bangumi

    override fun loginWith(data: Uri?): (suspend () -> Unit)? =
        data?.getQueryParameter("code")?.let { { service.login(it) } }
}
