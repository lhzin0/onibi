package eu.kanade.tachiyomi.data.track

import eu.kanade.tachiyomi.data.track.model.TrackSearch
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TrackFinderTest {

    private val found = listOf(mockk<TrackSearch>())
    private val service = mockk<TrackService> {
        coEvery { search(any()) } returns emptyList()
        coEvery { searchByAuthor(any()) } returns emptyList()
    }
    private var mainTitles = emptyList<String>()
    private val finder = TrackFinder(service) { mainTitles }

    @Test
    fun `only the title is looked for when it is known`() = runTest {
        coEvery { service.search("Berserk") } returns found

        val result = finder.find("Berserk", emptyList(), listOf("Other"), listOf("Kentaro Miura"))

        assertEquals(found, result.entries)
        assertNull(result.clue)
        coVerify(exactly = 1) { service.search(any()) }
        coVerify(exactly = 0) { service.searchByAuthor(any()) }
    }

    @Test
    fun `other titles come before the author`() = runTest {
        coEvery { service.search("Reality Quest") } returns found

        val result = finder.find("Missões na Vida Real", emptyList(), listOf("Reality Quest"), listOf("Juwoon Lee"))

        assertEquals("Reality Quest", result.clue)
        coVerify(exactly = 0) { service.searchByAuthor(any()) }
    }

    @Test
    fun `the name in another tracker comes before the title`() = runTest {
        coEvery { service.search(any()) } returns found

        val result = finder.find("Missões na Vida Real", listOf("Hyeonsil Quest"), emptyList(), emptyList())

        assertEquals("Hyeonsil Quest", result.clue)
        coVerify(exactly = 1) { service.search(any()) }
    }

    @Test
    fun `the original title comes before the author`() = runTest {
        mainTitles = listOf("Mugen no Juunin")
        coEvery { service.search("Mugen no Juunin") } returns found

        val result = finder.find("A Lâmina do Imortal", emptyList(), emptyList(), listOf("Hiroaki Samura"))

        assertEquals("Mugen no Juunin", result.clue)
        coVerify(exactly = 0) { service.searchByAuthor(any()) }
    }

    @Test
    fun `a title is the same without its note or its other name`() {
        assertTrue(TrackFinder.isSameTitle("O começo depois do fim", "O Começo Depois do Fim"))
        assertTrue(TrackFinder.isSameTitle("Blade - A Lâmina do Imortal (Brazilian Portuguese)", "A Lâmina do Imortal"))
        assertFalse(TrackFinder.isSameTitle("Ataque dos Titãs - Sem Arrependimentos", "Ataque dos Titãs"))
        assertFalse(TrackFinder.isSameTitle("A Lâmina da Tormenta", "A Lâmina do Imortal"))
        assertFalse(TrackFinder.isSameTitle("", ""))
    }

    @Test
    fun `an author is found in the other spelling and told as credited`() = runTest {
        coEvery { service.searchByAuthor("Joowoon Lee") } returns found

        val result = finder.find("Missões na Vida Real", emptyList(), emptyList(), listOf("Juwoon Lee", "Taesung"))

        assertEquals(found, result.entries)
        assertEquals("Juwoon Lee", result.clue)
    }

    @Test
    fun `nothing is found when there is no clue`() = runTest {
        val result = finder.find("Missões na Vida Real", emptyList(), emptyList(), emptyList())

        assertTrue(result.entries.isEmpty())
        assertNull(result.clue)
    }

    @Test
    fun `titles are read from the description`() {
        assertEquals(
            listOf("Reality Quest", "현실퀘스트"),
            TrackFinder.titlesIn("Um rapaz acorda dentro do jogo.\n\nNomes alternativos: Reality Quest; 현실퀘스트"),
        )
        assertEquals(
            listOf("Blade, of the Immortal", "Mugen"),
            TrackFinder.titlesIn("**Alternative Titles**: Blade, of the Immortal / Mugen\nMore about it"),
        )
        assertEquals(listOf("One", "Two"), TrackFinder.titlesIn("Títulos alternativos: One, Two"))
        assertTrue(TrackFinder.titlesIn("O nome dele: ninguém sabe").isEmpty())
        assertTrue(TrackFinder.titlesIn(null).isEmpty())
    }

    @Test
    fun `people are split and not repeated`() {
        assertEquals(listOf("Juwoon Lee", "Taesung"), TrackFinder.peopleIn("Juwoon Lee, Taesung", "taesung", null, ""))
    }

    @Test
    fun `names match in any order and romanization`() {
        assertTrue(TrackFinder.isSamePerson("Samura Hiroaki", "Hiroaki Samura"))
        assertTrue(TrackFinder.isSamePerson("Juwoon Lee", "Joowoon Lee"))
        assertTrue(TrackFinder.isSamePerson("Ju-Un Lee", "Juun Lee"))
        assertFalse(TrackFinder.isSamePerson("UMI", "Umi Ayase"))
        assertFalse(TrackFinder.isSamePerson("Kentaro Miura", "Kentaro Yabuki"))
        assertFalse(TrackFinder.isSamePerson("", ""))
    }
}
