package eu.kanade.tachiyomi.ui.source

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.view.View
import android.widget.ImageView
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.databinding.SourceItemBinding
import eu.kanade.tachiyomi.databinding.SourcePinnedItemBinding
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.LocalSource
import eu.kanade.tachiyomi.source.icon
import eu.kanade.tachiyomi.source.includeLangInName
import eu.kanade.tachiyomi.ui.base.holder.BaseFlexibleViewHolder
import eu.kanade.tachiyomi.util.system.LocaleHelper
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.launchUI
import eu.kanade.tachiyomi.util.system.withIOContext
import eu.kanade.tachiyomi.util.view.compatToolTipText
import kotlinx.coroutines.Job
import yokai.i18n.MR
import yokai.util.lang.getString
import android.R as AR

class SourceHolder(view: View, val adapter: SourceAdapter) :
    BaseFlexibleViewHolder(view, adapter) {

    val binding = SourceItemBinding.bind(view)
    private var iconJob: Job? = null

    init {
        binding.sourcePin.setOnClickListener {
            adapter.sourceListener.onPinClick(flexibleAdapterPosition)
        }
        binding.sourceLatest.setOnClickListener {
            adapter.sourceListener.onLatestClick(flexibleAdapterPosition)
        }
    }

    fun bind(item: SourceItem) {
        val source = item.source
        // setCardEdges(item)

        val isPinned = item.isPinned == true
        binding.title.text = source.name
        binding.lang.isVisible = source.id != LocalSource.ID
        binding.lang.text = LocaleHelper.getSourceDisplayName(source.lang, itemView.context)

        binding.sourcePin.apply {
            imageTintList = ColorStateList.valueOf(
                context.getResourceColor(
                    if (isPinned) {
                        R.attr.colorSecondary
                    } else {
                        AR.attr.textColorSecondary
                    },
                ),
            )
            compatToolTipText = context.getString(if (isPinned) MR.strings.unpin else MR.strings.pin)
            setImageResource(
                if (isPinned) {
                    R.drawable.ic_pin_24dp
                } else {
                    R.drawable.ic_pin_outline_24dp
                },
            )
        }

        iconJob?.cancel()
        iconJob = binding.sourceImage.showIconOf(source, adapter.extensionManager)

        binding.sourceLatest.isVisible = source.supportsLatest
    }

    override fun getFrontView(): View {
        return binding.card
    }

    override fun getRearStartView(): View {
        return binding.startView
    }

    override fun getRearEndView(): View {
        return binding.endView
    }
}

/** One of the pinned ones, as a tile. The rest of what can be done with it is in its menu */
class PinnedSourceHolder(view: View, val adapter: SourceAdapter) :
    BaseFlexibleViewHolder(view, adapter) {

    private val binding = SourcePinnedItemBinding.bind(view)
    private var iconJob: Job? = null
    private var supportsLatest = false

    fun bind(item: SourceItem) {
        val source = item.source
        supportsLatest = source.supportsLatest
        val showLanguage = source.includeLangInName(adapter.enabledLanguages, adapter.extensionManager)
        binding.title.text = if (showLanguage) source.toString() else source.name
        iconJob?.cancel()
        iconJob = binding.sourceImage.showIconOf(source, adapter.extensionManager)
    }

    // The menu replaces what the adapter would do, which is to drag or select the item
    @SuppressLint("MissingSuperCall")
    override fun onLongClick(view: View): Boolean {
        PopupMenu(view.context, view).apply {
            if (supportsLatest) {
                menu.add(view.context.getString(MR.strings.latest)).setOnMenuItemClickListener {
                    adapter.sourceListener.onLatestClick(flexibleAdapterPosition)
                    true
                }
            }
            menu.add(view.context.getString(MR.strings.unpin)).setOnMenuItemClickListener {
                adapter.sourceListener.onPinClick(flexibleAdapterPosition)
                true
            }
        }.show()
        return true
    }
}

fun ImageView.showIconOf(source: CatalogueSource, extensionManager: ExtensionManager): Job? {
    val loadedIcon = extensionManager.getLoadedAppIconForSource(source)
    when {
        source.id == LocalSource.ID -> setImageResource(R.mipmap.ic_local_source)

        loadedIcon != null -> setImageDrawable(loadedIcon)

        else -> {
            setImageDrawable(null)
            return launchUI {
                val icon = withIOContext { source.icon() }
                setImageDrawable(icon)
            }
        }
    }
    return null
}
