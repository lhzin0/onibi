package eu.kanade.tachiyomi.data.backup

import android.net.Uri
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** What's in a backup, without holding its entries */
class BackupSummary {
    /** How many entries each source has */
    val entriesBySource = mutableMapOf<Long, Int>()
    val librarySources = mutableSetOf<Long>()
    val trackerIds = mutableSetOf<Long>()

    /** Entries out of the library, which are only there for their history */
    var extraEntries = 0
        private set

    /** Everything but the entries */
    lateinit var metadata: Backup
        private set

    fun add(entry: Entry) {
        entriesBySource[entry.source] = (entriesBySource[entry.source] ?: 0) + 1
        if (entry.favorite) librarySources += entry.source else extraEntries++
        entry.tracking.mapTo(trackerIds) { it.syncId.toLong() }
    }

    /** Keys of the settings that a clean restore leaves out: nothing in the library uses them, nor is their source installed */
    fun extraSourcePreferences(isInstalled: (Long) -> Boolean) = metadata.backupSourcePreferences
        .map { it.sourceKey }
        .filter { key ->
            val id = key.removePrefix(SOURCE_KEY_PREFIX).toLongOrNull()
            id != null && id !in librarySources && !isInstalled(id)
        }
        .toSet()

    // Only the fields needed here, so decoding skips the rest of each entry
    @Serializable
    class Entry(
        @ProtoNumber(1) val source: Long,
        @ProtoNumber(18) val tracking: List<BackupTracking> = emptyList(),
        @ProtoNumber(100) val favorite: Boolean = true,
    )

    companion object {
        private const val SOURCE_KEY_PREFIX = "source_"

        fun of(decoder: BackupDecoder, uri: Uri) = BackupSummary().apply {
            metadata = decoder.decodeMetadata(uri, Entry.serializer(), ::add).backup
        }
    }
}
