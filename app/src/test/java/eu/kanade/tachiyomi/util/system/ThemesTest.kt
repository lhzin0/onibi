package eu.kanade.tachiyomi.util.system

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ThemesTest {

    @Test
    fun `monet has no tinted controls overlay because it uses dynamic colors`() {
        assertNull(Themes.MONET.tintedControlsOverlay())
    }

    @Test
    fun `theme of a chosen color has none either because its controls are tinted already`() {
        assertNull(Themes.CUSTOM.tintedControlsOverlay())
    }

    @Test
    fun `every other theme has a tinted controls overlay`() {
        Themes.entries.filterNot { it.isDynamic }.forEach {
            assertNotNull(it.tintedControlsOverlay(), "${it.name} is missing an overlay")
        }
    }

    @Test
    fun `every theme with its own palette gets its own overlay`() {
        val own = Themes.entries.filterNot { it.isDynamic }
        val overlays = own.map { it.tintedControlsOverlay() }

        assertEquals(own.size, overlays.toSet().size)
    }
}
