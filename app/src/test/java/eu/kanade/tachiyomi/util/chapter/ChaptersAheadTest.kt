package eu.kanade.tachiyomi.util.chapter

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChaptersAheadTest {

    private fun ahead(nextId: Long, amount: Int, vararg read: Long) =
        (1L..8L).toList().chaptersAhead(nextId, amount, { it }, { it in read })

    @Test
    fun `Starts at the next chapter`() = assertEquals(listOf(3L, 4L, 5L), ahead(3, 3))

    @Test
    fun `Read chapters don't count`() = assertEquals(listOf(4L, 6L), ahead(3, 2, 3, 5))

    @Test
    fun `Stops at the last chapter`() = assertEquals(listOf(7L, 8L), ahead(7, 5))

    @Test
    fun `Nothing without the next chapter`() = assertEquals(emptyList<Long>(), ahead(20, 5))
}
