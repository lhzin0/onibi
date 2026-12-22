package eu.kanade.tachiyomi.data.sync

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import kotlinx.serialization.protobuf.ProtoBuf
import okio.Buffer
import okio.Sink
import okio.Source
import okio.buffer
import okio.gzip
import java.io.File
import java.io.IOException

/** Where the library shared by the devices is kept */
interface SyncFile {
    fun read(): ByteArray
    fun write(bytes: ByteArray)
}

/** What's in this device */
interface SyncLibrary {
    suspend fun read(): Backup

    /**
     * @param categories all there should be
     * @param changes how each series should be, and how it was in [read] if it's there already
     */
    suspend fun apply(categories: List<BackupCategory>, changes: List<Pair<BackupManga, BackupManga?>>)
}

/** The file isn't one this app made to sync, and it's left alone */
class NotASyncFileException : IOException()

/** The file kept changing while it was being used */
class SyncFileBusyException : IOException()

/**
 * Brings this device and [file] up to date with each other.
 *
 * @param directory for what this device has to remember from one time to the next
 */
class SyncSession(
    private val file: SyncFile,
    private val library: SyncLibrary,
    private val directory: File,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val lastFile = File(directory, "last.tachibk")

    /** What was in the file before being replaced */
    private val previousFile = File(directory, "previous.tachibk")

    /** What's being written. It only exists while that didn't finish */
    private val pendingFile = File(directory, "pending.tachibk")

    /** @return whether this device got something new */
    suspend fun sync(): Boolean {
        directory.mkdirs()
        val last = lastFile.takeIf { it.exists() }?.let { runCatching { decode(it.readBytes()) }.getOrNull() }
        var local = library.read()
        var hasNews = false
        repeat(MAX_ATTEMPTS) {
            val bytes = file.read()
            val shared = runCatching { decode(bytes) }.getOrNull()
            // Broken by this device, as it was interrupted while writing
            val isBroken = shared == null && pendingFile.exists()
            val remote = if (isBroken) decode(pendingFile.readBytes()) else shared
            val isForeign = if (remote == null) bytes.isNotEmpty() else remote.syncVersion == 0
            if (isForeign) throw NotASyncFileException()
            val merged = SyncMerger.merge(local, remote ?: Backup(emptyList()), SyncMerger.marksOf(last, local, remote, now()))
            // Nobody else may have written in the meantime
            if (!file.read().contentEquals(bytes)) return@repeat

            val changes = SyncMerger.changesFor(local, merged, last)
            if (changes.isNotEmpty() || merged.hasOtherCategories(local)) {
                library.apply(merged.backupCategories, changes)
                hasNews = true
                // What really got in: anything that failed can't be taken for undone later
                local = library.read()
            }
            val known = local.copy(syncMarks = merged.syncMarks)
            // Seen from the file, so that it's only written when there's really something to add
            val result = if (remote == null) merged else SyncMerger.merge(remote, known, remote.syncMarks)
            if (remote == null || isBroken || !result.isSameAs(remote)) replace(bytes, encode(result), isBroken)
            save(lastFile, encode(SyncMerger.remember(local, last, merged.syncMarks)))
            return hasNews
        }
        throw SyncFileBusyException()
    }

    private fun replace(old: ByteArray, new: ByteArray, isBroken: Boolean) {
        if (old.isNotEmpty() && !isBroken) save(previousFile, old)
        save(pendingFile, new)
        file.write(new)
        // Whoever keeps the file may still be handling it, but it can't be left broken
        decode(file.read())
        pendingFile.delete()
    }

    /** Never leaves half a file behind */
    private fun save(target: File, bytes: ByteArray) {
        val temporary = File(directory, "${target.name}.tmp")
        temporary.writeBytes(bytes)
        if (!temporary.renameTo(target)) {
            target.delete()
            if (!temporary.renameTo(target)) throw IOException("Couldn't save ${target.name}")
        }
    }

    private fun Backup.hasOtherCategories(local: Backup) =
        backupCategories.mapTo(hashSetOf()) { it.name } != local.backupCategories.mapTo(hashSetOf()) { it.name }

    /** Categories aren't comparable by themselves */
    private fun Backup.isSameAs(other: Backup) = backupManga == other.backupManga &&
        syncMarks == other.syncMarks &&
        backupCategories.map { Triple(it.name, it.order, it.flags) } == other.backupCategories.map { Triple(it.name, it.order, it.flags) }

    companion object {
        private const val MAX_ATTEMPTS = 3

        fun encode(backup: Backup): ByteArray {
            val result = Buffer()
            (result as Sink).gzip().buffer().use { it.write(ProtoBuf.encodeToByteArray(Backup.serializer(), backup)) }
            return result.readByteArray()
        }

        fun decode(bytes: ByteArray): Backup {
            if (bytes.isEmpty()) throw IOException("Empty file")
            val source: Source = Buffer().write(bytes)
            val content = source.gzip().buffer().use { it.readByteArray() }
            return ProtoBuf.decodeFromByteArray(Backup.serializer(), content)
        }
    }
}
