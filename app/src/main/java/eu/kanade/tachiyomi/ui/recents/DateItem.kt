package eu.kanade.tachiyomi.ui.recents

import android.text.format.DateUtils
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import eu.davidea.flexibleadapter.FlexibleAdapter
import eu.davidea.flexibleadapter.items.AbstractHeaderItem
import eu.davidea.flexibleadapter.items.IFlexible
import eu.davidea.viewholders.FlexibleViewHolder
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.library.LibraryCheck
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.timeSpanFromNow
import yokai.i18n.MR
import yokai.util.lang.getString
import java.util.*
import android.R as AR

class DateItem(val date: Date) : AbstractHeaderItem<DateItem.Holder>() {

    override fun getLayoutRes(): Int {
        return R.layout.recent_chapters_section_item
    }

    override fun createViewHolder(view: View, adapter: FlexibleAdapter<IFlexible<RecyclerView.ViewHolder>>): Holder {
        return Holder(view, adapter as RecentMangaAdapter)
    }

    override fun bindViewHolder(adapter: FlexibleAdapter<IFlexible<RecyclerView.ViewHolder>>, holder: Holder, position: Int, payloads: MutableList<Any?>?) {
        holder.bind(this)
    }

    override fun isSwipeable(): Boolean {
        return false
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other is DateItem) {
            return date == other.date
        }
        return false
    }

    override fun hashCode(): Int {
        return date.hashCode()
    }

    class Holder(view: View, val adapter: RecentMangaAdapter) : FlexibleViewHolder(view, adapter, true) {

        private val now = Date().time

        private val sectionText: TextView = view.findViewById(R.id.section_text)
        private val checkRow: View = view.findViewById(R.id.check_row)
        private val lastUpdatedText: TextView = view.findViewById(R.id.last_updated_text)
        private val checkButton: MaterialButton = view.findViewById(R.id.check_button)
        private val checkProgress: LinearProgressIndicator = view.findViewById(R.id.check_progress)

        init {
            checkButton.setOnClickListener { adapter.delegate.onCheckLibraryClicked() }
        }

        fun bind(item: DateItem) {
            sectionText.text = DateUtils.getRelativeTimeSpanString(item.date.time, now, DateUtils.DAY_IN_MILLIS)
            bindCheck()
        }

        /** Tells how the check of the library went, and offers what can be done about it */
        fun bindCheck() {
            val check = adapter.libraryCheck
            checkRow.isVisible = bindingAdapterPosition == 0 && adapter.viewType.isUpdates &&
                (adapter.lastUpdatedTime > 0L || check != null)
            checkProgress.isVisible = checkRow.isVisible && check is LibraryCheck.Running
            // The button has room of its own above the text
            itemView.updatePadding(top = if (checkRow.isVisible) 0 else 16.dpToPx)
            if (!checkRow.isVisible) return
            val context = itemView.context
            lastUpdatedText.text = when (check) {
                null -> context.timeSpanFromNow(MR.strings.updates_last_update_info, adapter.lastUpdatedTime)

                is LibraryCheck.Running -> {
                    showProgress(check)
                    if (check.total == 0) {
                        context.getString(MR.strings.checking)
                    } else {
                        context.getString(MR.strings.checking_n_of_n, check.done + 1, check.total)
                    }
                }

                is LibraryCheck.Done -> if (check.newChapters == 0) {
                    context.getString(MR.strings.no_new_chapters_now)
                } else {
                    context.getString(MR.plurals.x_new_chapters_now, check.newChapters, check.newChapters)
                }

                is LibraryCheck.Failed -> context.getString(
                    if (check.isOffline) MR.strings.no_internet else MR.strings.couldnt_check_library,
                )
            }
            lastUpdatedText.setTextColor(
                context.getResourceColor(
                    if (check is LibraryCheck.Failed) androidx.appcompat.R.attr.colorError else AR.attr.textColorSecondary,
                ),
            )
            checkButton.text = context.getString(
                when (check) {
                    is LibraryCheck.Running -> MR.strings.stop
                    is LibraryCheck.Failed -> MR.strings.try_again
                    else -> MR.strings.check
                },
            )
        }

        private fun showProgress(check: LibraryCheck.Running) {
            val isIndeterminate = check.total == 0
            if (checkProgress.isIndeterminate != isIndeterminate) {
                // It can't change while it can be seen
                checkProgress.isVisible = false
                checkProgress.isIndeterminate = isIndeterminate
                checkProgress.isVisible = true
            }
            if (isIndeterminate) return
            checkProgress.max = check.total
            checkProgress.setProgressCompat(check.done, true)
        }

        override fun onLongClick(view: View?): Boolean {
            super.onLongClick(view)
            return false
        }
    }
}
