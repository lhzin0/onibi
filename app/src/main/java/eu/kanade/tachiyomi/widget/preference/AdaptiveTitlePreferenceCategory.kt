package eu.kanade.tachiyomi.widget.preference

import android.content.Context
import android.graphics.Typeface
import android.widget.TextView
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceViewHolder
import androidx.recyclerview.widget.RecyclerView
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.dpToPx

/**
 * PreferenceCategory that hides the title placeholder layout if the title is unset
 */
class AdaptiveTitlePreferenceCategory(context: Context) : PreferenceCategory(context) {
    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        (holder.findViewById(android.R.id.title) as? TextView)?.let {
            it.setTypeface(it.typeface, Typeface.BOLD)
            it.setTextColor(context.getColorStateList(R.color.settings_secondary_text))
        }
        if (title.isNullOrBlank()) {
            holder.itemView.updateLayoutParams<RecyclerView.LayoutParams> {
                height = 0
                topMargin = 0
            }
        } else {
            holder.itemView.minimumHeight = 0
            holder.itemView.updatePadding(top = 14.dpToPx, bottom = 8.dpToPx)
        }
    }
}
