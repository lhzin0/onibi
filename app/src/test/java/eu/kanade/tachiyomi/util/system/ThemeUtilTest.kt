package eu.kanade.tachiyomi.util.system

import android.graphics.Color
import eu.kanade.tachiyomi.ui.reader.settings.ReaderBackgroundColor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ThemeUtilTest {

    private fun textOver(background: ReaderBackgroundColor) = ThemeUtil.readerContentColor(background.prefValue, DEFAULT)

    @Test
    fun `text can be read over the background of the reader, whatever the theme of the app is`() {
        assertEquals(Color.BLACK, textOver(ReaderBackgroundColor.WHITE))
        assertEquals(Color.WHITE, textOver(ReaderBackgroundColor.GRAY))
        assertEquals(Color.WHITE, textOver(ReaderBackgroundColor.BLACK))
    }

    @Test
    fun `text keeps the color of the theme when the background follows it`() {
        assertEquals(DEFAULT, textOver(ReaderBackgroundColor.SMART_PAGE))
        assertEquals(DEFAULT, textOver(ReaderBackgroundColor.SMART_THEME))
    }

    private companion object {
        const val DEFAULT = 0x12345678
    }
}
