package eu.kanade.tachiyomi.util.manga

import eu.kanade.tachiyomi.data.database.models.MangaImpl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TitleNamesTest {

    @Test
    fun `names in a list below the label are found, and what comes after it isn't`() {
        val description = "A boy wakes up.\n\n**Alternative Titles:**\n- Magic Academy's Genius Summoner\n" +
            "- 마법학교 천재 소환사\n\nRead it now."

        assertEquals(listOf("Magic Academy's Genius Summoner", "마법학교 천재 소환사"), alternativeNames(description))
    }

    @Test
    fun `names on the same line as the label end with it`() {
        assertEquals(
            listOf("O Invocador Genial", "The Genius Summoner"),
            alternativeNames("Nomes alternativos: O Invocador Genial, The Genius Summoner\nUm garoto acorda."),
        )
        assertEquals(listOf("One, Two", "Three"), alternativeNames("Alt titles: One, Two; Three"))
        assertEquals(listOf("Fate/Zero", "Fate Zero"), alternativeNames("Títulos alternativos: Fate/Zero / Fate Zero"))
        assertEquals(listOf("One", "Two"), alternativeNames("Synonyms\r\nOne\r\nTwo\r\n\r\nThree"))
    }

    @Test
    fun `a description that only talks about names has none`() {
        assertTrue(alternativeNames("He has other names for it: bread and butter.\nNobody knows the title.").isEmpty())
        assertTrue(alternativeNames("Other names were given to him: none stayed").isEmpty())
        assertTrue(alternativeNames(null).isEmpty())
        assertTrue(alternativeNames(" ").isEmpty())
    }

    @Test
    fun `accents, capitals and punctuation don't tell names apart`() {
        assertEquals("A Ascensão: Édipo!".toComparableName(), "a ascensao edipo".toComparableName())
        assertNotEquals("Solo Leveling".toComparableName(), "Solo Leveling 2".toComparableName())
    }

    @Test
    fun `only a few names that other sources may use are searched for`() {
        val manga = MangaImpl().apply {
            title = "O Invocador Genial"
            description = "Alternative names: 천재 소환사; o invocador genial; Genius; The Genius Summoner; " +
                "Magic Academy's Genius; The Summoner of the Academy"
        }

        assertEquals(listOf("The Genius Summoner", "Magic Academy's Genius"), manga.otherNames())
    }

    @Test
    fun `a name of a few letters tells nothing`() {
        assertNull("- X.".toComparableName())
        assertNull("???".toComparableName())
    }
}
