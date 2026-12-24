package eu.kanade.tachiyomi.ui.library

import eu.kanade.tachiyomi.data.database.models.Category
import eu.kanade.tachiyomi.data.database.models.LibraryManga
import eu.kanade.tachiyomi.data.database.models.MangaImpl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LibraryItemSortTest {

    private val category = Category.create("Reading").apply { id = 1 }
    private val header = LibraryHeaderItem({ category }, 1)

    private fun item(
        id: Long,
        title: String,
        unread: Int = 0,
        lastRead: Long = 0,
        latestUpdate: Long = 0,
        totalChapters: Int = 0,
        lastFetch: Long = 0,
        dateAdded: Long = 0,
        category: Int = 1,
    ): LibraryItem {
        val manga = MangaImpl(id).apply {
            this.title = title
            date_added = dateAdded
        }
        return LibraryMangaItem(
            LibraryManga(
                manga,
                unread = unread,
                category = category,
                totalChapters = totalChapters,
                latestUpdate = latestUpdate,
                lastRead = lastRead,
                lastFetch = lastFetch,
            ),
            header,
            null,
        )
    }

    private fun List<LibraryItem>.titlesBy(
        sort: LibrarySort,
        isAscending: Boolean = true,
        categoryOrder: Map<Int?, Int> = emptyMap(),
        removeArticles: Boolean = false,
    ): List<String> {
        category.mangaSort = if (isAscending) sort.categoryValue else sort.categoryValueDescending
        return sortedFor(category, categoryOrder, removeArticles).titles()
    }

    private fun List<LibraryItem>.titles() =
        map { (it as? LibraryMangaItem)?.manga?.manga?.title ?: "(placeholder)" }

    @Test
    fun `titles go in alphabetical order, whatever their case`() {
        val items = listOf(item(1, "berserk"), item(2, "Akira"), item(3, "Claymore"))
        assertEquals(listOf("Akira", "berserk", "Claymore"), items.titlesBy(LibrarySort.Title))
        assertEquals(listOf("Claymore", "berserk", "Akira"), items.titlesBy(LibrarySort.Title, isAscending = false))
    }

    @Test
    fun `articles only count when the user wants them to`() {
        val items = listOf(item(1, "The Beginning"), item(2, "Claymore"), item(3, "An Akira"))
        assertEquals(listOf("An Akira", "Claymore", "The Beginning"), items.titlesBy(LibrarySort.Title))
        assertEquals(
            listOf("An Akira", "The Beginning", "Claymore"),
            items.titlesBy(LibrarySort.Title, removeArticles = true),
        )
    }

    @Test
    fun `the most recent goes first, and ties go by title either way`() {
        val items = listOf(item(1, "b", lastRead = 5), item(2, "c", lastRead = 9), item(3, "a", lastRead = 5))
        assertEquals(listOf("c", "a", "b"), items.titlesBy(LibrarySort.LastRead))
        assertEquals(listOf("a", "b", "c"), items.titlesBy(LibrarySort.LastRead, isAscending = false))
    }

    @Test
    fun `titles with nothing to read go last either way`() {
        val items = listOf(item(1, "a"), item(2, "b", unread = 7), item(3, "c", unread = 2))
        assertEquals(listOf("c", "b", "a"), items.titlesBy(LibrarySort.Unread))
        assertEquals(listOf("b", "c", "a"), items.titlesBy(LibrarySort.Unread, isAscending = false))
    }

    @Test
    fun `each of the other numbers has its own order`() {
        val items = listOf(
            item(1, "a", latestUpdate = 1, totalChapters = 3, lastFetch = 2, dateAdded = 2),
            item(2, "b", latestUpdate = 2, totalChapters = 1, lastFetch = 3, dateAdded = 1),
            item(3, "c", latestUpdate = 3, totalChapters = 2, lastFetch = 1, dateAdded = 3),
        )
        assertEquals(listOf("c", "b", "a"), items.titlesBy(LibrarySort.LatestChapter))
        assertEquals(listOf("a", "c", "b"), items.titlesBy(LibrarySort.TotalChapters))
        assertEquals(listOf("b", "a", "c"), items.titlesBy(LibrarySort.DateFetched))
        assertEquals(listOf("c", "a", "b"), items.titlesBy(LibrarySort.DateAdded))
    }

    @Test
    fun `titles stay where they were dragged to, and the new ones go first`() {
        category.mangaSort = null
        category.mangaOrder = listOf(3, 1, 3, 2)
        val items = listOf(item(1, "a"), item(2, "b"), item(3, "c"), item(5, "new b"), item(4, "new a"))
        assertEquals(
            listOf("new a", "new b", "c", "a", "b"),
            items.sortedFor(category, emptyMap(), false).titles(),
        )
    }

    @Test
    fun `a dynamic category can go by the categories of the user`() {
        category.isDynamic = true
        val items = listOf(item(1, "a", category = 4), item(2, "b", category = 2), item(3, "c", category = 4))
        val order = mapOf<Int?, Int>(2 to 0, 4 to 1)
        assertEquals(listOf("b", "a", "c"), items.titlesBy(LibrarySort.DragAndDrop, categoryOrder = order))
    }

    @Test
    fun `what stands in place of the titles goes first`() {
        val items = listOf(item(1, "a"), LibraryPlaceholderItem.blank(1, header, null), item(2, "b"))
        assertEquals(listOf("(placeholder)", "a", "b"), items.titlesBy(LibrarySort.Title))
        assertEquals(listOf("(placeholder)", "b", "a"), items.titlesBy(LibrarySort.Title, isAscending = false))
    }
}
