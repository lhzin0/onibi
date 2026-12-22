package eu.kanade.tachiyomi.appwidget

import eu.kanade.tachiyomi.appwidget.components.continueReadingRows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ContinueReadingTest {

    private fun item(page: Int, pageCount: Int) = ContinueReadingItem(1, 2, "", "", page, pageCount, null)

    @Test
    fun `Rows fit the height`() {
        assertEquals(1 to false, continueReadingRows(0f))
        assertEquals(1 to false, continueReadingRows(92f))
        assertEquals(1 to true, continueReadingRows(118f))
        assertEquals(2 to true, continueReadingRows(190f))
        // Larger texts take the room of a series
        assertEquals(1 to true, continueReadingRows(190f, fontScale = 1.5f))
        assertEquals(ContinueReadingWidget.MAX_ITEMS to true, continueReadingRows(2000f))
    }

    @Test
    fun `Progress is only known for started chapters`() {
        assertNull(item(0, 20).progress)
        assertNull(item(5, 0).progress)
        assertEquals(0.5f, item(9, 20).progress)
        assertEquals(1f, item(30, 20).progress)
    }
}
