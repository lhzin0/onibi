package yokai.domain.manga

import eu.kanade.tachiyomi.data.database.models.create
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.model.SManga
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import yokai.domain.manga.interactor.NetworkToLocalManga
import yokai.domain.manga.models.MangaUpdate

class NetworkToLocalMangaTest {

    private val repository = mockk<MangaRepository>()
    private val networkToLocalManga = NetworkToLocalManga(repository)

    @Test
    fun `new titles are added in one go, and the page keeps its order`() = runTest {
        known(local(id = 7, url = "/b", title = "Old name"))
        coEvery { repository.insertAll(any()) } returns listOf(10L, 11L)

        val page = networkToLocalManga.await(
            listOf(network("/a", "A"), network("/b", "B"), network("/c", "C"), network("/a", "A")),
            SOURCE,
        )

        assertEquals(listOf(10L, 7L, 11L, 10L), page.map { it.id })
        assertEquals(listOf("A", "B", "C", "A"), page.map { it.title })
        assertTrue(page.all { it.source == SOURCE })
        coVerify(exactly = 1) { repository.getMangaByUrlsAndSource(listOf("/a", "/b", "/c"), SOURCE) }
        coVerify(exactly = 1) { repository.insertAll(match { new -> new.map { it.url } == listOf("/a", "/c") }) }
    }

    @Test
    fun `nothing is written when every title is known`() = runTest {
        known(local(id = 7, url = "/a", title = "A"))

        assertEquals(listOf(7L), networkToLocalManga.await(listOf(network("/a", "A")), SOURCE).map { it.id })
        coVerify(exactly = 0) { repository.insertAll(any()) }
        coVerify(exactly = 0) { repository.updateAll(any()) }
    }

    @Test
    fun `a title saved without a name gets the one of the source`() = runTest {
        known(local(id = 7, url = "/a", title = ""))
        coEvery { repository.updateAll(any()) } returns true

        assertEquals("A", networkToLocalManga.await(listOf(network("/a", "A")), SOURCE).single().title)
        coVerify(exactly = 1) { repository.updateAll(listOf(MangaUpdate(id = 7, title = "A"))) }
    }

    @Test
    fun `what the source left incomplete doesn't take the page along`() = runTest {
        known(local(id = 7, url = "/known", title = "Known"))
        coEvery { repository.insertAll(any()) } returns listOf(10L)

        val page = networkToLocalManga.await(
            listOf(
                SManga.create().apply { url = "/nameless" },
                SManga.create().apply { title = "No address" },
                SManga.create().apply { url = "/known" },
                network("/a", "A"),
            ),
            SOURCE,
        )

        assertEquals(listOf("Known", "A"), page.map { it.title })
    }

    @Test
    fun `the first one is used when the database has a title twice`() = runTest {
        known(local(id = 3, url = "/a", title = "A"), local(id = 9, url = "/a", title = "A"))

        assertEquals(listOf(3L), networkToLocalManga.await(listOf(network("/a", "A")), SOURCE).map { it.id })
    }

    private fun known(vararg mangas: Manga) {
        coEvery { repository.getMangaByUrlsAndSource(any(), SOURCE) } returns mangas.toList()
    }

    private fun local(id: Long, url: String, title: String) =
        Manga.create(url, title, SOURCE).apply { this.id = id }

    private fun network(url: String, title: String) = SManga.create().apply {
        this.url = url
        this.title = title
    }

    private companion object {
        const val SOURCE = 5L
    }
}
