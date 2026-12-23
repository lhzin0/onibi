package eu.kanade.tachiyomi.ui.security

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class CategoryLockTest {

    @Test
    fun `a locked category is closed until it's opened`() {
        closedCategories(locked = setOf("2", "5"), opened = emptySet()) shouldBe setOf(2, 5)
        closedCategories(locked = setOf("2", "5"), opened = setOf(5)) shouldBe setOf(2)
    }

    @Test
    fun `opening a category that isn't locked changes nothing`() {
        closedCategories(locked = setOf("2"), opened = setOf(3)) shouldBe setOf(2)
        closedCategories(locked = emptySet(), opened = setOf(3)) shouldBe emptySet()
    }
}
