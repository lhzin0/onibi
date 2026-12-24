package eu.kanade.tachiyomi.ui.reader.viewer.webtoon

import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PageHeightsTest {

    private val heights = PageHeights()
    private val page = ReaderPage(0)

    @Test
    fun `a page keeps the height it was last shown with`() {
        assertNull(heights.of(page, 1080))

        heights.remember(page, 1080, 4000)
        heights.remember(page, 1080, 5000)

        assertEquals(5000, heights.of(page, 1080))
        assertNull(heights.of(ReaderPage(0), 1080))
    }

    @Test
    fun `the height is for one width only`() {
        heights.remember(page, 1080, 4000)

        assertNull(heights.of(page, 2340))
    }

    @Test
    fun `a page without a size yet isn't kept`() {
        heights.remember(page, 1080, 0)

        assertNull(heights.of(page, 1080))
    }
}
