package yokai.domain.category.interactor

import yokai.domain.category.CategoryRepository

class GetCategories(
    private val categoryRepository: CategoryRepository,
) {
    suspend fun await() = categoryRepository.getAll()
    suspend fun awaitByMangaId(mangaId: Long?) = mangaId?.let { categoryRepository.getAllByMangaId(it) }.orEmpty()
    suspend fun awaitTitleCounts() = categoryRepository.getTitleCounts()
    suspend fun awaitTitlesOnlyIn(categoryIds: Collection<Long>) = categoryRepository.getTitlesOnlyIn(categoryIds)
    fun subscribe() = categoryRepository.getAllAsFlow()
}
