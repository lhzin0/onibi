package eu.kanade.tachiyomi.ui.migration.manga.design

import android.view.View
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ItemTouchHelper
import eu.kanade.tachiyomi.databinding.MigrationSourceItemBinding
import eu.kanade.tachiyomi.source.icon
import eu.kanade.tachiyomi.source.nameBasedOnEnabledLanguages
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.base.holder.BaseFlexibleViewHolder

class MigrationSourceHolder(view: View, val adapter: MigrationSourceAdapter) :
    BaseFlexibleViewHolder(view, adapter) {

    private val binding = MigrationSourceItemBinding.bind(view)
    init {
        setDragHandleView(binding.reorder)
    }

    fun bind(source: HttpSource, sourceEnabled: Boolean) {
        binding.reorder.isInvisible = !sourceEnabled
        binding.checkbox.isChecked = sourceEnabled
        binding.order.isVisible = sourceEnabled
        binding.order.text = (flexibleAdapterPosition + 1).toString()
        binding.title.alpha = if (sourceEnabled) 1f else DISABLED_ALPHA
        binding.sourceImage.alpha = binding.title.alpha
        binding.title.text = source.nameBasedOnEnabledLanguages(adapter.enabledLanguages, adapter.extensionManager)
        // Update circle letter image.
        itemView.post {
            val icon = source.icon()
            if (icon != null) binding.sourceImage.setImageDrawable(icon)
        }
    }

    override fun onActionStateChanged(position: Int, actionState: Int) {
        super.onActionStateChanged(position, actionState)
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) binding.root.isDragged = true
    }

    /**
     * Called when an item is released.
     *
     * @param position The position of the released item.
     */
    override fun onItemReleased(position: Int) {
        super.onItemReleased(position)
        binding.root.isDragged = false
        // The list can't change while the item is still being let go of
        itemView.post { adapter.sortByUse() }
    }

    companion object {
        private const val DISABLED_ALPHA = 0.6f
    }
}
