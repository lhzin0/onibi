package eu.kanade.tachiyomi.ui.category

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class CategorySwitchTest {

    @Test
    fun `including a category turns the option on`() {
        categorySwitch(isIncluded = true, before = emptySet(), after = setOf("1")) shouldBe true
    }

    @Test
    fun `taking out the last one turns it off, instead of on for all of them`() {
        categorySwitch(isIncluded = false, before = setOf("1"), after = emptySet()) shouldBe false
    }

    @Test
    fun `the option for all of them stays on when only the name changes`() {
        categorySwitch(isIncluded = false, before = emptySet(), after = emptySet()) shouldBe null
        categorySwitch(isIncluded = false, before = setOf("1", "2"), after = setOf("2")) shouldBe null
    }
}
