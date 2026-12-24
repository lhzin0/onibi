package yokai.data.category

import eu.kanade.tachiyomi.data.database.models.Category
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import yokai.data.DatabaseHandler

class CategoryRepositoryImplTest {

    private val handler = mockk<DatabaseHandler>()

    @Test
    fun `the id of a new category is read on the connection that added it`() = runTest {
        coEvery { handler.awaitOneOrNullExecutable<Long>(any(), any()) } returns 7L

        assertEquals(7L, CategoryRepositoryImpl(handler).insert(Category.create("Reading")))
        coVerify(exactly = 1) { handler.awaitOneOrNullExecutable<Long>(true, any()) }
    }
}
