package eu.kanade.tachiyomi.data.sync

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException

class SyncSessionTest {

    @TempDir
    lateinit var directory: File

    private class MemoryFile(var bytes: ByteArray = ByteArray(0)) : SyncFile {
        var writes = 0
        var onRead: (Int) -> Unit = {}
        var failsAfter: Int? = null
        private var reads = 0

        override fun read(): ByteArray {
            onRead(++reads)
            return bytes
        }

        override fun write(bytes: ByteArray) {
            writes++
            failsAfter?.let {
                this.bytes = bytes.copyOf(it)
                throw IOException("Interrupted")
            }
            this.bytes = bytes
        }
    }

    private class MemoryLibrary(vararg urls: String) : SyncLibrary {
        var backup = Backup(urls.map { manga(it) })
        var applied = 0

        override suspend fun read() = backup

        override suspend fun apply(categories: List<BackupCategory>, changes: List<Pair<BackupManga, BackupManga?>>) {
            applied++
            val changed = changes.associate { (manga, _) -> manga.url to manga }
            backup = Backup(
                backup.backupManga.map { changed[it.url] ?: it } + changes.filter { it.second == null }.map { it.first },
                categories,
            )
        }

        val favorites get() = backup.backupManga.filter { it.favorite }.map { it.url }.toSet()

        fun remove(url: String) {
            backup = backup.copy(backupManga = backup.backupManga.filter { it.url != url })
        }
    }

    private var time = 0L

    private fun session(file: SyncFile, library: SyncLibrary, device: String) =
        SyncSession(file, library, File(directory, device), now = { ++time })

    @Test
    fun `two devices end up with the same, and the file is only written when needed`() = runTest {
        val file = MemoryFile()
        val phone = MemoryLibrary("a")
        val tablet = MemoryLibrary("b")
        assertFalse(session(file, phone, "phone").sync())
        assertTrue(session(file, tablet, "tablet").sync())
        assertTrue(session(file, phone, "phone").sync())
        assertEquals(setOf("a", "b"), phone.favorites)
        assertEquals(setOf("a", "b"), tablet.favorites)

        val writes = file.writes
        assertFalse(session(file, phone, "phone").sync())
        assertFalse(session(file, tablet, "tablet").sync())
        assertEquals(writes, file.writes)
        assertEquals(1, phone.applied)
    }

    @Test
    fun `a removal gets to the other device`() = runTest {
        val file = MemoryFile()
        val phone = MemoryLibrary("a", "b")
        val tablet = MemoryLibrary()
        session(file, phone, "phone").sync()
        session(file, tablet, "tablet").sync()
        phone.remove("a")
        session(file, phone, "phone").sync()
        session(file, tablet, "tablet").sync()
        session(file, phone, "phone").sync()
        assertEquals(setOf("b"), tablet.favorites)
        assertEquals(setOf("b"), phone.favorites)
    }

    @Test
    fun `any other file is left alone`() = runTest {
        val backup = SyncSession.encode(Backup(listOf(manga("x"))))
        listOf("holiday photo".toByteArray(), backup).forEach { content ->
            val file = MemoryFile(content)
            val phone = MemoryLibrary("a")
            assertThrows<NotASyncFileException> { session(file, phone, "phone").sync() }
            assertArrayEquals(content, file.bytes)
            assertEquals(0, phone.applied)
        }
    }

    @Test
    fun `a write that was interrupted is recovered from`() = runTest {
        val file = MemoryFile()
        val phone = MemoryLibrary("a")
        session(file, phone, "phone").sync()
        phone.backup = Backup(phone.backup.backupManga + manga("b"))
        file.failsAfter = 20
        assertThrows<IOException> { session(file, phone, "phone").sync() }
        file.failsAfter = null
        // Others don't know what's in there
        val tablet = MemoryLibrary("c")
        assertThrows<NotASyncFileException> { session(file, tablet, "tablet").sync() }

        session(file, phone, "phone").sync()
        session(file, tablet, "tablet").sync()
        assertEquals(setOf("a", "b", "c"), tablet.favorites)
    }

    @Test
    fun `a change made to the file meanwhile isn't overwritten`() = runTest {
        val file = MemoryFile()
        val phone = MemoryLibrary("a")
        val tablet = MemoryLibrary("b")
        session(file, phone, "phone").sync()
        file.onRead = { read ->
            // Right after the tablet reads it for the first time
            if (read == 5) file.bytes = SyncSession.encode(Backup(listOf(manga("a"), manga("late")), syncVersion = 1))
        }
        // Whatever the read it happens at, nothing of it can be missing
        session(file, tablet, "tablet").sync()
        session(file, phone, "phone").sync()
        session(file, tablet, "tablet").sync()
        assertEquals(setOf("a", "b", "late"), tablet.favorites)
        assertEquals(setOf("a", "b", "late"), phone.favorites)
    }

    @Test
    fun `gives up on a file that never stops changing`() = runTest {
        val file = MemoryFile()
        file.onRead = { file.bytes = SyncSession.encode(Backup(listOf(manga("m$it")), syncVersion = 1)) }
        val phone = MemoryLibrary("a")
        assertThrows<SyncFileBusyException> { session(file, phone, "phone").sync() }
        assertEquals(0, file.writes)
        assertEquals(0, phone.applied)
    }

    companion object {
        private fun manga(url: String) =
            BackupManga(source = 1, url = url, title = url, dateAdded = 1, chapters = listOf(BackupChapter("c1", "Chapter 1")))
    }
}
