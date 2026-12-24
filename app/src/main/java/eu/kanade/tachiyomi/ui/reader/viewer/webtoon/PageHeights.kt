package eu.kanade.tachiyomi.ui.reader.viewer.webtoon

import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import java.util.WeakHashMap

/**
 * How tall each page was the last time it was shown, so that one that loads again takes the same room
 * right away, instead of moving the ones being read once it's ready.
 */
class PageHeights {

    private val sizes = WeakHashMap<ReaderPage, Size>()

    fun remember(page: ReaderPage, width: Int, height: Int) {
        if (width > 0 && height > 0) sizes[page] = Size(width, height)
    }

    /** Null if the page wasn't shown yet, or not in this [width] */
    fun of(page: ReaderPage, width: Int): Int? = sizes[page]?.takeIf { it.width == width }?.height

    private class Size(val width: Int, val height: Int)
}
