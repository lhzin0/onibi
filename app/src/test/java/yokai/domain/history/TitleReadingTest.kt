package yokai.domain.history

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import yokai.domain.history.models.TitleReading
import java.util.Calendar

class TitleReadingTest {

    private val june2024 = Calendar.getInstance().apply { set(2024, Calendar.JUNE, 10) }.timeInMillis

    @Test
    fun `a title was started in the year it was first read`() {
        assertEquals(2024, TitleReading(1, 0, june2024, hasReadChapters = true).startYear)
    }

    @Test
    fun `a title with nothing marked as read was not started`() {
        assertNull(TitleReading(1, 0, june2024, hasReadChapters = false).startYear)
        assertNull(TitleReading(1, 0, null, hasReadChapters = true).startYear)
    }
}
