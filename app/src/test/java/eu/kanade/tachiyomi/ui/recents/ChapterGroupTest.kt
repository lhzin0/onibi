package eu.kanade.tachiyomi.ui.recents

import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.ChapterHistory
import eu.kanade.tachiyomi.data.database.models.ChapterImpl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ChapterGroupTest {

    private fun chapter(id: Long, number: Float = id.toFloat()): Chapter = ChapterImpl().apply {
        this.id = id
        chapter_number = number
    }

    private fun List<Chapter>.withHistory() = map { ChapterHistory(it) }

    @Test
    fun `overlapping pages don't repeat chapters`() {
        val merged = mergeChapters(
            first = chapter(1),
            current = listOf(chapter(2), chapter(3)).withHistory(),
            new = listOf(chapter(1), chapter(3), chapter(4)).withHistory(),
        )
        assertEquals(listOf(2L, 3L, 4L), merged.map { it.id })
    }

    @Test
    fun `different scanlations of the same chapter are kept`() {
        val merged = mergeChapters(chapter(1, 5f), emptyList(), listOf(chapter(2, 5f)).withHistory())
        assertEquals(listOf(2L), merged.map { it.id })
    }

    @Test
    fun `range goes from the lowest to the highest number`() {
        assertEquals(104f to 106f, chapterRange(listOf(chapter(106), chapter(104), chapter(105))))
    }

    @Test
    fun `no range without different known numbers`() {
        assertNull(chapterRange(listOf(chapter(1, 5f), chapter(2, 5f))))
        assertNull(chapterRange(listOf(chapter(1, 5f), chapter(2, -1f))))
    }

    @Test
    fun `groups are about what's left to read`() {
        val chapters = listOf(chapter(1), chapter(2), chapter(3))
        chapters[0].read = true
        assertEquals(listOf(2L, 3L), chapters.unreadOrAll().map { it.id })
        chapters.forEach { it.read = true }
        assertEquals(chapters, chapters.unreadOrAll())
    }

    @Test
    fun `both kinds of the first tab share its position`() {
        assertEquals(listOf(0, 1, 2), RecentsViewType.tabs(isGrouped = true).map { it.tab })
        assertEquals(RecentsViewType.UngroupedAll, RecentsViewType.ofTab(0, isGrouped = false))
        assertEquals(RecentsViewType.GroupedAll, RecentsViewType.ofTab(0, isGrouped = true))
        assertEquals(RecentsViewType.Updates, RecentsViewType.ofTab(2, isGrouped = true))
    }

    @Test
    fun `A full page leaves out the last group, as the page may have cut it`() {
        val page = listOf("a1", "a2", "b1", "c1", "c2")
        assertEquals(listOf("a1", "a2", "b1"), page.withoutCutGroup(5) { it.first() })
        // The last page has everything
        assertEquals(page, page.withoutCutGroup(6) { it.first() })
        // There would be nothing to show
        assertEquals(listOf("a1", "a2"), listOf("a1", "a2").withoutCutGroup(2) { it.first() })
    }
}
