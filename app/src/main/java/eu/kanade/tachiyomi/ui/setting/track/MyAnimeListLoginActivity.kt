package eu.kanade.tachiyomi.ui.setting.track

import android.net.Uri

class MyAnimeListLoginActivity : BaseOAuthLoginActivity() {

    override val service get() = trackManager.myAnimeList

    override fun loginWith(data: Uri?): (suspend () -> Unit)? =
        data?.getQueryParameter("code")?.let { { service.login(it) } }
}
