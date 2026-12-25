package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.data.library.SourceAnswer.ANSWERED
import eu.kanade.tachiyomi.data.library.SourceAnswer.NO_ANSWER
import eu.kanade.tachiyomi.data.library.SourceAnswer.TOO_MANY_REQUESTS
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class SourcePatienceTest {

    private val titles = ArrayDeque((1..60).toList())
    private val asked = mutableListOf<Int>()
    private val answered = mutableListOf<Int>()

    private suspend fun ask(giveUpAfter: Int = 4, answer: suspend (Int) -> SourceAnswer): List<Int> =
        askPatiently(atOnce = 3, giveUpAfter = giveUpAfter, next = titles::removeFirstOrNull, rest = { delay(it) }) { title ->
            asked += title
            answer(title).also { if (it == ANSWERED) answered += title }
        }

    @Test
    fun `a source that answers is asked for a few titles at a time, without pauses`() = runTest {
        ask {
            delay(1000)
            ANSWERED
        }.shouldBeEmpty()
        asked shouldBe (1..60).toList()
        currentTime shouldBe 20_000
    }

    @Test
    fun `one bad moment doesn't fail any title`() = runTest {
        ask {
            delay(1000)
            // Everything that is on its way fails together for a while
            if (currentTime in 5_000..12_000) NO_ANSWER else ANSWERED
        }.shouldBeEmpty()
        answered shouldContainExactlyInAnyOrder (1..60).toList()
    }

    @Test
    fun `a slow source that only answers some times is never given up on`() = runTest {
        var requests = 0
        ask {
            delay(25_000)
            if (++requests % 3 == 0) ANSWERED else NO_ANSWER
        }.shouldBeEmpty()
        titles.shouldBeEmpty()
        asked.toSet() shouldBe (1..60).toSet()
    }

    @Test
    fun `a source that is overloaded gets one title at a time`() = runTest {
        var running = 0
        ask {
            running++
            val isOverloaded = running > 1
            delay(1000)
            running--
            if (isOverloaded) NO_ANSWER else ANSWERED
        }.shouldBeEmpty()
        answered shouldContainExactlyInAnyOrder (1..60).toList()
    }

    @Test
    fun `a source that is down is left after a few pauses, with its titles still to be checked`() = runTest {
        val unanswered = ask { NO_ANSWER }

        // Three together, and then one after each pause
        asked shouldBe listOf(1, 2, 3, 4, 5, 6)
        currentTime shouldBe 5_000 + 15_000 + 30_000
        (unanswered + titles) shouldContainExactlyInAnyOrder (1..60).toList()

        // It came back by the time the others were done
        titles += unanswered
        ask(giveUpAfter = 2) { ANSWERED }.shouldBeEmpty()
        answered shouldContainExactlyInAnyOrder (1..60).toList()
    }

    @Test
    fun `the last titles of a source that stops answering are also to be checked later`() = runTest {
        ask { if (it < 59) ANSWERED else NO_ANSWER } shouldContainExactlyInAnyOrder listOf(59, 60)

        titles += 1
        ask { NO_ANSWER } shouldBe listOf(1)
    }

    @Test
    fun `titles that never get an answer don't hold back the others, nor are asked for forever`() = runTest {
        // The source answers the others, so it isn't worth a last round
        ask { if (it == 20 || it == 40) NO_ANSWER else ANSWERED }.shouldBeEmpty()

        answered.size shouldBe 58
        asked.groupingBy { it }.eachCount().filterKeys { it == 20 || it == 40 }.values.forEach { it shouldBeLessThanOrEqual TRIES_PER_TITLE }
        currentTime shouldBeLessThan 180_000
    }

    @Test
    fun `a source that asks to slow down gets longer pauses and one title at a time from then on`() = runTest {
        var running = 0
        var mostAfter = 0
        var hasAsked = false
        ask {
            running++
            if (hasAsked && currentTime > 15_000) mostAfter = maxOf(mostAfter, running)
            delay(1000)
            running--
            if (hasAsked) return@ask ANSWERED
            hasAsked = true
            TOO_MANY_REQUESTS
        }.shouldBeEmpty()
        answered shouldContainExactlyInAnyOrder (1..60).toList()
        mostAfter shouldBe 1
    }
}
