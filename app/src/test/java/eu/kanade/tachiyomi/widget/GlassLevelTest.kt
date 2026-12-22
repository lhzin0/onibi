package eu.kanade.tachiyomi.widget

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GlassLevelTest {

    @Test
    fun `Saved values lead back to their level`() {
        GlassLevel.entries.forEach { assertEquals(it, GlassLevel.fromPreference(it.prefValue)) }
    }

    @Test
    fun `Unknown values fall back to the default`() {
        assertEquals(GlassLevel.DEFAULT, GlassLevel.fromPreference(-1))
        assertEquals(GlassLevel.DEFAULT, GlassLevel.fromPreference(99))
    }

    @Test
    fun `Each level shows more than the one before it`() {
        GlassLevel.entries.zipWithNext { a, b ->
            assertTrue(a.darkTint > b.darkTint)
            assertTrue(a.lightTint > b.lightTint)
        }
        assertEquals(255, GlassLevel.OFF.darkTint)
        assertEquals(255, GlassLevel.OFF.lightTint)
    }
}
