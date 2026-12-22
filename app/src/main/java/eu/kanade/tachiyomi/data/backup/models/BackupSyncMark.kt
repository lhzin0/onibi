package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * Something undone on a device, and when. Syncing otherwise only ever adds up what the devices have,
 * so without this whatever is removed from one of them would come back from the others.
 */
@Serializable
data class BackupSyncMark(
    @ProtoNumber(1) val source: Long,
    @ProtoNumber(2) val mangaUrl: String,
    @ProtoNumber(3) val type: Int,
    @ProtoNumber(4) val at: Long,
    @ProtoNumber(5) val value: Boolean = false,
    /** Empty for what's about the series itself */
    @ProtoNumber(6) val chapterUrl: String = "",
) {
    companion object {
        /** In the library or not */
        const val FAVORITE = 1
        const val READ = 2
        const val BOOKMARK = 3

        /** Categories, notes and hidden scanlators, which are replaced as a whole: [value] says nothing */
        const val DETAILS = 4

        /** Whether a category exists. [mangaUrl] is its name. */
        const val CATEGORY = 5

        /**
         * A chapter taken out of the history. Unlike the others, [at] is when it had last been read,
         * so that reading it again counts. [value] tells whether the time spent on it is kept.
         */
        const val HISTORY = 6

        /** Whether a tracker is linked. [chapterUrl] is its id. */
        const val TRACKER = 7
    }
}
