package yokai.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FlowExtensionsTest {

    @Test
    fun `the first value comes right away and only the last of a burst follows it`() = runTest {
        val values = flow {
            emit("first")
            delay(50)
            emit("skipped")
            delay(50)
            emit("last of the burst")
            delay(1000)
            emit("later")
            delay(1000)
        }

        val received = values.debounceAfterFirst(300).map { it to currentTime }.toList()

        assertEquals(listOf("first" to 0L, "last of the burst" to 400L, "later" to 1400L), received)
    }

    @Test
    fun `each collector gets its first value right away`() = runTest {
        val values = flow {
            emit(1)
            delay(1000)
        }.debounceAfterFirst(300)

        repeat(2) {
            val start = currentTime
            assertEquals(listOf(0L), values.map { currentTime - start }.toList())
        }
    }

    @Test
    fun `nothing is given more often than asked, and the last one always comes`() = runTest {
        val values = flow {
            repeat(10) {
                emit(it)
                delay(30)
            }
        }

        val received = values.atMostEvery(100).map { it to currentTime }.toList()

        assertEquals(listOf(0 to 0L, 3 to 100L, 6 to 200L, 9 to 300L), received)
    }

    @Test
    fun `nothing runs while there is nothing new`() = runTest {
        val job = launch { MutableStateFlow(1).atMostEvery(100).collect {} }

        advanceUntilIdle()

        assertEquals(100L, currentTime)
        job.cancel()
    }

    @Test
    fun `what comes while held is given once, with the last value, when it's let go`() = runTest {
        val isShown = MutableStateFlow(true)
        val values = flow {
            emit("shown")
            delay(100)
            isShown.value = false
            repeat(5) {
                emit("page $it")
                delay(100)
            }
            isShown.value = true
            delay(100)
            emit("shown again")
        }

        val received = values.holdUntil(isShown).map { it to currentTime }.toList()

        assertEquals(listOf("shown" to 0L, "page 4" to 600L, "shown again" to 700L), received)
    }
}
