package yokai.domain.category.interactor

import yokai.domain.category.CategoryRepository

class GetCategories(
    private val categoryRepository: CategoryRepository,
) {
    suspend fun await() = categoryRepository.getAll()
    suspend fun awaitByMangaId(mangaId: Long?) = mangaId?.let { categoryRepository.getAllByMangaId(it) }.orEmpty()

    /** The categories of every title, for when most of them are needed */
    suspend fun awaitIdsByManga() = categoryRepository.getIdsByManga()
    suspend fun awaitTitleCounts() = categoryRepository.getTitleCounts()
    suspend fun awaitTitlesOnlyIn(categoryIds: Collection<Long>) = categoryRepository.getTitlesOnlyIn(categoryIds)
    fun subscribe() = categoryRepository.getAllAsFlow()
}
