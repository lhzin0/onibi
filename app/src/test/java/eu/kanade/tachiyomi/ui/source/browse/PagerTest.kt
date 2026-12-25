package eu.kanade.tachiyomi.ui.source.browse

import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PagerTest {

    @Test
    fun `a page that arrives before anyone listens is not lost`() = runBlocking {
        val pager = object : Pager() {
            override suspend fun requestNextPage() = onPageReceived(MangasPage(listOf(SManga.create()), false))
        }
        pager.requestNextPage()

        val (page, mangas) = withTimeout(5_000) { pager.asFlow().first() }

        assertEquals(1 to 1, page to mangas.size)
    }
}
