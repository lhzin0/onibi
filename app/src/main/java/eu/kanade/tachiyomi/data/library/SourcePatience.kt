package eu.kanade.tachiyomi.data.library

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What came of asking a source for a title */
internal enum class SourceAnswer {
    /** Even if only to say that something is wrong with that title */
    ANSWERED,
    NO_ANSWER,
    TOO_MANY_REQUESTS,
}

/** How many times each title is asked for, before it's taken as one that fails */
internal const val TRIES_PER_TITLE = 3

/** How many answers in a row it takes for a source that had stopped answering to get more than one title at a time */
private const val ANSWERS_TO_SPEED_UP = 5

private val PAUSES = listOf(5.seconds, 15.seconds, 30.seconds)

private val PAUSES_WHEN_TOO_MANY = listOf(15.seconds, 30.seconds, 60.seconds)

/** @param answersBefore how many answers the source had given when this title was first left without one */
private class Request<T>(val title: T, val tries: Int, val answersBefore: Int? = null) {
    var silencesBefore = 0
}

/**
 * Asks a source for each title that [next] gives, up to [atOnce] of them at the same time, until there are none left.
 *
 * A title without an answer goes to the end of the line, to be asked for again later. Meanwhile the source gets a pause,
 * longer each time, and one title at a time until it goes back to answering. Any answer starts the count over, so one
 * that is only slow is never given up on.
 *
 * @param giveUpAfter how many times in a row the source may leave a title without an answer, each one after a pause. The
 * titles that were asked for together count as one, as whatever happened to the source got them all
 * @param rest waits between one time and the next. Nothing is being asked by then
 * @return the titles without an answer since the source stopped answering, if it hasn't answered again by the end. When
 * it was given up on, the ones that weren't asked for are left in [next]
 */
internal suspend fun <T : Any> askPatiently(
    atOnce: Int,
    giveUpAfter: Int,
    next: () -> T?,
    rest: suspend (Duration) -> Unit,
    ask: suspend (T) -> SourceAnswer,
): List<T> = coroutineScope {
    val answers = Channel<Pair<Request<T>, SourceAnswer>>(Channel.UNLIMITED)
    val again = ArrayDeque<Request<T>>()
    // The source hasn't answered anything since they first failed, so it could be the source and not them
    val outOfTries = mutableListOf<T>()
    var running = 0
    var limit = atOnce
    var fullSpeed = atOnce
    var answersSoFar = 0
    var answersInARow = 0
    var silences = 0
    var silencesInARow = 0
    var pause: Duration? = null

    fun take() = next()?.let { Request(it, tries = 1) } ?: again.removeFirstOrNull()
    fun start(request: Request<T>) {
        running++
        request.silencesBefore = silences
        launch {
            val answer = ask(request.title)
            answers.trySend(request to answer)
        }
    }

    while (true) {
        val pauseNow = pause
        if (pauseNow == null) {
            while (running < limit) {
                val request = take() ?: break
                start(request)
            }
        } else if (running == 0) {
            if (silencesInARow >= giveUpAfter) break
            val request = take() ?: break
            rest(pauseNow)
            pause = null
            start(request)
        }
        if (running == 0) break

        val (request, answer) = answers.receive()
        running--
        if (answer == SourceAnswer.ANSWERED) {
            silencesInARow = 0
            answersSoFar++
            outOfTries.clear()
            if (++answersInARow >= ANSWERS_TO_SPEED_UP) limit = fullSpeed
            continue
        }
        val answersBefore = request.answersBefore ?: answersSoFar
        if (request.tries < TRIES_PER_TITLE) {
            again += Request(request.title, request.tries + 1, answersBefore)
        } else if (answersBefore == answersSoFar) {
            outOfTries += request.title
        }
        answersInARow = 0
        limit = 1
        val isTooMany = answer == SourceAnswer.TOO_MANY_REQUESTS
        if (isTooMany) fullSpeed = 1
        // Asked for together with the one that was already counted
        if (request.silencesBefore != silences) continue
        silences++
        silencesInARow++
        fullSpeed = (fullSpeed - 1).coerceAtLeast(1)
        val pauses = if (isTooMany) PAUSES_WHEN_TOO_MANY else PAUSES
        pause = pauses[(silencesInARow - 1).coerceAtMost(pauses.lastIndex)]
    }
    again.map { it.title } + outOfTries
}
