package yokai.domain.history

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import yokai.domain.history.models.ReadingEntry
import yokai.domain.history.models.WeeklySummary
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class WeeklySummaryTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val sunday = LocalDate.of(2026, 12, 20)

    private fun at(day: Int, hour: Int = 12) =
        LocalDateTime.of(2026, 12, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun entry(manga: Long, day: Int, hour: Int = 12, time: Long = 60_000, isRead: Boolean = true) =
        ReadingEntry(manga, at(day, hour), time, isRead)

    private fun summary(entries: List<ReadingEntry>, today: LocalDate = LocalDate.of(2026, 12, 22), start: LocalDate = sunday) =
        WeeklySummary.of(start, today, zone, entries, entries.map { it.lastRead })

    @Test
    fun `counts chapters on the day they were read in local time`() {
        val summary = summary(listOf(entry(1, 20, 0), entry(1, 20, 23), entry(2, 22)))
        assertEquals(listOf(2, 0, 1, 0, 0, 0, 0), summary.chaptersPerDay)
        assertEquals(3, summary.chapters)
        assertEquals(180_000, summary.readDuration)
        assertEquals(2, summary.seriesCount)
        assertEquals(LocalDate.of(2026, 12, 26), summary.end)
    }

    @Test
    fun `chapters left halfway add time but don't count as read`() {
        val summary = summary(listOf(entry(1, 21, isRead = false)))
        assertEquals(0, summary.chapters)
        assertEquals(60_000, summary.readDuration)
        assertNull(summary.topMangaId)
        assertTrue(!summary.isEmpty)
    }

    @Test
    fun `compares an ongoing week with the same days of the one before`() {
        val entries = listOf(entry(1, 13), entry(1, 15), entry(1, 16), entry(1, 19), entry(1, 21))
        assertEquals(2, summary(entries).previousChapters)
        assertEquals(4, summary(entries, today = LocalDate.of(2026, 12, 28)).previousChapters)
    }

    @Test
    fun `ties of the most read series go to the one that took longer`() {
        val summary = summary(listOf(entry(1, 20), entry(2, 21, time = 90_000)))
        assertEquals(2, summary.topMangaId)
        assertEquals(1, summary.topMangaChapters)
    }

    @Test
    fun `streak survives until today is over`() {
        assertEquals(2, summary(listOf(entry(1, 20), entry(1, 21))).streak)
        assertEquals(3, summary(listOf(entry(1, 20), entry(1, 21), entry(1, 22))).streak)
        assertEquals(0, summary(listOf(entry(1, 20))).streak)
    }

    @Test
    fun `nothing read`() {
        val summary = summary(emptyList())
        assertTrue(summary.isEmpty)
        assertEquals(0, summary.streak)
    }
}
