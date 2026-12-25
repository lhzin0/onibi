package eu.kanade.tachiyomi.ui.migration.manga.process

import eu.kanade.tachiyomi.data.library.forEachAtOnce
import eu.kanade.tachiyomi.network.HttpException
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class SourceSearchesTest {

    private val sources = (1..23).toList()

    @Test
    fun `the first source of the list wins, even when a later one is faster`() = runTest {
        val found = SourceSearches<Int>().first(sources, {}) { source ->
            delay(if (source == 2) 1000 else 10)
            source.takeIf { it == 2 || it == 3 }
        }
        found shouldBe 2
        // Didn't wait for the ones after it
        currentTime shouldBeLessThan 1100
    }

    @Test
    fun `every source with the title is given when all are wanted`() = runTest {
        var progress = 0
        val found = SourceSearches<Int>().all(sources, { progress = it }) { it.takeIf { source -> source % 10 == 0 } }
        found shouldContainExactlyInAnyOrder listOf(10, 20)
        progress shouldBe 23
    }

    @Test
    fun `a source that's down is left alone after a few failures`() = runTest {
        val searches = SourceSearches<Int>()
        var attempts = 0
        repeat(10) {
            searches.first(listOf(1), {}) {
                attempts++
                throw HttpException(401)
            } shouldBe null
        }
        attempts shouldBe SourceSearches.FAILURES_TO_GIVE_UP
    }

    @Test
    fun `titles that fail together only count once`() = runTest {
        val searches = SourceSearches<Int>()
        var attempts = 0
        repeat(2) {
            (1..SourceSearches.TITLES_PER_SOURCE).map {
                launch {
                    searches.first(listOf(1), {}) {
                        attempts++
                        delay(1000)
                        throw HttpException(503)
                    }
                }
            }.joinAll()
        }
        searches.first(listOf(1), {}) { it } shouldBe 1
        attempts shouldBe 2 * SourceSearches.TITLES_PER_SOURCE
    }

    @Test
    fun `a source that only fails to read a page is still asked for the other titles`() = runTest {
        val searches = SourceSearches<Int>()
        var attempts = 0
        repeat(10) {
            searches.first(listOf(1), {}) {
                attempts++
                error("No results")
            } shouldBe null
        }
        attempts shouldBe 10
    }

    @Test
    fun `a source that never answers doesn't hold back the ones after it`() = runTest {
        val searches = SourceSearches<Int>()
        repeat(10) {
            searches.first(listOf(1, 2), {}) { source ->
                if (source == 1) awaitCancellation()
                source
            } shouldBe 2
        }
        currentTime shouldBe SourceSearches.LONGEST_SEARCH.inWholeMilliseconds * SourceSearches.FAILURES_TO_GIVE_UP
    }

    @Test
    fun `a source that asks to slow down is asked again`() = runTest {
        var attempts = 0
        val found = SourceSearches<Int>().first(listOf(1), {}) {
            if (++attempts == 1) throw HttpException(429)
            it
        }
        found shouldBe 1
    }

    @Test
    fun `80 titles in 23 sources don't take one search after the other`() = runTest {
        val searches = SourceSearches<Int>()
        val running = IntArray(24)
        var mostInASource = 0
        val titles = ArrayDeque((1..80).toList())
        forEachAtOnce(limit = 5, next = titles::removeFirstOrNull) { title ->
            searches.first(sources, {}) { source ->
                running[source]++
                mostInASource = maxOf(mostInASource, running[source])
                try {
                    delay(1000)
                } finally {
                    running[source]--
                }
                // Half of them are nowhere
                source.takeIf { title % 2 == 0 && source == 1 + title % 23 }
            }
        }
        mostInASource shouldBe SourceSearches.TITLES_PER_SOURCE
        val oneAfterTheOther = (1..80).sumOf { if (it % 2 == 0) 1 + it % 23 else 23 } * 1000L
        println("migration search: ${oneAfterTheOther / 1000} s one after the other, ${currentTime / 1000} s now")
        currentTime shouldBeLessThan oneAfterTheOther / 8
    }
}
