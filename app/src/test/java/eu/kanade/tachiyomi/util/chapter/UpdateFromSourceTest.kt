package eu.kanade.tachiyomi.util.chapter

import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.ChapterImpl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import yokai.domain.chapter.models.ChapterUpdate

class UpdateFromSourceTest {

    private fun chapter(id: Long? = null, name: String = "Chapter 1", order: Int = 0): Chapter = ChapterImpl().apply {
        this.id = id
        this.url = "/1"
        this.name = name
        this.scanlator = "Group"
        this.date_upload = 100
        this.chapter_number = 1f
        this.source_order = order
    }

    @Test
    fun `nothing is written for a chapter that is the same`() {
        assertNull(updateFromSource(chapter(id = 7), chapter()))
    }

    @Test
    fun `only the order is written for a chapter that others were added before`() {
        assertEquals(ChapterUpdate(7, sourceOrder = 1), updateFromSource(chapter(id = 7), chapter(order = 1)))
    }

    @Test
    fun `everything from the source is written for a chapter that changed`() {
        val changed = chapter(name = "Chapter 1 - The end", order = 1)

        assertEquals(
            ChapterUpdate(
                id = 7,
                name = "Chapter 1 - The end",
                scanlator = "Group",
                chapterNumber = 1.0,
                sourceOrder = 1,
                dateUpload = 100,
                memo = changed.memo,
            ),
            updateFromSource(chapter(id = 7), changed),
        )
    }
}
