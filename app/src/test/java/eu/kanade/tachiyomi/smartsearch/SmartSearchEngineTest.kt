package eu.kanade.tachiyomi.smartsearch

import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.coroutines.EmptyCoroutineContext

class SmartSearchEngineTest {

    private val engine = SmartSearchEngine(EmptyCoroutineContext)

    private fun isSame(first: String, second: String) =
        engine.titleSimilarity(first, second) >= SmartSearchEngine.MIN_SIMILARITY

    @Test
    fun `the same title written in another way is accepted`() {
        listOf(
            "Alley Story" to "An Alley story",
            "Her Nickname is..." to "Her nickname is",
            "O Chefão da Escola" to "Chefao da escola",
            "Komi-san wa, Komyushou desu." to "Komisan wa Komyushou Desu",
            "Graveto Reforçado de Nível + 99" to "Graveto Reforçado de Nível +99 (Oficial)",
            "The Legendary Moonlight Sculptor" to "Legendary Moonlight Sculpter",
        ).forEach { (first, second) -> withClue("$first / $second") { isSame(first, second) shouldBe true } }
    }

    @Test
    fun `a translated title is found by its other names, once its own finds nothing`() = runTest {
        val source = sourceWith("The Genius Summoner")

        val found = engine.smartSearch(source, "Invocador Genial", listOf("Genius Summoner"))

        found?.title shouldBe "The Genius Summoner"
        coVerify(exactly = 3) { source.getSearchManga(1, any(), any()) }
        coVerify(exactly = 1) { source.getSearchManga(1, "genius summoner", any()) }
    }

    @Test
    fun `what is found by the title itself takes one search, even under another name`() = runTest {
        val source = sourceWith("The Genius Summoner", findsAnything = true)

        val found = engine.smartSearch(source, "Invocador Genial", listOf("Genius Summoner"))

        found?.title shouldBe "The Genius Summoner"
        coVerify(exactly = 1) { source.getSearchManga(any(), any(), any()) }
    }

    /** Only has [title], and finds it by any of the words in it, or by whatever it's asked for */
    private fun sourceWith(title: String, findsAnything: Boolean = false) = mockk<CatalogueSource> {
        every { getFilterList() } returns FilterList()
        coEvery { getSearchManga(any(), any(), any()) } answers {
            val query = secondArg<String>().split(" ")
            val isFound = findsAnything || query.any { title.contains(it, ignoreCase = true) }
            MangasPage(if (isFound) listOf(SManga.create().apply { this.title = title }) else emptyList(), false)
        }
    }

    @Test
    fun `another title that shares some words isn't`() {
        listOf(
            "Aquela que me atentava" to "A Flor que Empunha a Espada",
            "Crossing the Line" to "Crossing Time",
            "Despise Girl" to "Despite the Risk",
            "Flirting With Her" to "Flirting with the Villain's Dad",
            "Gwatap, an Impregnable Woman, Is a Pervert?!" to "My Impregnable Mistress",
            "How About This Pose?" to "Sensei, How About This Month?",
            "Kurosaki-kun wa Dokusen Shitagaru" to "Kurosaki-kun no Iinari ni Nante Naranai",
            "The Beginning After the End 2" to "The Beginning After the End 3",
        ).forEach { (first, second) -> withClue("$first / $second") { isSame(first, second) shouldBe false } }
    }
}
