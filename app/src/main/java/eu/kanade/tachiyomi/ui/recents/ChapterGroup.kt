package eu.kanade.tachiyomi.ui.recents

import android.content.Context
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.ChapterHistory
import eu.kanade.tachiyomi.util.chapter.ChapterUtil
import yokai.i18n.MR
import yokai.util.lang.getString

/**
 * Chapters to list along with [first], with the ones of a new page of results added in.
 *
 * Pages can overlap when the library was updated between them, so a chapter may come more than once
 */
internal fun mergeChapters(
    first: Chapter,
    current: List<ChapterHistory>,
    new: List<ChapterHistory>,
): List<ChapterHistory> = (current + new).filter { it.id != first.id }.distinctBy { it.id }

/**
 * What a page of [pageSize] results has, without its last group when the page may have cut it, as its count would
 * change along with the next page
 */
internal fun <T> List<T>.withoutCutGroup(pageSize: Int, group: (T) -> Any?): List<T> {
    if (size < pageSize) return this
    val last = group(last())
    return dropLastWhile { group(it) == last }.ifEmpty { this }
}

/** What a group is about: the chapters left to read, or all of them once there are none */
internal fun List<Chapter>.unreadOrAll() = filterNot { it.read }.ifEmpty { this }

/** The first and last of [chapters], or null when their numbers wouldn't tell them apart */
internal fun chapterRange(chapters: List<Chapter>): Pair<Float, Float>? {
    if (chapters.any { !it.isRecognizedNumber }) return null
    val numbers = chapters.map { it.chapter_number }.distinct().sorted()
    return if (numbers.size > 1) numbers.first() to numbers.last() else null
}

/** Like "104 to 106", or "54 and 55" when there's nothing in between */
internal fun Context.chapterRangeText(chapters: List<Chapter>): String? {
    val (first, last) = chapterRange(chapters) ?: return null
    val isPair = chapters.distinctBy { it.chapter_number }.size == 2
    return getString(
        if (isPair) MR.strings.chapters_x_and_y else MR.strings.chapters_x_to_y,
        ChapterUtil.formatChapterNumber(first.toDouble()),
        ChapterUtil.formatChapterNumber(last.toDouble()),
    )
}
