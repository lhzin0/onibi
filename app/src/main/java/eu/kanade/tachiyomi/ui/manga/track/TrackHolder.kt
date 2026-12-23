package eu.kanade.tachiyomi.ui.manga.track

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.view.View
import androidx.appcompat.widget.PopupMenu
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.database.models.customListsSet
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.databinding.TrackItemBinding
import eu.kanade.tachiyomi.ui.base.holder.BaseViewHolder
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.view.setText
import uy.kohesive.injekt.injectLazy
import yokai.i18n.MR
import yokai.util.lang.getString
import java.text.DateFormat
import android.R as AR

class TrackHolder(view: View, private val adapter: TrackAdapter) : BaseViewHolder(view) {

    private val preferences: PreferencesHelper by injectLazy()
    private val binding = TrackItemBinding.bind(view)
    private val dateFormat: DateFormat by lazy {
        preferences.dateFormat()
    }

    init {
        val listener = adapter.rowClickListener
        binding.logoContainer.setOnClickListener { listener.onLogoClick(bindingAdapterPosition) }
        binding.addTracking.setOnClickListener { listener.onTitleClick(bindingAdapterPosition) }
        binding.addTrackingPrivate.setOnClickListener { listener.onWantPrivateToggleClick(bindingAdapterPosition) }
        binding.titleContainer.setOnClickListener { listener.onTitleClick(bindingAdapterPosition) }
        binding.titleContainer.setOnLongClickListener {
            listener.onTitleLongClick(bindingAdapterPosition)
            true
        }
        binding.trackMenu.setOnClickListener { showMenu(listener) }
        binding.statusContainer.setOnClickListener { listener.onStatusClick(bindingAdapterPosition) }
        binding.chaptersContainer.setOnClickListener { listener.onChaptersClick(bindingAdapterPosition) }
        binding.scoreContainer.setOnClickListener { listener.onScoreClick(bindingAdapterPosition) }
        binding.startContainer.setOnClickListener { listener.onStartDateClick(it, bindingAdapterPosition) }
        binding.finishContainer.setOnClickListener { listener.onFinishDateClick(it, bindingAdapterPosition) }
        binding.listsContainer.setOnClickListener { listener.onCustomListsClick(bindingAdapterPosition) }
    }

    private var isPrivate: Boolean? = null

    private fun showMenu(listener: TrackAdapter.OnClickListener) {
        val context = itemView.context
        PopupMenu(context, binding.trackMenu).apply {
            menu.add(context.getString(MR.strings.open_in_browser)).setOnMenuItemClickListener {
                listener.onLogoClick(bindingAdapterPosition)
                true
            }
            isPrivate?.let { isPrivate ->
                menu.add(context.getString(MR.strings.track_privately)).apply {
                    isCheckable = true
                    isChecked = isPrivate
                }.setOnMenuItemClickListener {
                    listener.onTogglePrivateClick(bindingAdapterPosition)
                    true
                }
            }
            menu.add(context.getString(MR.strings.remove_tracking)).setOnMenuItemClickListener {
                listener.onRemoveClick(bindingAdapterPosition)
                true
            }
        }.show()
    }

    @SuppressLint("SetTextI18n")
    fun bind(item: TrackItem) {
        val track = item.track
        binding.trackLogo.setImageResource(item.service.getLogo())
        val bgColor = ColorUtils.setAlphaComponent(item.service.getLogoColor(), 255)
        binding.logoContainer.setCardBackgroundColor(bgColor)
        val serviceName = binding.trackLogo.context.getString(item.service.nameRes())
        binding.trackLogo.contentDescription = serviceName
        binding.serviceName.text = serviceName
        binding.trackMenu.isVisible = track != null
        binding.subTrackingLayout.isVisible = track != null
        isPrivate = track?.private.takeIf { item.service.supportsPrivateTracking }
        binding.addTracking.isVisible = track == null
        binding.addTrackingPrivate.isVisible = track == null && item.service.supportsPrivateTracking
        binding.addTrackingPrivate.setImageResource(
            if (item.wantPrivate) R.drawable.ic_eye_off_24dp else R.drawable.ic_eye_24dp,
        )
        adapter.accentColor?.let {
            binding.addTracking.setTextColor(it)
            binding.addTracking.iconTint = ColorStateList.valueOf(it)
            binding.addTracking.backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(it, 41))
        }
        binding.trackTitle.text = track?.title ?: itemView.context.getString(
            if (item.wantPrivate) MR.strings.track_will_be_private else MR.strings.track_not_added,
        )
        if (track != null) {
            with(binding.trackChapters) {
                text = when {
                    track.total_chapters > 0L && track.last_chapter_read.toLong() == track.total_chapters -> context.getString(
                        MR.strings.all_chapters_read,
                    )

                    track.total_chapters > 0L -> context.getString(
                        MR.strings.x_of_y,
                        track.last_chapter_read.toInt(),
                        track.total_chapters,
                    )

                    track.last_chapter_read > 0 -> track.last_chapter_read.toInt().toString()

                    else -> context.getString(MR.strings.not_started)
                }
                setTextColor(enabledTextColor(true))
            }
            val status = item.service.getStatus(track.status)
            with(binding.trackStatus) {
                if (status.isEmpty()) {
                    setText(MR.strings.unknown_status)
                } else {
                    text = item.service.getStatus(track.status)
                }
                setTextColor(enabledTextColor(status.isNotEmpty()))
            }
            val supportsScoring = item.service.getScoreList().isNotEmpty()
            if (supportsScoring) {
                with(binding.trackScore) {
                    text = if (track.score == 0f) NOT_SET else item.service.displayScore(track)
                    setTextColor(enabledTextColor(track.score != 0f))
                }
            }
            binding.scoreContainer.isVisible = supportsScoring

            binding.secondRow.isVisible = item.service.supportsReadingDates || item.service.supportsCustomLists
            binding.startContainer.isVisible = item.service.supportsReadingDates
            binding.finishContainer.isVisible = item.service.supportsReadingDates
            if (item.service.supportsReadingDates) {
                with(binding.trackStartDate) {
                    text =
                        if (track.started_reading_date != 0L) {
                            dateFormat.format(track.started_reading_date)
                        } else {
                            NOT_SET
                        }
                    setTextColor(enabledTextColor(track.started_reading_date != 0L))
                }
                with(binding.trackFinishDate) {
                    text =
                        if (track.finished_reading_date != 0L) {
                            dateFormat.format(track.finished_reading_date)
                        } else {
                            NOT_SET
                        }
                    setTextColor(enabledTextColor(track.finished_reading_date != 0L))
                }
            }

            binding.listsContainer.isVisible = item.service.supportsCustomLists
            if (item.service.supportsCustomLists) {
                val lists = track.customListsSet()
                with(binding.trackCustomLists) {
                    text = if (lists.isNotEmpty()) {
                        lists.joinToString(", ")
                    } else {
                        NOT_SET
                    }
                    setTextColor(enabledTextColor(lists.isNotEmpty()))
                }
            }
        }
    }

    fun enabledTextColor(enabled: Boolean): Int {
        return binding.root.context.getResourceColor(
            if (enabled) {
                AR.attr.textColorPrimary
            } else {
                AR.attr.textColorHint
            },
        )
    }

    fun setProgress(enabled: Boolean) {
        binding.progress.isVisible = enabled
        binding.trackLogo.isVisible = !enabled
    }

    private companion object {
        const val NOT_SET = "–"
    }
}
