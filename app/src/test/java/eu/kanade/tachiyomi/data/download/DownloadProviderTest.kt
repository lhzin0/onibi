package eu.kanade.tachiyomi.data.download

import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.ChapterImpl
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.Source
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import yokai.domain.storage.StorageManager

class DownloadProviderTest {

    private val source = mockk<Source> {
        every { name } returns "Source"
        every { lang } returns "en"
    }
    private val manga = mockk<Manga> { every { originalTitle } returns "Title" }

    private val fileNames = listOf("Chapter 1", "Group_Chapter 2.cbz", "CHAPTER 3_3", "Chapter 4_tmp", ".nomedia")
    private val files = fileNames.map { fileName -> mockk<UniFile> { every { name } returns fileName } }
    private val mangaDir = mockk<UniFile> {
        every { listFiles() } returns files.toTypedArray()
        // The storage of Android finds them in upper or lower case
        every { findFile(any()) } answers { files.find { it.name.equals(firstArg<String>(), ignoreCase = true) } }
    }
    private val sourceDir = mockk<UniFile> { every { findFile(any()) } returns null }
    private val downloadsDir = mockk<UniFile> { every { findFile("Source (EN)") } returns sourceDir }

    private val chapters = listOf(
        chapter(1, "Chapter 1"),
        chapter(2, "Chapter 2", "Group"),
        chapter(3, "Chapter 3"),
        chapter(4, "Chapter 4"),
        chapter(5, "Chapter 5"),
    )

    @BeforeEach
    fun setUp() {
        val storageManager = mockk<StorageManager> {
            every { changes } returns MutableSharedFlow()
            every { getDownloadsDirectory() } returns downloadsDir
        }
        startKoin { modules(module { single { storageManager } }) }
        every { sourceDir.findFile("Title") } returns mangaDir
    }

    @AfterEach
    fun tearDown() = stopKoin()

    private fun chapter(id: Long, name: String, scanlator: String? = null): Chapter = ChapterImpl().apply {
        this.id = id
        this.name = name
        this.scanlator = scanlator
    }

    @Test
    fun `many chapters are found with a single look at the folder`() {
        val provider = DownloadProvider(mockk())

        assertEquals(listOf(4L, 5L), provider.filterNotDownloaded(chapters, manga, source).map { it.id })

        verify(exactly = 1) { mangaDir.listFiles() }
        verify(exactly = 0) { mangaDir.findFile(any()) }
    }

    @Test
    fun `looking at the folder finds the same files as looking for each chapter`() {
        val provider = DownloadProvider(mockk())
        fun oneByOne(find: (List<Chapter>) -> List<UniFile>) = chapters.flatMap { find(listOf(it)) }

        val downloaded = provider.findChapterDirs(chapters, manga, source)
        assertEquals(files.take(3), downloaded)
        assertEquals(oneByOne { provider.findChapterDirs(it, manga, source) }, downloaded)
        assertEquals(chapters.mapNotNull { provider.findChapterDir(it, manga, source) }, downloaded)

        val temporary = provider.findTempChapterDirs(chapters, manga, source)
        assertEquals(listOf(files[3]), temporary)
        assertEquals(oneByOne { provider.findTempChapterDirs(it, manga, source) }, temporary)
    }

    @Test
    fun `nothing is downloaded without a folder for the manga`() {
        every { sourceDir.findFile("Title") } returns null
        val provider = DownloadProvider(mockk())

        assertEquals(chapters, provider.filterNotDownloaded(chapters, manga, source))
        assertEquals(emptyList<UniFile>(), provider.findChapterDirs(chapters, manga, source))
    }

    @Test
    fun `a chapter is found under any of its valid names`() {
        val provider = DownloadProvider(mockk())

        chapters.forEach { chapter ->
            provider.getValidChapterDirNames(chapter).forEach { dirName ->
                assertTrue(provider.hasChapterDir(setOf("Other", dirName), chapter), dirName)
            }
            assertFalse(provider.hasChapterDir(setOf("Other"), chapter))
            assertFalse(provider.hasChapterDir(emptySet(), chapter))
        }
    }
}
