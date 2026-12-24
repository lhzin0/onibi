package yokai.domain.category

import eu.kanade.tachiyomi.data.database.models.Category
import kotlinx.coroutines.flow.Flow
import yokai.domain.category.models.CategoryUpdate

interface CategoryRepository {
    suspend fun getAll(): List<Category>
    suspend fun getAllByMangaId(mangaId: Long): List<Category>

    /** Ids of the categories that each title is in, by its id. The titles in none are left out */
    suspend fun getIdsByManga(): Map<Long, Set<Int>>

    /** How many titles of the library are in each category, by its id. The empty ones are left out */
    suspend fun getTitleCounts(): Map<Long, Long>

    /** Ids of the titles that are in these categories and in no other */
    suspend fun getTitlesOnlyIn(categoryIds: Collection<Long>): List<Long>

    fun getAllAsFlow(): Flow<List<Category>>
    suspend fun insert(category: Category): Long?
    suspend fun insertBulk(categories: List<Category>)
    suspend fun update(update: CategoryUpdate): Boolean
    suspend fun updateAll(updates: List<CategoryUpdate>): Boolean
    suspend fun delete(id: Long)
}
