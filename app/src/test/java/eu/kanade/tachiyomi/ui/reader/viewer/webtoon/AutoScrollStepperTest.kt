package eu.kanade.tachiyomi.ui.reader.viewer.webtoon

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AutoScrollStepperTest {

    /** @return the distance covered in [seconds], drawing [fps] frames in each */
    private fun distance(speed: Int, fps: Int, seconds: Int = 10, density: Float = 3f): Int {
        val stepper = AutoScrollStepper(density)
        return (0..fps * seconds).sumOf { stepper.step(1L + it * 1_000_000_000L / fps, speed) }
    }

    @Test
    fun `speed is the same at any refresh rate`() {
        val expected = 3 * 30 * 3 * 10
        listOf(24, 60, 90, 120).forEach { fps -> assertEquals(expected.toDouble(), distance(3, fps).toDouble(), 2.0) }
    }

    @Test
    fun `slowest speed still moves on a small screen`() {
        // Under a pixel per frame: only works by carrying over what's left
        assertEquals(300.0, distance(1, 120, density = 1f).toDouble(), 2.0)
    }

    @Test
    fun `each level is faster than the last, up to the limits`() {
        val distances = (AutoScrollStepper.MIN_SPEED..AutoScrollStepper.MAX_SPEED).map { distance(it, 60) }
        assertTrue(distances.zipWithNext().all { (slower, faster) -> faster > slower })
        assertEquals(distances.first(), distance(-5, 60))
        assertEquals(distances.last(), distance(99, 60))
    }

    @Test
    fun `doesn't jump after a pause or a hiccup`() {
        val stepper = AutoScrollStepper(3f)
        assertEquals(0, stepper.step(1L, 10))
        // 5 seconds without frames count as 50 ms
        assertEquals(45, stepper.step(5_000_000_001L, 10))
        stepper.reset()
        assertEquals(0, stepper.step(9_000_000_000L, 10))
    }
}
