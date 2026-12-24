package eu.kanade.tachiyomi.data.download.model

import eu.kanade.tachiyomi.source.model.Page
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DownloadTest {

    @Test
    fun `the progress starts at zero and follows the pages once they are known`() = runTest {
        val download = Download(mockk(), mockk(), mockk())
        val progress = mutableListOf<Int>()
        val job = launch { download.progressFlow.toList(progress) }
        advanceTimeBy(1_000)
        assertEquals(listOf(0), progress)

        val pages = List(2) { Page(it) }
        download.pages = pages
        pages[0].progress = 100
        advanceTimeBy(1_000)
        pages[1].progress = 100
        advanceTimeBy(1_000)

        assertEquals(listOf(0, 50, 100), progress)
        job.cancel()
    }

    @Test
    fun `nothing runs while a download waits for its turn`() = runTest {
        val download = Download(mockk(), mockk(), mockk())
        val job = launch { download.progressFlow.collect {} }

        advanceUntilIdle()

        assertTrue(currentTime < 1_000, "still busy after $currentTime ms")
        job.cancel()
    }
}
