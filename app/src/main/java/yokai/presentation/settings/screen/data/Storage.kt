package yokai.presentation.settings.screen.data

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toFile
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.core.preference.Preference
import eu.kanade.tachiyomi.util.system.tryTakePersistableUriPermission

/**
 * Where the file picker of Android has to open to show [location], a folder of the app. Without it,
 * it opens at the last folder used for anything, such as the one of a restored backup.
 */
fun pickerUriOf(location: Uri): Uri {
    if (location.scheme != ContentResolver.SCHEME_FILE) return location
    val path = location.toFile().toRelativeString(Environment.getExternalStorageDirectory())
    return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$path")
}

@Composable
fun storageLocationPicker(
    baseStorageDirectory: Preference<String>,
): ManagedActivityResultLauncher<Uri?, Uri?> {
    val context = LocalContext.current

    return rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION

            context.tryTakePersistableUriPermission(uri, flags)
            UniFile.fromUri(context, uri)?.let {
                baseStorageDirectory.set(it.uri.toString())
            }
        }
    }
}
