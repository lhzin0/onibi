package eu.kanade.tachiyomi.data.download

import android.content.Context
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.ChapterImpl
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceManager
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import tachiyomi.data.FindOtherFavoriteTitlesOfSource
import yokai.data.Database
import yokai.domain.chapter.interactor.GetChapter
import yokai.domain.download.DownloadPreferences
import yokai.domain.storage.StorageManager
import java.io.File
import java.io.IOException

/** What may delete or move the downloads of the user */
@OptIn(ExperimentalCoroutinesApi::class)
class DownloadManagerTest {

    @TempDir
    lateinit var root: File

    private val source = mockk<Source> {
        every { name } returns "Source"
        every { lang } returns "en"
    }
    private val manga = mockk<Manga> {
        every { id } returns 1L
        every { source } returns 1L
        every { favorite } returns true
        every { originalTitle } returns "Title"
        every { title } returns "Title"
    }
    private val sourceManager = mockk<SourceManager> { every { get(1L) } returns source }
    private val database = mockk<Database>()
    private val getChapter = mockk<GetChapter>()
    private val cache = mockk<DownloadCache>(relaxed = true)
    private val downloadPreferences = mockk<DownloadPreferences>()
    private val folder get() = File(root, "Source (EN)")

    @BeforeEach
    fun setUp() {
        // The queue is read from there
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val storageManager = mockk<StorageManager> {
            every { changes } returns MutableSharedFlow()
            every { getDownloadsDirectory() } returns root.asUniFile()
        }
        startKoin {
            modules(
                module {
                    single { storageManager }
                    single { sourceManager }
                    single { database }
                    single { getChapter }
                    single { downloadPreferences }
                    single { cache }
                    single { DownloadProvider(mockk()) }
                },
            )
        }
        folder.mkdirs()
        every { cache.isChapterDownloaded(any(), any(), any()) } returns true
    }

    @AfterEach
    fun tearDown() {
        stopKoin()
        Dispatchers.resetMain()
    }

    private fun manager() = DownloadManager(mockk(relaxed = true))

    private fun chapter(id: Long?, name: String, isRead: Boolean = false): Chapter = ChapterImpl().apply {
        this.id = id
        this.name = name
        url = name
        read = isRead
    }

    private fun downloads() = folder.contents().keys

    private fun givenOthersWithTheSameName(vararg others: FindOtherFavoriteTitlesOfSource) {
        every { database.mangasQueries.findOtherFavoriteTitlesOfSource(1L, 1L).executeAsList() } returns others.toList()
    }

    private fun givenChaptersOf(mangaId: Long, vararg chapters: Chapter) {
        every {
            database.chaptersQueries.getAllChaptersByMangaId<Chapter>(mangaId, any()).executeAsList()
        } returns chapters.toList()
    }

    @Test
    fun `a title that changes its name takes its downloads along`() {
        givenOthersWithTheSameName()
        folder.add("Title/Chapter 1.cbz")

        assertTrue(manager().renameManga(manga, "Title", "New"))

        assertEquals(setOf("New/Chapter 1.cbz"), downloads())
    }

    @Test
    fun `it only takes its own when another title of the library has the same folder`() {
        givenOthersWithTheSameName(FindOtherFavoriteTitlesOfSource(2L, "Title"))
        givenChaptersOf(1L, chapter(1L, "Chapter 1"), chapter(2L, "Chapter 2"))
        givenChaptersOf(2L, chapter(3L, "Chapter 2"), chapter(4L, "Chapter 3"))
        listOf("Chapter 1", "Chapter 2", "Chapter 3").forEach { folder.add("Title/$it.cbz") }

        assertTrue(manager().renameManga(manga, "Title", "New"))

        assertEquals(setOf("New/Chapter 1.cbz", "Title/Chapter 2.cbz", "Title/Chapter 3.cbz"), downloads())
    }

    @Test
    fun `the name stays when the storage is too full for the downloads`() {
        givenOthersWithTheSameName()
        val provider = mockk<DownloadProvider> {
            every { renameMangaFolder("Title", "New", 1L, null) } throws IOException("No space left")
        }

        val manager = DownloadManager(mockk(relaxed = true), sourceManager, provider, cache)

        assertFalse(manager.renameManga(manga, "Title", "New"))
    }

    @Test
    fun `cleaning up what was read keeps what another title didn't read`() = runTest {
        listOf("Chapter 1", "Chapter 2", "Chapter 3").forEach { folder.add("Title/$it.cbz") }
        val chapters = listOf(
            chapter(1L, "Chapter 1", isRead = true),
            chapter(2L, "Chapter 2", isRead = true),
            chapter(3L, "Chapter 2"),
        )

        val cleaned = manager().cleanupChapters(chapters, manga, source, removeRead = true, removeNonFavorite = true)

        assertEquals(2, cleaned)
        assertEquals(setOf("Title/Chapter 2.cbz"), downloads())
    }

    @Test
    fun `a chapter was only replaced when the new one finds its file`() = runTest {
        folder.add("Title/Chapter 1.cbz")
        folder.add("Title/Chapter 2_2.cbz")
        coEvery { getChapter.awaitAllUnfiltered(1L) } returns listOf(chapter(11L, "Chapter 1"), chapter(12L, "Chapter 2"))
        val second = chapter(2L, "Chapter 2")

        assertEquals(listOf(second), manager().withoutReplacement(listOf(chapter(1L, "Chapter 1"), second), manga))
    }

    @Test
    fun `a renamed chapter keeps its id in the name of the file`() = runTest {
        every { downloadPreferences.downloadWithId().get() } returns true
        folder.add("Title/Chapter 1_7.cbz")

        manager().renameChapter(source, manga, chapter(7L, "Chapter 1"), chapter(null, "Chapter 1 - Title"))

        assertEquals(setOf("Title/Chapter 1 - Title_7.cbz"), downloads())
    }

    @Test
    fun `a folder with an unfinished download isn't empty`() {
        folder.add("Title/Chapter 1_tmp/001.jpg")
        val context = mockk<Context>(relaxed = true) { every { cacheDir } returns root }
        val cache = DownloadCache(context)
        // It would go on reading all of the folders in the background, during the other tests
        cache.scope.cancel()

        assertEquals(1, cache.getDownloadCount(manga, forceCheckFolder = true))
    }
}
