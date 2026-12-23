package eu.kanade.tachiyomi.ui.setting.track

import android.net.Uri

class MangaBakaLoginActivity : BaseOAuthLoginActivity() {

    override val service get() = trackManager.mangaBaka

    override fun loginWith(data: Uri?): (suspend () -> Unit)? {
        val state = data?.getQueryParameter("state") ?: return null
        val code = data.getQueryParameter("code") ?: return null
        if (!service.verifyOAuthState(state)) return null
        return { service.login(code) }
    }
}
