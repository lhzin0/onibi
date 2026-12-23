package eu.kanade.tachiyomi.data.library

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LibraryCheckTest {

    private fun result(total: Int, failed: Int, tried: Int = total, isOnline: Boolean = true) =
        LibraryCheck.resultOf(total, tried, failed, newChapters = 3, isOnline, time = 5L)

    @Test
    fun `Fails only when nothing could be checked`() {
        assertEquals(LibraryCheck.Failed(isOffline = false), result(total = 4, failed = 4))
        assertEquals(LibraryCheck.Failed(isOffline = true), result(total = 4, failed = 4, isOnline = false))
        assertEquals(LibraryCheck.Done(3, 5L), result(total = 4, failed = 3))
    }

    @Test
    fun `Series without their source don't count as checked`() {
        assertEquals(LibraryCheck.Failed(isOffline = false), result(total = 4, tried = 0, failed = 0))
        assertEquals(LibraryCheck.Done(3, 5L), result(total = 4, tried = 1, failed = 0))
    }

    @Test
    fun `A local series doesn't hide that there's no internet`() {
        assertEquals(LibraryCheck.Failed(isOffline = true), result(total = 4, failed = 3, isOnline = false))
        assertEquals(LibraryCheck.Done(3, 5L), result(total = 4, tried = 1, failed = 0, isOnline = false))
    }

    @Test
    fun `A library with nothing to check isn't an error`() {
        assertEquals(LibraryCheck.Done(3, 5L), result(total = 0, failed = 0, isOnline = false))
    }
}
