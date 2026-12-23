package eu.kanade.tachiyomi.smartsearch

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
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
