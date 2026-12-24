package eu.kanade.tachiyomi.util.manga

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class CoverFingerprintTest {

    @Test
    fun `the same cover in another size and brightness is still the same`() {
        val original = fingerprintOf(seed = 1, width = 300, height = 430)

        assertTrue(original.differenceFrom(fingerprintOf(seed = 1, width = 90, height = 130)) <= SAME)
        assertTrue(original.differenceFrom(fingerprintOf(seed = 1, width = 300, height = 430, light = 40)) <= SAME)
    }

    @Test
    fun `the logo of a group doesn't make it another cover`() {
        val original = fingerprintOf(seed = 1, width = 300, height = 430)
        val withLogo = CoverFingerprint.of(
            pixelsOf(seed = 1, width = 300, height = 430).also { pixels ->
                for (y in 0 until 40) for (x in 230 until 300) pixels[y * 300 + x] = WHITE
            },
            300,
            430,
        )!!

        assertTrue(original.differenceFrom(withLogo) <= SAME)
    }

    @Test
    fun `different covers are far from each other`() {
        val covers = (1..20).map { fingerprintOf(seed = it, width = 180, height = 260) }

        covers.forEachIndexed { i, cover ->
            covers.drop(i + 1).forEach { other -> assertTrue(cover.differenceFrom(other) > SAME) }
        }
    }

    @Test
    fun `an image without anything on it can't be told apart`() {
        assertNull(CoverFingerprint.of(IntArray(100 * 150) { WHITE }, 100, 150))
        assertNull(CoverFingerprint.of(IntArray(8 * 8) { it * 1000 }, 8, 8))
    }

    @Test
    fun `the smallest image that is accepted has one pixel for each part`() {
        val fingerprint = CoverFingerprint.of(pixelsOf(seed = 1, width = 9, height = 9), 9, 9)

        assertNotNull(fingerprint)
        assertEquals(0, fingerprint!!.differenceFrom(fingerprint))
    }

    private fun fingerprintOf(seed: Int, width: Int, height: Int, light: Int = 0) =
        CoverFingerprint.of(pixelsOf(seed, width, height, light), width, height)!!

    /** Blocks of 6 by 8 in shades that depend on [seed], blended into each other */
    private fun pixelsOf(seed: Int, width: Int, height: Int, light: Int = 0): IntArray {
        val random = Random(seed)
        val shades = Array(9) { IntArray(7) { random.nextInt(10, 210) } }
        return IntArray(width * height) { i ->
            val x = (i % width).toDouble() / width * 6
            val y = (i / width).toDouble() / height * 8
            val top = blend(shades[y.toInt()][x.toInt()], shades[y.toInt()][x.toInt() + 1], x % 1)
            val bottom = blend(shades[y.toInt() + 1][x.toInt()], shades[y.toInt() + 1][x.toInt() + 1], x % 1)
            val shade = (top + (bottom - top) * (y % 1)).toInt() + light
            0xFF shl 24 or (shade shl 16) or (shade shl 8) or shade
        }
    }

    private fun blend(from: Int, to: Int, amount: Double) = from + (to - from) * amount

    private companion object {
        const val SAME = CoverFingerprint.MAX_DIFFERENCE
        const val WHITE = -1
    }
}
