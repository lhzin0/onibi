package eu.kanade.tachiyomi.ui.reader.chapter

import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListUpdateCallback
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.ChapterImpl
import eu.kanade.tachiyomi.domain.manga.models.Manga
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ReaderChapterDiffTest {

    private val manga = mockk<Manga>()

    private fun chapter(id: Long, read: Boolean = false, bookmark: Boolean = false): Chapter = ChapterImpl().apply {
        this.id = id
        url = "/$id"
        name = "Chapter $id"
        chapter_number = id.toFloat()
        this.read = read
        this.bookmark = bookmark
    }

    private fun items(chapters: List<Chapter>, current: Long) =
        chapters.map { ReaderChapterItem(it, manga, it.id == current) }

    private fun updates(old: List<ReaderChapterItem>, new: List<ReaderChapterItem>): List<String> {
        val updates = mutableListOf<String>()
        DiffUtil.calculateDiff(ReaderChapterDiff(old, new), false).dispatchUpdatesTo(
            object : ListUpdateCallback {
                override fun onInserted(position: Int, count: Int) {
                    updates += "inserted $position $count"
                }

                override fun onRemoved(position: Int, count: Int) {
                    updates += "removed $position $count"
                }

                override fun onMoved(fromPosition: Int, toPosition: Int) {
                    updates += "moved $fromPosition $toPosition"
                }

                override fun onChanged(position: Int, count: Int, payload: Any?) {
                    updates += "changed $position $count"
                }
            },
        )
        return updates.sorted()
    }

    @Test
    fun `the same chapters change nothing`() {
        val old = items((1L..50L).map { chapter(it) }, current = 3)
        val new = items((1L..50L).map { chapter(it) }, current = 3)

        assertEquals(emptyList<String>(), updates(old, new))
    }

    @Test
    fun `going to another chapter only changes the two rows`() {
        val old = items((1L..50L).map { chapter(it) }, current = 3)
        val new = items((1L..50L).map { chapter(it) }, current = 10)

        assertEquals(listOf("changed 2 1", "changed 9 1"), updates(old, new))
    }

    @Test
    fun `a chapter marked in place still changes its row`() {
        val chapters = (1L..50L).map { chapter(it) }
        val old = items(chapters, current = 3)
        chapters[7].bookmark = true
        val new = items((1L..50L).map { chapter(it, bookmark = it == 8L) }, current = 3)

        assertEquals(listOf("changed 7 1"), updates(old, new))
    }

    @Test
    fun `where the reader is belongs to what the row shows`() {
        val old = items((1L..5L).map { chapter(it) }, current = 3).onEach { if (it.isCurrent) it.progressText = "4/20" }
        val new = items((1L..5L).map { chapter(it) }, current = 3)

        assertEquals(listOf("changed 2 1"), updates(old, new))
    }

    @Test
    fun `chapters that a filter takes out leave the others alone`() {
        val old = items((1L..5L).map { chapter(it) }, current = 1)
        val new = items(listOf(1L, 2L, 5L).map { chapter(it) }, current = 1)

        assertEquals(listOf("removed 2 2"), updates(old, new))
    }
}
