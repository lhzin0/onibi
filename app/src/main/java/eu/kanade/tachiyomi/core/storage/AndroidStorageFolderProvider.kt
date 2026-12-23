package eu.kanade.tachiyomi.core.storage

import android.content.Context
import android.os.Build
import android.os.Environment
import androidx.core.net.toUri
import co.touchlab.kermit.Logger
import yokai.i18n.MR
import yokai.util.lang.getString
import java.io.File

class AndroidStorageFolderProvider(
    private val context: Context,
) : FolderProvider {

    override fun directory(): File {
        return File(
            Environment.getExternalStorageDirectory().absolutePath + File.separator +
                context.getString(MR.strings.app_normalized_name),
        )
    }

    override fun path(): String {
        return directory().toUri().toString()
    }

    /** Folder that can be used without asking for any permission, for who doesn't want to pick one */
    fun suggestedDirectory(): File {
        val parent = if (isSuggestionKept) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        } else {
            context.getExternalFilesDir(null) ?: context.filesDir
        }
        val name = context.getString(MR.strings.app_normalized_name)
        // What a previous install left there can't be read nor replaced by this one
        return generateSequence(1) { it + 1 }
            .map { File(parent, if (it == 1) name else "$name $it") }
            .first { !it.exists() }
    }

    /** Creates the suggested [directory], or gives one of the app's own where that's not possible */
    fun create(directory: File): File {
        if (directory.isDirectory || directory.mkdirs()) return directory
        Logger.e { "Unable to create $directory" }
        return context.getExternalFilesDir(null) ?: context.filesDir
    }

    companion object {
        /** Whether the suggested folder outlives the app. Older versions need a permission for the shared ones */
        val isSuggestionKept = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    }
}
