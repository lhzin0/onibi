package yokai.presentation.reader

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ChapterTransitionTest {

    @Test
    fun `the number is left out of the name`() {
        assertEquals("Low tide", nameWithoutNumber("Chapter 54 - Low tide", "54"))
        assertEquals("Sem margem", nameWithoutNumber("Capítulo 054: Sem margem", "54"))
        assertEquals("Low tide", nameWithoutNumber("Vol. 3 Ch.54.5 Low tide", "54.5"))
        assertEquals("Low tide", nameWithoutNumber("#54 Low tide", "54"))
    }

    @Test
    fun `a name that only has the number leaves nothing`() {
        assertNull(nameWithoutNumber("Capitulo3", "3"))
        assertNull(nameWithoutNumber("Vol.1 Chapter 3", "3"))
    }

    @Test
    fun `other names are kept`() {
        assertEquals("The 100 days", nameWithoutNumber("The 100 days", "54"))
        assertEquals("Chapter 541", nameWithoutNumber("Chapter 541", "54"))
        assertEquals("Chapter 54.5", nameWithoutNumber("Chapter 54.5", "54"))
    }
}
