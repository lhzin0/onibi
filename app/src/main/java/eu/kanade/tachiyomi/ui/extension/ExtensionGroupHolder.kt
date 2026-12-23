package eu.kanade.tachiyomi.ui.extension

import android.annotation.SuppressLint
import android.view.View
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import eu.davidea.flexibleadapter.FlexibleAdapter
import eu.davidea.flexibleadapter.items.IFlexible
import eu.kanade.tachiyomi.databinding.ExtensionCardHeaderBinding
import eu.kanade.tachiyomi.extension.model.InstalledExtensionsOrder
import eu.kanade.tachiyomi.ui.base.holder.BaseFlexibleViewHolder
import eu.kanade.tachiyomi.util.view.setText
import yokai.i18n.MR

class ExtensionGroupHolder(view: View, adapter: FlexibleAdapter<IFlexible<RecyclerView.ViewHolder>>) :
    BaseFlexibleViewHolder(view, adapter) {

    private val binding = ExtensionCardHeaderBinding.bind(view)

    private var canTrustAll = false

    init {
        binding.extButton.setOnClickListener {
            val listener = (adapter as? ExtensionAdapter)?.listener ?: return@setOnClickListener
            if (canTrustAll) listener.onTrustAllClicked() else listener.onUpdateAllClicked(bindingAdapterPosition)
        }
        binding.extSort.setOnClickListener {
            (adapter as? ExtensionAdapter)?.listener?.onExtSortClicked(binding.extSort, bindingAdapterPosition)
        }
    }

    @SuppressLint("SetTextI18n")
    fun bind(item: ExtensionGroupItem) {
        binding.title.text = item.name
        canTrustAll = item.canTrustAll
        binding.extButton.setText(if (canTrustAll) MR.strings.trust_all else MR.strings.update_all)
        binding.extButton.isVisible = canTrustAll || item.canUpdate != null
        binding.extButton.isEnabled = canTrustAll || item.canUpdate == true
        binding.extSort.isVisible = item.installedSorting != null
        binding.extSort.setText(InstalledExtensionsOrder.fromValue(item.installedSorting ?: 0).nameRes)
        binding.extSort.post {
        }
    }
}
