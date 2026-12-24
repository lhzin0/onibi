package eu.kanade.tachiyomi.ui.reader.loader

import com.hippo.unifile.UniFile
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream

class DirectoryPageLoaderTest {

    private val opened = mutableListOf<String>()

    private fun file(fileName: String, isFolder: Boolean = false) = mockk<UniFile> {
        every { name } returns fileName
        every { isDirectory } returns isFolder
        every { openInputStream() } answers {
            opened += fileName
            ByteArrayInputStream(ByteArray(32))
        }
    }

    private fun pagesOf(vararg files: UniFile) = runBlocking {
        val folder = mockk<UniFile> { every { listFiles() } returns arrayOf(*files) }
        DirectoryPageLoader(folder).getPages()
    }

    @Test
    fun `pages are in natural order and nothing else is one`() {
        val pages = pagesOf(
            file("page10.jpg"),
            file("page2.png"),
            file("ComicInfo.xml"),
            file("extras", isFolder = true),
            file("page1.webp"),
        )

        opened.clear()
        pages.forEach { it.stream!!().close() }

        assertEquals(listOf("page1.webp", "page2.png", "page10.jpg"), opened)
        assertEquals(listOf(0, 1, 2), pages.map { it.index })
    }

    @Test
    fun `the system is not asked about files named as images`() {
        val image = file("page1.jpg")
        val other = file("notes")

        pagesOf(image, other)

        verify(exactly = 0) { image.isDirectory }
        verify(exactly = 1) { other.isDirectory }
        assertEquals(listOf("notes"), opened)
    }
}
