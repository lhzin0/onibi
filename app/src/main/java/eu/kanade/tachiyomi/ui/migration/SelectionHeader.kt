package eu.kanade.tachiyomi.ui.migration

import android.view.View
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import eu.davidea.flexibleadapter.FlexibleAdapter
import eu.davidea.flexibleadapter.items.AbstractHeaderItem
import eu.davidea.flexibleadapter.items.IFlexible
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.databinding.SourceHeaderItemBinding
import eu.kanade.tachiyomi.ui.base.holder.BaseFlexibleViewHolder
import yokai.i18n.MR
import yokai.util.lang.getString

/**
 * Item that contains the selection header.
 *
 * @param problemCount how many titles failed to update or migrate
 */
class SelectionHeader(private val problemCount: Int) : AbstractHeaderItem<SelectionHeader.Holder>() {

    /**
     * Returns the layout resource of this item.
     */
    override fun getLayoutRes(): Int {
        return R.layout.source_header_item
    }

    /**
     * Creates a new view holder for this item.
     */
    override fun createViewHolder(view: View, adapter: FlexibleAdapter<IFlexible<RecyclerView.ViewHolder>>): Holder {
        return Holder(view, adapter)
    }

    /**
     * Binds this item to the given view holder.
     */
    override fun bindViewHolder(
        adapter: FlexibleAdapter<IFlexible<RecyclerView.ViewHolder>>,
        holder: Holder,
        position: Int,
        payloads: MutableList<Any?>?,
    ) {
        holder.bind(problemCount)
    }

    class Holder(view: View, adapter: FlexibleAdapter<IFlexible<RecyclerView.ViewHolder>>) : BaseFlexibleViewHolder(
        view,
        adapter,
    ) {
        private val binding = SourceHeaderItemBinding.bind(view)

        init {
            binding.title.text = view.context.getString(MR.strings.select_a_source_then_item_to_migrate)
            binding.problemsButton.setOnClickListener { (adapter as? SourceAdapter)?.allClickListener?.onProblemsClick() }
        }

        fun bind(problemCount: Int) {
            binding.problemsButton.isVisible = problemCount > 0
            binding.problemsButton.text =
                itemView.context.getString(MR.plurals.x_titles_with_problems, problemCount, problemCount)
        }
    }

    override fun equals(other: Any?): Boolean {
        return other is SelectionHeader && other.problemCount == problemCount
    }

    override fun hashCode(): Int {
        return 0
    }
}
