package eu.kanade.tachiyomi.ui.library

import coil3.decode.DecodeUtils
import coil3.size.Scale
import eu.kanade.tachiyomi.widget.CoverImageView
import kotlinx.coroutines.Job
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LibraryCoverPreloaderTest {

    @Test
    fun `the next screen is loaded from the closest cover to the furthest`() {
        assertEquals((22..33).toList(), positionsAhead(10, 21, 100, isGoingUp = false).toList())
        assertEquals((9 downTo 0).toList(), positionsAhead(10, 21, 100, isGoingUp = true).toList())
    }

    @Test
    fun `there is nothing past the ends of the list`() {
        assertEquals(listOf(22, 23), positionsAhead(10, 21, 24, isGoingUp = false).toList())
        assertTrue(positionsAhead(10, 21, 22, isGoingUp = false).isEmpty())
        assertTrue(positionsAhead(0, 11, 100, isGoingUp = true).isEmpty())
    }

    @Test
    fun `each cover is loaded once and dropped when it's no longer ahead`() {
        val asked = mutableListOf<Int>()
        val jobs = HashMap<Int, Job>()
        val loads = LoadsAhead<Int>()
        val load = { item: Int ->
            asked += item
            Job().also { jobs[item] = it }
        }

        loads.keep(listOf(1, 2, 3), load)
        loads.keep(listOf(2, 3, 4), load)
        assertEquals(listOf(1, 2, 3, 4), asked)
        assertTrue(jobs.getValue(1).isCancelled)
        assertFalse(jobs.getValue(2).isCancelled)

        loads.keep(emptyList(), load)
        assertTrue(jobs.values.all { it.isCancelled })
        loads.keep(listOf(1), load)
        assertEquals(listOf(1, 2, 3, 4, 1), asked)
    }

    @Test
    fun `a cover in memory is taken no matter how tall the previous title was`() {
        // Above 1 it would have to be made larger, so it's read from the disk again
        fun growth(height: Int) = DecodeUtils.computeSizeMultiplier(324, 460, 324, height, Scale.FILL)

        assertTrue(growth(height = 620) > 1.0)
        assertEquals(1.0, growth(height = 168))
    }

    @Test
    fun `only an image that gives the size to its view lays the screen out again`() {
        val wrapContent = -2
        val matchParent = -1
        assertTrue(CoverImageView.hasOwnSize(matchParent, 0, adjustsToImage = false))
        assertTrue(CoverImageView.hasOwnSize(120, 120, adjustsToImage = true))
        assertFalse(CoverImageView.hasOwnSize(matchParent, wrapContent, adjustsToImage = false))
        assertFalse(CoverImageView.hasOwnSize(matchParent, 0, adjustsToImage = true))
    }
}
