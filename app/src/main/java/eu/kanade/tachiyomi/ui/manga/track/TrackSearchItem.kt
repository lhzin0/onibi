package eu.kanade.tachiyomi.ui.manga.track

import android.view.View
import androidx.core.view.isVisible
import coil3.dispose
import coil3.load
import coil3.request.allowHardware
import com.mikepenz.fastadapter.FastAdapter
import com.mikepenz.fastadapter.items.AbstractItem
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.track.model.TrackSearch
import eu.kanade.tachiyomi.databinding.TrackSearchItemBinding
import java.util.Locale

class TrackSearchItem(val trackSearch: TrackSearch) : AbstractItem<TrackSearchItem.ViewHolder>() {

    /** defines the type defining this item. must be unique. preferably an id */
    override val type: Int = R.id.track_search_cover

    /**
     * Returns the layout resource for this item.
     */
    override val layoutRes: Int = R.layout.track_search_item
    override var identifier = trackSearch.media_id

    override fun getViewHolder(v: View): ViewHolder {
        return ViewHolder(v)
    }

    class ViewHolder(view: View) : FastAdapter.ViewHolder<TrackSearchItem>(view) {

        val binding = TrackSearchItemBinding.bind(view)

        override fun bindView(item: TrackSearchItem, payloads: List<Any>) {
            val track = item.trackSearch
            binding.checkbox.isVisible = item.isSelected
            binding.trackSearchTitle.text = track.title
            binding.trackSearchSummary.text = track.summary
            binding.trackSearchSummary.isVisible = track.summary.isNotBlank()
            binding.trackSearchCover.dispose()
            if (track.cover_url.isNotEmpty()) {
                binding.trackSearchCover.load(track.cover_url) {
                    allowHardware(false)
                }
            }

            binding.trackSearchInfo.text = listOf(
                track.publishing_type,
                track.start_date.take(YEAR_LENGTH),
                track.publishing_status,
                if (track.score > 0f) track.score.toString().removeSuffix(".0") else "",
            )
                .filter { it.isNotBlank() }
                .joinToString(" · ") { info ->
                    info.replace('_', ' ').lowercase().replaceFirstChar { it.titlecase(Locale.getDefault()) }
                }
            binding.trackSearchInfo.isVisible = binding.trackSearchInfo.text.isNotEmpty()
        }

        override fun unbindView(item: TrackSearchItem) {
        }
    }

    private companion object {
        const val YEAR_LENGTH = 4
    }
}
