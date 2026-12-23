package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.network.HttpException
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorKind
import java.net.SocketTimeoutException

class LibraryUpdateQueueTest {

    @Test
    fun `every entry is checked once, up to the limit at a time`() = runTest {
        val queue = ArrayDeque((1..9).toList())
        val checked = mutableListOf<Int>()
        var running = 0
        var most = 0
        forEachAtOnce(limit = 3, isOneAtATime = { false }, next = queue::removeFirstOrNull) {
            running++
            most = maxOf(most, running)
            delay(1000)
            checked += it
            running--
        }
        checked shouldContainExactlyInAnyOrder (1..9).toList()
        most shouldBe 3
        currentTime shouldBe 3000
    }

    @Test
    fun `a source that complains gets one at a time and still finishes`() = runTest {
        val queue = ArrayDeque((1..9).toList())
        val checked = mutableListOf<Int>()
        var running = 0
        var mostAfter = 0
        var isLimited = false
        forEachAtOnce(limit = 3, isOneAtATime = { isLimited }, next = queue::removeFirstOrNull) {
            running++
            if (isLimited) mostAfter = maxOf(mostAfter, running)
            delay(it * 100L)
            if (it == 1) isLimited = true
            checked += it
            running--
        }
        checked shouldContainExactlyInAnyOrder (1..9).toList()
        // The ones already on their way are let finish
        (mostAfter <= 3) shouldBe true
        running shouldBe 0
    }

    @Test
    fun `failures are told apart by what can be done about them`() {
        HttpException(404).errorKind() shouldBe LibraryUpdateErrorKind.NOT_FOUND
        Exception("Failed", HttpException(410)).errorKind() shouldBe LibraryUpdateErrorKind.NOT_FOUND
        HttpException(429).errorKind() shouldBe LibraryUpdateErrorKind.SOURCE_UNREACHABLE
        HttpException(401).errorKind() shouldBe LibraryUpdateErrorKind.SOURCE_UNREACHABLE
        SocketTimeoutException().errorKind() shouldBe LibraryUpdateErrorKind.SOURCE_UNREACHABLE
        Exception("Unexpected").errorKind() shouldBe LibraryUpdateErrorKind.OTHER
    }
}
