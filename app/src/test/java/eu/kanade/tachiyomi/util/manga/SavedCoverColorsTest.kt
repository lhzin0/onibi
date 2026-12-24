package eu.kanade.tachiyomi.util.manga

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SavedCoverColorsTest {

    @Test
    fun `colors are read back as they were saved`() {
        val colors = SavedCoverColors(12L, -16777216, -1, CoverSeed(-65536, 1_766_500_000_000L))
        assertEquals("12|-16777216|-1|-65536|1766500000000", colors.toString())
        assertEquals(colors, SavedCoverColors.parse(colors.toString()))
    }

    @Test
    fun `colors without a seed are kept`() {
        val colors = SavedCoverColors(12L, -16777216, -1, null)
        assertEquals("12|-16777216|-1", colors.toString())
        assertEquals(colors, SavedCoverColors.parse("12|-16777216|-1"))
        // A seed is of no use without knowing which file it came from
        assertEquals(colors, SavedCoverColors.parse("12|-16777216|-1|-65536"))
    }

    @Test
    fun `broken entries are left out`() {
        assertNull(SavedCoverColors.parse(""))
        assertNull(SavedCoverColors.parse("12"))
        assertNull(SavedCoverColors.parse("a|1|2"))
        assertEquals(SavedCoverColors(12L, 5, 0, null), SavedCoverColors.parse("12|5"))
    }
}
