package eu.kanade.tachiyomi.widget

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WindowBackdropTest {

    private fun blur(pixels: IntArray, width: Int, height: Int): IntArray {
        val rows = blurRows(pixels, width, height, 2)
        return blurRows(rows, height, width, 2)
    }

    @Test
    fun `a plain image stays the same, up to its edges`() {
        val plain = IntArray(9 * 4) { 0xFF336699.toInt() }
        assertArrayEquals(plain, blur(plain, 9, 4))
    }

    @Test
    fun `a dot spreads evenly around its own place`() {
        val image = IntArray(11 * 9) { 0xFF000000.toInt() }
        image[3 * 11 + 6] = 0xFFFFFFFF.toInt()
        val blurred = blur(image, 11, 9)
        val lit = blurred.indices.filter { blurred[it] and 0xFF > 0 }
        assertEquals((4..8).toSet(), lit.map { it % 11 }.toSet())
        assertEquals((1..5).toSet(), lit.map { it / 11 }.toSet())
        assertEquals(1, lit.map { blurred[it] }.toSet().size)
        assertTrue(blurred.all { it ushr 24 == 0xFF })
    }
}
