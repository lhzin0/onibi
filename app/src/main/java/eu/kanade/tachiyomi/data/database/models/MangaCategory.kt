package eu.kanade.tachiyomi.data.database.models

import eu.kanade.tachiyomi.domain.manga.models.Manga

class MangaCategory {

    var id: Long? = null

    var manga_id: Long = 0

    var category_id: Int = 0

    companion object {

        fun create(manga: Manga, category: Category) = create(manga.id!!, category.id!!)

        fun create(mangaId: Long, categoryId: Int): MangaCategory {
            val mc = MangaCategory()
            mc.manga_id = mangaId
            mc.category_id = categoryId
            return mc
        }
    }
}
