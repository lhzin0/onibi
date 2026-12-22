package yokai.domain.manga

import eu.kanade.tachiyomi.data.backup.models.BackupManga
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import yokai.domain.manga.interactor.GetMangaNotes
import yokai.domain.manga.interactor.SetMangaNotes

class MangaNotesTest {

    private val saved = mutableMapOf<Long, String>()
    private val repository = object : MangaNotesRepository {
        override suspend fun getByMangaId(mangaId: Long) = saved[mangaId]
        override suspend fun upsert(mangaId: Long, notes: String) {
            saved[mangaId] = notes
        }

        override suspend fun delete(mangaId: Long) {
            saved.remove(mangaId)
        }
    }
    private val getMangaNotes = GetMangaNotes(repository)
    private val setMangaNotes = SetMangaNotes(repository)

    @Test
    fun `Notes are trimmed and blank ones removed`() = runTest {
        assertEquals("", getMangaNotes.await(1))
        assertEquals("a\nb", setMangaNotes.await(1, "  a\nb \n"))
        assertEquals("a\nb", getMangaNotes.await(1))
        assertEquals("", setMangaNotes.await(1, " \n"))
        assertEquals(emptyMap<Long, String>(), saved)
    }

    @Test
    fun `Restoring or migrating never replaces what's written`() = runTest {
        setMangaNotes.awaitIfEmpty(1, "")
        assertEquals(emptyMap<Long, String>(), saved)
        setMangaNotes.awaitIfEmpty(1, "from backup")
        setMangaNotes.awaitIfEmpty(1, "another")
        assertEquals("from backup", getMangaNotes.await(1))
    }

    @Test
    fun `Backups keep the notes`() {
        val manga = BackupManga(source = 1, url = "/a", notes = "stopped at the tournament")
        assertEquals(manga, ProtoBuf.decodeFromByteArray<BackupManga>(ProtoBuf.encodeToByteArray(manga)))
        val old = BackupManga(source = 1, url = "/a")
        assertEquals("", ProtoBuf.decodeFromByteArray<BackupManga>(ProtoBuf.encodeToByteArray(old)).notes)
    }
}
