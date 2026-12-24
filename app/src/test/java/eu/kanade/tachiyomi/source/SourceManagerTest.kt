package eu.kanade.tachiyomi.source

import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.ContentWarning
import eu.kanade.tachiyomi.extension.model.Extension
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@Timeout(20)
class SourceManagerTest {

    private val source = mockk<CatalogueSource> {
        every { id } returns 7L
        every { name } returns "Source"
    }
    private val extension = Extension.Installed(
        name = "Extension",
        pkgName = "extension",
        versionName = "1.4.1",
        versionCode = 1,
        libVersion = 1.4,
        lang = "en",
        contentWarning = ContentWarning.SAFE,
        pkgFactory = null,
        sources = listOf(source),
        icon = null,
        isShared = true,
    )

    @Test
    fun `it's ready right away, and who needs a source waits for the extensions`() {
        val loaded = CountDownLatch(1)
        val extensionManager = mockk<ExtensionManager> {
            every { installedExtensionsFlow } answers {
                loaded.await()
                MutableStateFlow(listOf(extension))
            }
        }

        val sourceManager = SourceManager(mockk(relaxed = true), extensionManager)
        val found = CompletableFuture.supplyAsync { sourceManager.getOrStub(7L) }
        Thread.sleep(100)
        assertFalse(found.isDone)

        loaded.countDown()
        assertSame(source, found.get(10, TimeUnit.SECONDS))
        assertEquals(setOf(7L, LocalSource.ID), sourceManager.getCatalogueSources().map { it.id }.toSet())
    }
}
