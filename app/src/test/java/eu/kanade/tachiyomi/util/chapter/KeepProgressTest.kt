package eu.kanade.tachiyomi.util.chapter

import eu.kanade.tachiyomi.data.database.models.ChapterImpl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class KeepProgressTest {

    private fun chapter(number: Float, page: Int = 0, scanlator: String? = null, isRead: Boolean = false) =
        ChapterImpl().apply {
            chapter_number = number
            last_page_read = page
            pages_left = if (page > 0) 20 - page else 0
            this.scanlator = scanlator
            read = isRead
        }

    @Test
    fun `the new chapter opens where the one it replaces was left`() {
        val added = chapter(3f, scanlator = "B")

        keepProgress(added, listOf(chapter(2f, 9), chapter(3f, 5, "A"), chapter(3f, 7, "B")))

        assertEquals(7 to 13, added.last_page_read to added.pages_left)
    }

    @Test
    fun `nothing is taken when either of them was read`() {
        val read = chapter(3f, isRead = true)
        val added = chapter(4f)

        keepProgress(read, listOf(chapter(3f, 5)))
        keepProgress(added, listOf(chapter(4f, 19, isRead = true)))

        assertEquals(0 to 0, read.last_page_read to added.last_page_read)
    }
}
