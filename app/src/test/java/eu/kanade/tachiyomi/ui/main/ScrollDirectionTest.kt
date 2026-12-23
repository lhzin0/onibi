package eu.kanade.tachiyomi.ui.main

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ScrollDirectionTest {

    private fun results(vararg dy: Int) = ScrollDirection(10).let { direction -> dy.map(direction::add) }

    @Test
    fun `Counts only after the whole distance`() {
        assertEquals(listOf(0, 0, 1, 1), results(4, 4, 4, 4))
        assertEquals(listOf(-1), results(-300))
    }

    @Test
    fun `Turning starts over`() {
        assertEquals(listOf(0, 0, 0, 0), results(6, -6, 6, -6))
        assertEquals(listOf(1, 0, -1), results(300, -5, -5))
    }

    @Test
    fun `Frames without movement keep the direction`() {
        assertEquals(listOf(0, 0, 1), results(5, 0, 5))
    }
}
