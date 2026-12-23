package eu.kanade.tachiyomi.ui.setting.track

import android.net.Uri

class AnilistLoginActivity : BaseOAuthLoginActivity() {

    override val service get() = trackManager.aniList

    override fun loginWith(data: Uri?): (suspend () -> Unit)? =
        "(?:access_token=)(.*?)(?:&)".toRegex().find(data?.fragment.orEmpty())?.groupValues?.get(1)
            ?.let { { service.login(it) } }
}
