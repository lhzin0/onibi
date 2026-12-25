package eu.kanade.tachiyomi.util.storage

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.net.toFile
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.BuildConfig
import java.io.File

/**
 * Returns the uri of a file
 *
 * @param context context of application
 */
fun File.getUriCompat(context: Context): Uri {
    return FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".provider", this)
}

/** The documents of a folder chosen by the user already have a uri that can be shared */
fun UniFile.getUriCompat(context: Context): Uri =
    if (uri.scheme == ContentResolver.SCHEME_FILE) uri.toFile().getUriCompat(context) else uri
