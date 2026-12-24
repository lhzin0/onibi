package eu.kanade.tachiyomi.util.manga

import eu.kanade.tachiyomi.data.database.models.MangaImpl
import eu.kanade.tachiyomi.domain.manga.models.Manga
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import yokai.domain.manga.interactor.GetManga

class LibraryMatcherTest {

    private val getManga = mockk<GetManga>()
    private val fingerprints = mockk<CoverFingerprints>()
    private val matcher = LibraryMatcher(getManga, fingerprints)

    @BeforeEach
    fun setup() {
        coEvery { getManga.awaitDuplicateFavorite(any(), any()) } returns null
        coEvery { fingerprints.of(any()) } returns null
        every { fingerprints.ofLibrary(any()) } returns null
    }

    @Test
    fun `the same name in another source is enough, without looking at any cover`() = runTest {
        val library = manga(id = 1, title = "Same")
        coEvery { getManga.awaitDuplicateFavorite("Same", OTHER_SOURCE) } returns library

        assertEquals(LibraryMatch(library, true), matcher.find(new("Same")))
        coVerify(exactly = 0) { getManga.awaitFavorites() }
    }

    @Test
    fun `accents don't make it another name`() = runTest {
        val library = manga(id = 1, title = "A ASCENSÃO")
        coEvery { getManga.awaitFavorites() } returns listOf(library)

        assertEquals(LibraryMatch(library, true), matcher.find(new("A Ascensao")))
    }

    @Test
    fun `a translated title is found by the other names of the one in the library`() = runTest {
        val library = manga(id = 1, title = "The Genius Summoner")
        library.description = "Alternative names: O Invocador Genial, 천재 소환사"
        coEvery { getManga.awaitFavorites() } returns listOf(manga(id = 2, title = "Another"), library)

        assertEquals(LibraryMatch(library, false), matcher.find(new("O invocador genial")))
        coVerify(exactly = 0) { fingerprints.of(any()) }
    }

    @Test
    fun `a translated title is found by its cover, and the closest one wins`() = runTest {
        val close = manga(id = 1, title = "The Genius Summoner")
        val closer = manga(id = 2, title = "Genius Summoner")
        coEvery { getManga.awaitFavorites() } returns listOf(close, closer, manga(id = 3, title = "Another"))
        coEvery { fingerprints.of(any()) } returns CoverFingerprint(0, 0)
        every { fingerprints.ofLibrary(any()) } answers {
            when (firstArg<Manga>().id) {
                1L -> CoverFingerprint(0b11111, 0)
                2L -> CoverFingerprint(0b1, 0b1)
                else -> CoverFingerprint(-1, 0)
            }
        }

        assertEquals(LibraryMatch(closer, false), matcher.find(new("O Invocador Genial")))
    }

    @Test
    fun `a cover that many titles have is the one for those without any`() = runTest {
        coEvery { getManga.awaitFavorites() } returns (1L..4L).map { manga(id = it, title = "Title $it") }
        coEvery { fingerprints.of(any()) } returns CoverFingerprint(5, 5)
        every { fingerprints.ofLibrary(any()) } returns CoverFingerprint(5, 5)

        assertNull(matcher.find(new("New title")))
    }

    @Test
    fun `a source can have two of the same name, and a title isn't a repeat of itself`() = runTest {
        coEvery { getManga.awaitFavorites() } returns listOf(
            manga(id = 1, title = "In color", source = OTHER_SOURCE),
            manga(id = NEW_ID, title = "In color"),
        )

        assertNull(matcher.find(new("In color")))
    }

    private fun new(title: String) = manga(NEW_ID, title, OTHER_SOURCE)

    private fun manga(id: Long, title: String, source: Long = SOURCE): Manga = MangaImpl().apply {
        this.id = id
        this.source = source
        this.url = "/$id"
        this.title = title
    }

    private companion object {
        const val SOURCE = 1L
        const val OTHER_SOURCE = 2L
        const val NEW_ID = 99L
    }
}
