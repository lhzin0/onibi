package eu.kanade.tachiyomi.widget

import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import eu.kanade.tachiyomi.R
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FirstVisiblePositionTest {

    private class Item(
        val position: Int,
        val top: Int,
        val height: Int = 100,
        /** Only of the headers of the library, whose title is below an empty space */
        val titleBottom: Int? = null,
    )

    private fun managerOf(vararg items: Item) = mockk<RecyclerView.LayoutManager> {
        val views = items.map { item ->
            mockk<View> {
                every { y } returns item.top.toFloat()
                every { bottom } returns item.top + item.height
                every { height } returns item.height
                every { findViewById<TextView>(R.id.category_title) } returns
                    item.titleBottom?.let { mockk { every { bottom } returns it } }
            }
        }
        every { childCount } returns items.size
        every { getChildAt(any()) } answers { views.getOrNull(firstArg()) }
        every { getPosition(any()) } answers { items[views.indexOf(firstArg())].position }
        every { getItemViewType(any()) } answers {
            val isHeader = items[views.indexOf(firstArg())].titleBottom != null
            if (isHeader) R.layout.library_category_header_item else R.layout.manga_grid_item
        }
    }

    @Test
    fun `items behind the toolbar are left out`() {
        val manager = managerOf(Item(4, top = -80), Item(5, top = 20), Item(6, top = 120))

        assertEquals(5, manager.getFirstPos(null, 50))
        assertEquals(6, manager.getFirstCompletePos(null, 50))
    }

    @Test
    fun `the lowest position wins, whatever the order of the views`() {
        val manager = managerOf(Item(9, top = 200), Item(7, top = 100), Item(8, top = 150))

        assertEquals(7, manager.getFirstPos(null, 50))
        assertEquals(7, manager.getFirstCompletePos(null, 50))
    }

    @Test
    fun `items without height or being removed don't count`() {
        val manager = managerOf(Item(RecyclerView.NO_POSITION, top = 60), Item(1, top = 60, height = 0), Item(2, top = 60))

        assertEquals(2, manager.getFirstPos(null, 50))
        assertEquals(2, manager.getFirstCompletePos(null, 50))
    }

    @Test
    fun `a header is over once its title is`() {
        val manager = managerOf(Item(3, top = -30, titleBottom = 60), Item(4, top = 70))

        assertEquals(4, manager.getFirstPos(null, 50))
        assertEquals(3, manager.getFirstPos(null, 30))
    }

    @Test
    fun `an empty list has no first item`() {
        val manager = managerOf()

        assertEquals(RecyclerView.NO_POSITION, manager.getFirstPos(null, 50))
        assertEquals(RecyclerView.NO_POSITION, manager.getFirstCompletePos(null, 50))
    }
}
