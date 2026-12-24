package yokai.domain.manga

import eu.kanade.tachiyomi.data.database.models.create
import eu.kanade.tachiyomi.domain.manga.models.Manga
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import yokai.domain.manga.interactor.GetManga

class GetMangaTest {

    private val repository = mockk<MangaRepository>()
    private val getManga = GetManga(repository)

    @Test
    fun `titles come in the order they were asked for, without the missing ones`() = runTest {
        val ids = listOf(3L, 9L, 1L)
        val found = listOf(title(1), title(3))
        coEvery { repository.getMangaByIds(ids) } returns found
        every { repository.getMangaByIdsAsFlow(ids) } returns flowOf(found)

        assertEquals(listOf(3L, 1L), getManga.awaitByIds(ids).map { it.id })
        assertEquals(listOf(3L, 1L), getManga.subscribeByIds(ids).first().map { it.id })
    }

    private fun title(id: Long) = Manga.create("/$id", "Title $id").apply { this.id = id }
}
