package eu.kanade.tachiyomi.ui.reader.chapter

import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListUpdateCallback
import com.mikepenz.fastadapter.FastAdapter
import com.mikepenz.fastadapter.IAdapterNotifier

/**
 * Tells the list which of its rows changed. Making all of them again holds up the screen, right when a chapter opens
 */
class ReaderChapterDiff(
    private val old: List<ReaderChapterItem>,
    private val new: List<ReaderChapterItem>,
) : DiffUtil.Callback(), IAdapterNotifier {

    override fun getOldListSize() = old.size

    override fun getNewListSize() = new.size

    override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int) =
        old[oldItemPosition].identifier == new[newItemPosition].identifier

    override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int) =
        old[oldItemPosition].looksLike(new[newItemPosition])

    /** Anything but null keeps the row that's there, instead of making another one to fade to */
    override fun getChangePayload(oldItemPosition: Int, newItemPosition: Int): Any = Unit

    override fun notify(
        fastAdapter: FastAdapter<*>,
        newItemsCount: Int,
        previousItemsCount: Int,
        itemsBeforeThisAdapter: Int,
    ): Boolean {
        DiffUtil.calculateDiff(this, false).dispatchUpdatesTo(
            object : ListUpdateCallback {
                override fun onInserted(position: Int, count: Int) =
                    fastAdapter.notifyAdapterItemRangeInserted(itemsBeforeThisAdapter + position, count)

                override fun onRemoved(position: Int, count: Int) =
                    fastAdapter.notifyAdapterItemRangeRemoved(itemsBeforeThisAdapter + position, count)

                override fun onMoved(fromPosition: Int, toPosition: Int) =
                    fastAdapter.notifyAdapterItemMoved(
                        itemsBeforeThisAdapter + fromPosition,
                        itemsBeforeThisAdapter + toPosition,
                    )

                override fun onChanged(position: Int, count: Int, payload: Any?) =
                    fastAdapter.notifyAdapterItemRangeChanged(itemsBeforeThisAdapter + position, count, payload)
            },
        )
        return true
    }
}
