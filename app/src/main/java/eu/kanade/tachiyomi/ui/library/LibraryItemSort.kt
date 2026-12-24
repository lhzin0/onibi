package eu.kanade.tachiyomi.ui.library

import eu.kanade.tachiyomi.data.database.models.Category
import eu.kanade.tachiyomi.data.database.models.LibraryManga
import eu.kanade.tachiyomi.util.lang.removeArticles

/**
 * The items of [category] in the order it asks for, with the titles in alphabetical order whenever that leaves a tie.
 *
 * An item is compared many times while sorting, so what takes longer to read is only read once for each.
 *
 * @param categoryOrder the place of each category, for when the titles go by it
 */
internal fun List<LibraryItem>.sortedFor(
    category: Category,
    categoryOrder: Map<Int?, Int>,
    removeArticles: Boolean,
): List<LibraryItem> {
    if (size < 2) return this
    val byTitle = Comparator<SortEntry> { a, b -> a.title.compareTo(b.title, true) }
    val byCategory = category.comparator(categoryOrder, byTitle)
    val places = category.mangaOrder.takeIf { category.mangaSort == null && it.isNotEmpty() }?.places()

    return map { item ->
        val manga = (item as? LibraryMangaItem)?.manga
        SortEntry(item, manga, places?.get(manga?.manga?.id) ?: NO_PLACE, removeArticles)
    }
        .sortedWith { a, b ->
            when {
                a.manga == null || b.manga == null -> (a.manga != null).compareTo(b.manga != null)
                else -> byCategory.compare(a, b).takeIf { it != 0 } ?: byTitle.compare(a, b)
            }
        }
        .map { it.item }
}

private class SortEntry(
    val item: LibraryItem,
    /** Null for what stands in place of the titles, which goes first */
    val manga: LibraryManga?,
    /** Where the user has dragged it to */
    val place: Int,
    private val removeArticles: Boolean,
) {
    val title by lazy(LazyThreadSafetyMode.NONE) {
        val title = manga?.manga?.title.orEmpty()
        if (removeArticles) title.removeArticles() else title
    }
}

private fun Category.comparator(categoryOrder: Map<Int?, Int>, byTitle: Comparator<SortEntry>): Comparator<SortEntry> {
    // The ones with no place yet go first
    if (mangaSort == null) return Comparator { a, b -> a.place.compareTo(b.place) }

    val isAscending = isAscending()
    val comparator = when (sortingMode() ?: LibrarySort.Title) {
        LibrarySort.Title -> byTitle

        LibrarySort.LatestChapter -> comparing { a, b -> b.latestUpdate.compareTo(a.latestUpdate) }

        LibrarySort.Unread -> comparing { a, b ->
            when {
                a.unread == b.unread -> 0

                // The ones with nothing to read go last either way
                a.unread == 0 -> if (isAscending) 1 else -1

                b.unread == 0 -> if (isAscending) -1 else 1

                else -> a.unread.compareTo(b.unread)
            }
        }

        LibrarySort.LastRead -> comparing { a, b -> b.lastRead.compareTo(a.lastRead) }

        LibrarySort.TotalChapters -> comparing { a, b -> b.totalChapters.compareTo(a.totalChapters) }

        LibrarySort.DateFetched -> comparing { a, b -> b.lastFetch.compareTo(a.lastFetch) }

        LibrarySort.DateAdded -> comparing { a, b -> b.manga.date_added.compareTo(a.manga.date_added) }

        LibrarySort.DragAndDrop -> if (isDynamic) {
            comparing { a, b -> (categoryOrder[a.category] ?: 0).compareTo(categoryOrder[b.category] ?: 0) }
        } else {
            byTitle
        }

        LibrarySort.Random -> error("There's no order to compare by")
    }
    return if (isAscending) comparator else comparator.reversed()
}

private inline fun comparing(crossinline compare: (LibraryManga, LibraryManga) -> Int) =
    Comparator<SortEntry> { a, b -> compare(a.manga!!, b.manga!!) }

private fun List<Long>.places(): Map<Long?, Int> {
    val places = HashMap<Long?, Int>(size * 2)
    forEachIndexed { index, id -> places.getOrPut(id) { index } }
    return places
}

private const val NO_PLACE = -1
