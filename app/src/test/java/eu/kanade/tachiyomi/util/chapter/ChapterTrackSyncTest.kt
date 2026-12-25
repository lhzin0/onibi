package eu.kanade.tachiyomi.util.chapter

import eu.kanade.tachiyomi.data.database.models.TrackImpl
import eu.kanade.tachiyomi.data.track.TrackService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import yokai.domain.track.interactor.InsertTrack

class ChapterTrackSyncTest {

    private fun track(
        lastChapterRead: Float = 0f,
        totalChapters: Long = 0L,
        startedReadingDate: Long = 0L,
        finishedReadingDate: Long = 0L,
    ) = TrackImpl().apply {
        this.last_chapter_read = lastChapterRead
        this.total_chapters = totalChapters
        this.started_reading_date = startedReadingDate
        this.finished_reading_date = finishedReadingDate
    }

    @Test
    fun `sets started date when empty`() {
        val track = track(lastChapterRead = 1f, totalChapters = 10L)

        stampReadingDates(track)

        assertTrue(track.started_reading_date > 0L)
    }

    @Test
    fun `keeps existing started date`() {
        val track = track(lastChapterRead = 1f, totalChapters = 10L, startedReadingDate = 123L)

        stampReadingDates(track)

        assertEquals(123L, track.started_reading_date)
    }

    @Test
    fun `sets finished date once last chapter is read`() {
        val track = track(lastChapterRead = 10f, totalChapters = 10L)

        stampReadingDates(track)

        assertTrue(track.finished_reading_date > 0L)
    }

    @Test
    fun `does not set finished date while chapters remain`() {
        val track = track(lastChapterRead = 5f, totalChapters = 10L)

        stampReadingDates(track)

        assertEquals(0L, track.finished_reading_date)
    }

    @Test
    fun `does not set finished date when total chapters is unknown`() {
        val track = track(lastChapterRead = 5f, totalChapters = 0L)

        stampReadingDates(track)

        assertEquals(0L, track.finished_reading_date)
    }

    @Test
    fun `keeps existing finished date`() {
        val track = track(lastChapterRead = 10f, totalChapters = 10L, finishedReadingDate = 456L)

        stampReadingDates(track)

        assertEquals(456L, track.finished_reading_date)
    }

    private fun sendChapter12(lastChapterInService: Float): Pair<TrackService, InsertTrack> {
        val service = mockk<TrackService>(relaxed = true) {
            coEvery { refresh(any()) } answers { firstArg<TrackImpl>().apply { last_chapter_read = lastChapterInService } }
        }
        val insertTrack = mockk<InsertTrack>(relaxed = true)
        runTest { sendChapterRead(service, track(lastChapterRead = 10f), 12f, insertTrack) }
        return service to insertTrack
    }

    @Test
    fun `a chapter read here goes to the service`() {
        val (service, insertTrack) = sendChapter12(lastChapterInService = 11f)

        coVerify(exactly = 1) { service.update(match { it.last_chapter_read == 12f }, true) }
        coVerify(exactly = 1) { insertTrack.await(match { it.last_chapter_read == 12f }) }
    }

    @Test
    fun `it never takes back what was read elsewhere`() {
        val (service, insertTrack) = sendChapter12(lastChapterInService = 50f)

        coVerify(exactly = 0) { service.update(any(), any()) }
        coVerify(exactly = 1) { insertTrack.await(match { it.last_chapter_read == 50f }) }
    }
}
