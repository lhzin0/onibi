package eu.kanade.tachiyomi.util.system

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ImageUtilTest {

    @Test
    fun `the page is made smaller for as long as it keeps the size asked for`() {
        assertEquals(1, ImageUtil.sampleSizeFor(700, 400))
        assertEquals(2, ImageUtil.sampleSizeFor(800, 400))
        assertEquals(4, ImageUtil.sampleSizeFor(1600, 400))
        assertEquals(4, ImageUtil.sampleSizeFor(3199, 400))
    }

    @Test
    fun `a page of unknown size is left as it is`() {
        assertEquals(1, ImageUtil.sampleSizeFor(-1, 400))
    }
}
