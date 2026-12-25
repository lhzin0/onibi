package eu.kanade.tachiyomi.ui.migration.manga.process

import co.touchlab.kermit.Logger
import eu.kanade.tachiyomi.data.library.errorKind
import eu.kanade.tachiyomi.data.library.hasHttpCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorKind
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds

/**
 * Looks for titles in several sources at once. Shared by all the titles of a migration, so that together they don't ask
 * too much of a source, nor keep trying one that's down.
 */
internal class SourceSearches<S : Any> {

    private class SourceState {
        val atOnce = Semaphore(TITLES_PER_SOURCE)
        val failuresInARow = AtomicInteger()
    }

    private val states = ConcurrentHashMap<S, SourceState>()

    /** What the first of [sources] to have the title gives, in their order. The next ones are asked ahead of time */
    suspend fun <R : Any> first(sources: List<S>, onProgress: (Int) -> Unit, search: suspend (S) -> R?): R? =
        coroutineScope {
            val found = askAll(sources, onProgress, search).firstNotNullOfOrNull { it.await() }
            coroutineContext.cancelChildren()
            found
        }

    /** What each of [sources] that has the title gives */
    suspend fun <R : Any> all(sources: List<S>, onProgress: (Int) -> Unit, search: suspend (S) -> R?): List<R> =
        coroutineScope { askAll(sources, onProgress, search).awaitAll().filterNotNull() }

    private fun <R : Any> CoroutineScope.askAll(
        sources: List<S>,
        onProgress: (Int) -> Unit,
        search: suspend (S) -> R?,
    ): List<Deferred<R?>> {
        val atOnce = Semaphore(SOURCES_PER_TITLE)
        val done = AtomicInteger()
        return sources.map { source ->
            async {
                atOnce.withPermit { ask(source, search) }.also { onProgress(done.incrementAndGet()) }
            }
        }
    }

    private suspend fun <R : Any> ask(source: S, search: suspend (S) -> R?): R? {
        val state = states.getOrPut(source) { SourceState() }
        return state.atOnce.withPermit {
            val failuresBefore = state.failuresInARow.get()
            if (failuresBefore >= FAILURES_TO_GIVE_UP) return@withPermit null
            try {
                val result = try {
                    searchInTime(source, search)
                } catch (e: Exception) {
                    if (!e.hasHttpCode(429)) throw e
                    delay(RATE_LIMITED_WAIT)
                    searchInTime(source, search)
                }
                state.failuresInARow.set(0)
                result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e) { "Failed searching in $source" }
                // Some also fail for a title they don't have, which says nothing about the next ones
                // Titles asked for at the same time only count once, as whatever happened to the source got them all
                if (e.errorKind() == LibraryUpdateErrorKind.SOURCE_UNREACHABLE) {
                    state.failuresInARow.compareAndSet(failuresBefore, failuresBefore + 1)
                }
                null
            }
        }
    }

    /** A source that never answers would hold back the titles, as the ones after it wait to know whether it has them */
    private suspend fun <R : Any> searchInTime(source: S, search: suspend (S) -> R?): R? = try {
        withTimeout(LONGEST_SEARCH) { search(source) }
    } catch (e: TimeoutCancellationException) {
        throw SocketTimeoutException("No answer in $LONGEST_SEARCH").apply { initCause(e) }
    }

    companion object {
        const val SOURCES_PER_TITLE = 4
        const val TITLES_PER_SOURCE = 2
        const val FAILURES_TO_GIVE_UP = 3
        val LONGEST_SEARCH = 20.seconds
        val RATE_LIMITED_WAIT = 10.seconds
    }
}
