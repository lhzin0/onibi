package eu.kanade.tachiyomi.data.summary

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class WeeklySummaryJobTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val locale = Locale.getDefault()

    // Weeks start on Sunday in Brazil; the 20th is one
    @BeforeEach
    fun setUp() = Locale.setDefault(Locale.forLanguageTag("pt-BR"))

    @AfterEach
    fun tearDown() = Locale.setDefault(locale)

    private fun nextFrom(day: Int, hour: Int, minute: Int = 0) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).let { it.plus(WeeklySummaryJob.delayFrom(it)) }

    private fun morningOf(day: Int) = ZonedDateTime.of(2026, 12, day, 10, 0, 0, 0, zone)

    @Test
    fun `waits for the first morning of the next week`() {
        assertEquals(morningOf(27), nextFrom(22, 15))
        assertEquals(morningOf(27), nextFrom(26, 23, 59))
    }

    @Test
    fun `still runs on a week that just started`() = assertEquals(morningOf(20), nextFrom(20, 8))

    @Test
    fun `doesn't run twice on the same morning`() = assertEquals(morningOf(27), nextFrom(20, 10))
}
