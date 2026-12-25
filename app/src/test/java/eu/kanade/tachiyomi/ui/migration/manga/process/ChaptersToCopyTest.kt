package eu.kanade.tachiyomi.ui.migration.manga.process

import eu.kanade.tachiyomi.data.database.models.ChapterImpl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChaptersToCopyTest {

    private fun chapter(id: Long, number: Float, isRead: Boolean = false) = ChapterImpl().apply {
        this.id = id
        chapter_number = number
        read = isRead
    }

    @Test
    fun `the one that was read counts, and then the one that was opened`() {
        val chapters = listOf(
            chapter(1, 1f),
            chapter(2, 1f, isRead = true),
            chapter(3, 2f),
            chapter(4, 2f),
            chapter(5, -1f, isRead = true),
        )

        val result = MigrationProcessAdapter.chaptersToCopy(chapters, setOf(1L, 4L))

        assertEquals(mapOf(1f to 2L, 2f to 4L), result.mapValues { it.value.id })
    }
}
