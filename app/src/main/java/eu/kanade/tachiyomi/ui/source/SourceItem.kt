package eu.kanade.tachiyomi.ui.source

import android.view.View
import androidx.recyclerview.widget.RecyclerView
import dev.icerock.moko.resources.compose.stringResource
import eu.davidea.flexibleadapter.FlexibleAdapter
import eu.davidea.flexibleadapter.items.AbstractSectionableItem
import eu.davidea.flexibleadapter.items.IFlexible
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.LocalSource
import eu.kanade.tachiyomi.ui.base.holder.BaseFlexibleViewHolder
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.domain.ui.UiPreferences
import yokai.i18n.MR
import yokai.util.lang.getString

/**
 * Item that contains source information.
 *
 * @param source Instance of [CatalogueSource] containing source information.
 * @param header The header for this item.
 */
class SourceItem(val source: CatalogueSource, header: LangItem? = null, val isPinned: Boolean? = null) :
    AbstractSectionableItem<BaseFlexibleViewHolder, LangItem>(header) {

    private val isTile = header?.code == SourcePresenter.PINNED_KEY

    /**
     * Returns the layout resource of this item.
     */
    override fun getLayoutRes(): Int {
        return if (isTile) R.layout.source_pinned_item else R.layout.source_item
    }

    override fun getSpanSize(spanCount: Int, position: Int): Int = if (isTile) 1 else spanCount

    override fun isSwipeable(): Boolean {
        return Injekt.get<UiPreferences>().enableSourceSwipeAction().get() && source.id != LocalSource.ID &&
            header != null &&
            !isTile &&
            header.code != SourcePresenter.LAST_USED_KEY
    }

    /**
     * Creates a new view holder for this item.
     */
    override fun createViewHolder(
        view: View,
        adapter: FlexibleAdapter<IFlexible<RecyclerView.ViewHolder>>,
    ): BaseFlexibleViewHolder {
        adapter as SourceAdapter
        return if (isTile) PinnedSourceHolder(view, adapter) else SourceHolder(view, adapter)
    }

    /**
     * Binds this item to the given view holder.
     */
    override fun bindViewHolder(
        adapter: FlexibleAdapter<IFlexible<RecyclerView.ViewHolder>>,
        holder: BaseFlexibleViewHolder,
        position: Int,
        payloads: MutableList<Any>,
    ) {
        when (holder) {
            is PinnedSourceHolder -> holder.bind(this)
            is SourceHolder -> holder.bind(this)
        }
    }

    override fun equals(other: Any?): Boolean {
        if (other is SourceItem) {
            return source.id == other.source.id &&
                header?.code == other.header?.code &&
                isPinned == other.isPinned
        }
        return false
    }

    override fun hashCode(): Int {
        var result = source.id.hashCode()
        result = 31 * result + (header?.hashCode() ?: 0)
        result = 31 * result + isPinned.hashCode()
        return result
    }
}
