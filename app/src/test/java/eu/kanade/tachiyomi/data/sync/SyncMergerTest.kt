package eu.kanade.tachiyomi.data.sync

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SyncMergerTest {

    /** A phone or tablet, following the same steps as the app when it syncs */
    private class Device(var library: Backup) {
        var last: Backup? = null

        fun sync(file: Backup?, now: Long): Backup {
            val marks = SyncMerger.marksOf(last, library, file, now)
            val merged = SyncMerger.merge(library, file ?: Backup(emptyList()), marks)
            library = Backup(merged.backupManga, merged.backupCategories)
            last = library.copy(syncMarks = merged.syncMarks)
            return merged
        }

        fun manga(url: String = "a") = library.backupManga.single { it.url == url }

        fun change(url: String = "a", block: BackupManga.() -> BackupManga) {
            library = library.copy(backupManga = library.backupManga.map { if (it.url == url) it.block() else it })
        }

        fun chapter(n: Int, block: BackupChapter.() -> BackupChapter) =
            change { copy(chapters = chapters.map { if (it.url == "c$n") it.block() else it }) }

        fun names(url: String = "a") = manga(url).categories
            .map { order -> library.backupCategories.single { it.order == order }.name }.toSet()
    }

    private fun chapter(n: Int, read: Boolean = false, page: Int = 0) =
        BackupChapter("c$n", "Chapter $n", read = read, lastPageRead = page, chapterNumber = n.toFloat())

    private fun manga(url: String = "a", chapters: List<BackupChapter> = (1..3).map { chapter(it) }, addedAt: Long = 1) =
        BackupManga(source = 1, url = url, title = url, chapters = chapters, dateAdded = addedAt)

    private fun device(vararg manga: BackupManga, categories: List<BackupCategory> = emptyList()) =
        Device(Backup(manga.toList(), categories))

    /** Two devices that already have the same */
    private fun pair(vararg manga: BackupManga): Triple<Device, Device, Backup> {
        val phone = device(*manga)
        val tablet = device()
        val file = tablet.sync(phone.sync(null, 10), 11)
        return Triple(phone, tablet, phone.sync(file, 12))
    }

    @Test
    fun `an empty device gets everything`() {
        val (phone, tablet, _) = pair(manga("a", listOf(chapter(1, read = true), chapter(2, page = 7))), manga("b"))
        assertEquals(phone.library.backupManga, tablet.library.backupManga)
        assertEquals(7, tablet.manga().chapters[1].lastPageRead)
    }

    @Test
    fun `syncing again changes nothing`() {
        val (phone, _, file) = pair(manga(), manga("b"))
        val before = phone.library.backupManga
        val again = phone.sync(file, 20)
        assertEquals(before, phone.library.backupManga)
        assertEquals(file, again.copy(backupCategories = file.backupCategories))
        assertTrue(again.syncMarks.isEmpty())
    }

    @Test
    fun `what was read on both adds up`() {
        val (phone, tablet, file) = pair(manga())
        phone.chapter(1) { copy(read = true) }
        tablet.chapter(2) { copy(read = true) }
        phone.sync(tablet.sync(phone.sync(file, 20), 21), 22)
        assertEquals(listOf(true, true, false), phone.manga().chapters.map { it.read })
        assertEquals(phone.manga().chapters, tablet.manga().chapters)
    }

    @Test
    fun `the page is the one of the device used last`() {
        val (phone, tablet, file) = pair(manga())
        phone.chapter(1) { copy(lastPageRead = 20) }
        phone.change { copy(history = listOf(BackupHistory("c1", lastRead = 100, readDuration = 50))) }
        tablet.chapter(1) { copy(lastPageRead = 5) }
        tablet.change { copy(history = listOf(BackupHistory("c1", lastRead = 200, readDuration = 30))) }
        phone.sync(tablet.sync(phone.sync(file, 210), 211), 212)
        assertEquals(5, phone.manga().chapters[0].lastPageRead)
        assertEquals(listOf(BackupHistory("c1", 200, 50)), phone.manga().history)
    }

    @Test
    fun `a chapter marked as unread stays so, until it's read again`() {
        val (phone, tablet, file) = pair(manga(chapters = listOf(chapter(1, read = true))))
        phone.chapter(1) { copy(read = false) }
        val after = tablet.sync(phone.sync(file, 20), 21)
        assertFalse(tablet.manga().chapters[0].read)
        phone.sync(after, 22)
        assertFalse(phone.manga().chapters[0].read)

        tablet.chapter(1) { copy(read = true) }
        phone.sync(tablet.sync(after, 30), 31)
        assertTrue(phone.manga().chapters[0].read)
    }

    @Test
    fun `reading on a device that didn't know it was marked as unread counts`() {
        val (phone, tablet, file) = pair(manga(chapters = listOf(chapter(1, read = true))))
        phone.chapter(1) { copy(read = false) }
        tablet.change { copy(history = listOf(BackupHistory("c1", lastRead = 25, readDuration = 5))) }
        phone.sync(tablet.sync(phone.sync(file, 20), 26), 27)
        assertTrue(phone.manga().chapters[0].read)
        assertTrue(tablet.manga().chapters[0].read)
    }

    @Test
    fun `a removed series leaves the other device and doesn't come back`() {
        val (phone, tablet, file) = pair(manga(), manga("b"))
        // Series without anything read aren't even exported once removed
        phone.library = phone.library.copy(backupManga = phone.library.backupManga.filter { it.url != "a" })
        val after = tablet.sync(phone.sync(file, 20), 21)
        assertFalse(tablet.manga().favorite)
        assertTrue(tablet.manga("b").favorite)
        phone.sync(after, 22)
        assertFalse(phone.manga().favorite)
    }

    @Test
    fun `a series added back is kept`() {
        val (phone, tablet, file) = pair(manga(), manga("b"))
        phone.change { copy(favorite = false) }
        val after = tablet.sync(phone.sync(file, 20), 21)
        tablet.change { copy(favorite = true, dateAdded = 30) }
        val again = phone.sync(tablet.sync(after, 31), 32)
        assertTrue(phone.manga().favorite)

        // Also by a device that comes later, and has never seen it removed
        val third = device(manga(addedAt = 5))
        third.sync(again, 40)
        assertTrue(third.manga().favorite)
        phone.sync(third.last, 41)
        assertTrue(phone.manga().favorite)
    }

    @Test
    fun `adding a series that another device once removed`() {
        val (phone, _, file) = pair(manga(), manga("b"))
        phone.change { copy(favorite = false) }
        val after = phone.sync(file, 20)
        val third = device(manga(addedAt = 25))
        phone.sync(third.sync(after, 26), 27)
        assertTrue(third.manga().favorite)
        assertTrue(phone.manga().favorite)
    }

    @Test
    fun `a lost library isn't taken for one that was cleaned up`() {
        val all = (1..20).map { manga("m$it") }.toTypedArray()
        val (phone, tablet, file) = pair(*all)
        phone.library = Backup(emptyList())
        tablet.sync(phone.sync(file, 20), 21)
        assertEquals(20, tablet.library.backupManga.count { it.favorite })
        assertEquals(20, phone.library.backupManga.count { it.favorite })
    }

    @Test
    fun `nothing is lost when the file is overwritten with an outdated copy`() {
        val (phone, tablet, file) = pair(manga(), manga("b"))
        phone.chapter(1) { copy(read = true) }
        phone.library = phone.library.copy(backupManga = phone.library.backupManga + manga("new"))
        phone.sync(file, 20)
        // The tablet still had the old file at hand
        val outdated = tablet.sync(file, 21)
        phone.sync(outdated, 22)
        assertTrue(phone.manga().chapters[0].read)
        assertTrue(phone.manga("new").favorite)
    }

    @Test
    fun `categories are matched by name`() {
        val phone = device(
            manga().copy(categories = listOf(0)),
            categories = listOf(BackupCategory("Reading", 0), BackupCategory("Done", 1)),
        )
        val tablet = device(manga("b").copy(categories = listOf(0)), categories = listOf(BackupCategory("Done", 0)))
        val file = tablet.sync(phone.sync(null, 10), 11)
        phone.sync(file, 12)
        listOf(phone, tablet).forEach {
            assertEquals(setOf("Reading"), it.names("a"))
            assertEquals(setOf("Done"), it.names("b"))
            assertEquals(2, it.library.backupCategories.map { category -> category.order }.distinct().size)
        }
    }

    @Test
    fun `a deleted category doesn't come back`() {
        val phone = device(
            manga().copy(categories = listOf(0, 1)),
            categories = listOf(BackupCategory("Reading", 0), BackupCategory("Done", 1)),
        )
        val tablet = device()
        val file = tablet.sync(phone.sync(null, 10), 11)
        phone.library = phone.library.copy(backupCategories = listOf(BackupCategory("Done", 1)))
        phone.change { copy(categories = listOf(1)) }
        phone.sync(tablet.sync(phone.sync(file, 20), 21), 22)
        listOf(phone, tablet).forEach {
            assertEquals(listOf("Done"), it.library.backupCategories.map { category -> category.name })
            assertEquals(setOf("Done"), it.names())
        }
    }

    @Test
    fun `a device that joins later keeps all it has`() {
        val (phone, _, file) = pair(manga(chapters = listOf(chapter(1, read = true))), manga("b"))
        phone.change { copy(favorite = false, chapters = listOf(chapter(1))) }
        val after = phone.sync(file, 20)
        val third = device(manga(chapters = listOf(chapter(1, read = true)), addedAt = 5))
        phone.sync(third.sync(after, 30), 31)
        listOf(phone, third).forEach {
            assertTrue(it.manga().favorite)
            assertTrue(it.manga().chapters[0].read)
        }
    }

    @Test
    fun `chapters taken down by the source aren't brought back`() {
        val (phone, _, file) = pair(manga())
        val before = phone.last
        phone.change { copy(chapters = chapters.drop(1)) }
        val merged = SyncMerger.merge(phone.library, file, SyncMerger.marksOf(before, phone.library, file, 20))
        assertTrue(SyncMerger.changesFor(phone.library, merged, before).isEmpty())
        // Not even once that's what was last synced
        val remembered = SyncMerger.remember(phone.library, before, emptyList())
        assertTrue(SyncMerger.changesFor(phone.library, merged, remembered).isEmpty())
        // But new ones are
        assertEquals(1, SyncMerger.changesFor(phone.library, merged, null).size)
    }

    @Test
    fun `hidden scanlators can be shown again`() {
        val (phone, tablet, file) = pair(manga().copy(excludedScanlators = listOf("x")))
        phone.change { copy(excludedScanlators = emptyList()) }
        phone.sync(tablet.sync(phone.sync(file, 20), 21), 22)
        assertEquals(emptyList<String>(), phone.manga().excludedScanlators)
        assertEquals(emptyList<String>(), tablet.manga().excludedScanlators)
    }

    @Test
    fun `the last change to categories and notes is kept`() {
        val categories = listOf(BackupCategory("Reading", 0), BackupCategory("Done", 1))
        val phone = device(manga().copy(categories = listOf(0), notes = "first"), categories = categories)
        val tablet = device()
        val file = tablet.sync(phone.sync(null, 10), 11)
        phone.change { copy(categories = listOf(1)) }
        val after = tablet.sync(phone.sync(file, 20), 21)
        assertEquals(setOf("Done"), tablet.names())
        tablet.change { copy(notes = "", categories = emptyList()) }
        phone.sync(tablet.sync(after, 30), 31)
        assertEquals("", phone.manga().notes)
        assertEquals(emptySet<String>(), phone.names())
    }

    @Test
    fun `trackers keep the furthest progress`() {
        val (phone, tablet, file) = pair(manga().copy(tracking = listOf(BackupTracking(1, 1, lastChapterRead = 3f))))
        tablet.change { copy(tracking = listOf(BackupTracking(1, 1, lastChapterRead = 8f), BackupTracking(2, 1))) }
        phone.sync(tablet.sync(file, 20), 21)
        assertEquals(listOf(8f, 0f), phone.manga().tracking.map { it.lastChapterRead })
    }

    @Test
    fun `what was taken out of the history doesn't come back, until it's read again`() {
        val entries = listOf(BackupHistory("c1", 100, 50), BackupHistory("c2", 200, 60), BackupHistory("c3", 300, 70))
        val (phone, tablet, file) = pair(manga().copy(history = entries))
        // One of them, which keeps its time, and one of those erased with everything else
        phone.change { copy(history = listOf(BackupHistory("c1", 0, 50), entries[2])) }
        // Meanwhile, the other device goes on
        tablet.change { copy(history = listOf(entries[0], BackupHistory("c2", 400, 90), entries[2])) }
        val after = tablet.sync(phone.sync(file, 500), 501)
        phone.sync(after, 502)
        val expected = setOf(BackupHistory("c1", 0, 50), BackupHistory("c2", 400, 90), entries[2])
        assertEquals(expected, phone.manga().history.toSet())
        assertEquals(expected, tablet.manga().history.toSet())

        tablet.change { copy(history = emptyList()) }
        phone.sync(tablet.sync(after, 600), 601)
        assertEquals(emptyList<BackupHistory>(), phone.manga().history.filter { it.lastRead > 0 })
        phone.change { copy(history = listOf(BackupHistory("c3", 700, 5))) }
        tablet.sync(phone.sync(after, 701), 702)
        assertTrue(BackupHistory("c3", 700, 5) in tablet.manga().history)
    }

    @Test
    fun `history isn't taken for erased when the source takes the chapter down`() {
        val (phone, tablet, file) = pair(manga().copy(history = listOf(BackupHistory("c1", 100, 50))))
        phone.change { copy(chapters = chapters.drop(1), history = emptyList()) }
        tablet.sync(phone.sync(file, 20), 21)
        assertEquals(1, tablet.manga().history.size)
    }

    @Test
    fun `a tracker that was unlinked stays so, until it's linked again`() {
        val trackers = listOf(BackupTracking(1, 1, lastChapterRead = 3f), BackupTracking(2, 1))
        val (phone, tablet, file) = pair(manga().copy(tracking = trackers))
        phone.change { copy(tracking = trackers.drop(1)) }
        val after = tablet.sync(phone.sync(file, 20), 21)
        phone.sync(after, 22)
        assertEquals(listOf(2), tablet.manga().tracking.map { it.syncId })
        assertEquals(listOf(2), phone.manga().tracking.map { it.syncId })

        tablet.change { copy(tracking = tracking + trackers[0]) }
        phone.sync(tablet.sync(after, 30), 31)
        assertEquals(setOf(1, 2), phone.manga().tracking.map { it.syncId }.toSet())
    }

    @Test
    fun `the file goes through the backup format unchanged`() {
        val (phone, _, file) = pair(manga(), manga("b"))
        phone.change { copy(favorite = false) }
        val merged = phone.sync(file, 20)
        val decoded = ProtoBuf.decodeFromByteArray(Backup.serializer(), ProtoBuf.encodeToByteArray(Backup.serializer(), merged))
        assertEquals(merged.backupManga, decoded.backupManga)
        assertEquals(merged.syncMarks, decoded.syncMarks)
        assertEquals(1, decoded.syncMarks.size)
        assertEquals(SyncMerger.VERSION, decoded.syncVersion)
    }
}
