package eu.kanade.tachiyomi.data.backup

import android.net.Uri
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.KSerializer
import kotlinx.serialization.protobuf.ProtoBuf
import okio.Buffer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BackupSummaryTest {

    private fun summaryOf(backup: Backup): BackupSummary {
        val bytes = ProtoBuf.encodeToByteArray(Backup.serializer(), backup)
        val decoder = mockk<BackupDecoder> {
            every { decodeMetadata(any(), any<KSerializer<BackupSummary.Entry>>(), any()) } answers {
                val reader = BackupReader(Buffer().write(bytes), ProtoBuf)
                var count = 0
                while (reader.nextEntry()) {
                    thirdArg<(BackupSummary.Entry) -> Unit>()(reader.readEntry(BackupSummary.Entry.serializer()))
                    count++
                }
                BackupDecoder.Metadata(count, reader.readMetadata())
            }
        }
        return BackupSummary.of(decoder, mockk<Uri>())
    }

    private val backup = Backup(
        backupManga = listOf(
            BackupManga(source = 1L, url = "/1", title = "In the library", tracking = listOf(BackupTracking(syncId = 2, libraryId = 1L))),
            BackupManga(source = 1L, url = "/2", title = "Only read", favorite = false),
            BackupManga(source = 2L, url = "/3", title = "Only read too", favorite = false),
        ),
        backupSourcePreferences = listOf("source_1", "source_2", "source_3", "other").map { BackupSourcePreferences(it, emptyList()) },
    )

    @Test
    fun `entries out of the library are extra`() {
        val summary = summaryOf(backup)

        assertEquals(2, summary.extraEntries)
        assertEquals(mapOf(1L to 2, 2L to 1), summary.entriesBySource)
        assertEquals(setOf(1L), summary.librarySources)
        assertEquals(setOf(2L), summary.trackerIds)
    }

    @Test
    fun `settings of sources in use or installed are kept`() {
        val summary = summaryOf(backup)

        assertEquals(setOf("source_2", "source_3"), summary.extraSourcePreferences { false })
        assertEquals(setOf("source_2"), summary.extraSourcePreferences { it == 3L })
    }

    @Test
    fun `there is nothing extra in a library of its own`() {
        val summary = summaryOf(Backup(backupManga = backup.backupManga.take(1)))

        assertEquals(0, summary.extraEntries)
        assertTrue(summary.extraSourcePreferences { false }.isEmpty())
    }
}
