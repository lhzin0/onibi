package eu.kanade.tachiyomi.ui.recents

import android.text.format.DateUtils
import android.view.View
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.transition.ChangeBounds
import androidx.transition.Fade
import androidx.transition.TransitionManager
import androidx.transition.TransitionSet
import eu.davidea.flexibleadapter.items.IFlexible
import eu.kanade.tachiyomi.core.preference.Preference
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.ChapterHistory
import eu.kanade.tachiyomi.data.library.LibraryCheck
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.data.preference.changesIn
import eu.kanade.tachiyomi.ui.manga.chapter.BaseChapterAdapter
import eu.kanade.tachiyomi.util.system.timeOrSpanInSentence
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy
import yokai.domain.libraryUpdateError.LibraryUpdateErrorRepository
import yokai.domain.recents.RecentsPreferences
import yokai.domain.ui.UiPreferences
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.*

class RecentMangaAdapter(val delegate: RecentsInterface) :
    BaseChapterAdapter<IFlexible<*>>(delegate) {

    val preferences: PreferencesHelper by injectLazy()
    val uiPreferences: UiPreferences by injectLazy()
    val recentsPreferences: RecentsPreferences by injectLazy()

    var showDownloads = recentsPreferences.showRecentsDownloads().get()
    var showRemoveHistory = recentsPreferences.showRecentsRemHistory().get()
    var showTitleFirst = recentsPreferences.showTitleFirstInRecents().get()
    var showUpdatedTime = preferences.showUpdatedTime().get()
    var uniformCovers = uiPreferences.uniformGrid().get()
    var showOutline = uiPreferences.outlineOnCovers().get()
    var sortByFetched = preferences.sortFetchedTime().get()
    var lastUpdatedTime = preferences.libraryUpdateLastTimestamp().get()

    /** How many titles failed to update or migrate */
    var problemCount = 0
        private set

    /** Null when there's nothing to tell besides [lastUpdatedTime] */
    var libraryCheck: LibraryCheck? = null
        private set
    private var collapseGroupedUpdates = preferences.collapseGroupedUpdates().get()
    private var collapseGroupedHistory = preferences.collapseGroupedHistory().get()
    val collapseGrouped: Boolean
        get() = if (viewType.isHistory) {
            collapseGroupedHistory
        } else {
            collapseGroupedUpdates
        }

    val viewType: RecentsViewType
        get() = delegate.getViewType()

    val decimalFormat = DecimalFormat(
        "#.###",
        DecimalFormatSymbols()
            .apply { decimalSeparator = '.' },
    )
    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    /** Formatting a date is the slowest part of showing a row. Until the day changes, one from before today is the same */
    private val updatedTexts = HashMap<Long, String>()
    private var updatedTextsDay = LocalDate.now()

    fun updatedText(date: Long): String {
        val context = recyclerView.context
        if (date == 0L || DateUtils.isToday(date)) return date.timeOrSpanInSentence(context)
        val today = LocalDate.now()
        if (today != updatedTextsDay) {
            updatedTexts.clear()
            updatedTextsDay = today
        }
        return updatedTexts.getOrPut(date) { date.timeOrSpanInSentence(context) }
    }

    init {
        setDisplayHeadersAtStartUp(true)
    }

    /**
     * Give headers and chapter rows disjoint stable-id ranges. FlexibleAdapter's
     * default stable id is the item's hashCode(); RecentMangaHeaderItem hashes
     * to small ints (0..2) that collide with chapter rows whose id hashes into the same
     * range, crashing RecyclerView with "Two different ViewHolders have the same stable ID".
     */
    override fun getItemId(position: Int): Long {
        return when (val item = getItem(position)) {
            is RecentMangaHeaderItem -> HEADER_ID_BASE - item.recentsType
            is DateItem -> DATE_ID_BASE - item.date.time
            is RecentMangaItem -> item.chapter.id ?: RecyclerView.NO_ID
            else -> RecyclerView.NO_ID
        }
    }

    override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
        super.onViewAttachedToWindow(holder)
        (holder as? RecentMangaHolder)?.catchUp()
    }

    fun setPreferenceFlows() {
        recentsPreferences.showRecentsDownloads().register { showDownloads = it }
        recentsPreferences.showRecentsRemHistory().register { showRemoveHistory = it }
        recentsPreferences.showTitleFirstInRecents().register { showTitleFirst = it }
        preferences.showUpdatedTime().register { showUpdatedTime = it }
        uiPreferences.uniformGrid().register { uniformCovers = it }
        preferences.collapseGroupedUpdates().register { collapseGroupedUpdates = it }
        preferences.collapseGroupedHistory().register { collapseGroupedHistory = it }
        preferences.sortFetchedTime().changesIn(delegate.scope()) { sortByFetched = it }
        uiPreferences.outlineOnCovers().register(false) {
            showOutline = it
            (0 until itemCount).forEach { i ->
                (recyclerView.findViewHolderForAdapterPosition(i) as? RecentMangaHolder)?.updateCards()
            }
        }
        preferences.libraryUpdateLastTimestamp().changesIn(delegate.scope()) {
            lastUpdatedTime = it
            showLibraryCheck()
        }
        Injekt.get<LibraryUpdateErrorRepository>().subscribeCount()
            .onEach {
                problemCount = it
                showLibraryCheck()
            }
            .launchIn(delegate.scope())
        LibraryUpdateJob.checkFlow
            .onEach {
                val doneAgo = (it as? LibraryCheck.Done)?.let { check -> System.currentTimeMillis() - check.time } ?: 0L
                libraryCheck = it.takeIf { doneAgo < DONE_SHOWN_FOR }
                showLibraryCheck()
                if (libraryCheck is LibraryCheck.Done) hideDoneCheck(DONE_SHOWN_FOR - doneAgo)
            }
            .launchIn(delegate.scope())
    }

    /** The result says "just now", so it gives way to the time of the check */
    private fun hideDoneCheck(delayMillis: Long) {
        val check = libraryCheck
        delegate.scope().launch {
            delay(delayMillis)
            if (libraryCheck !== check) return@launch
            libraryCheck = null
            showLibraryCheck()
        }
    }

    /** Without notifying of a change, which would fade the row on every step */
    private fun showLibraryCheck() {
        (recyclerView?.findViewHolderForAdapterPosition(0) as? DateItem.Holder)?.bindCheck(isSeen = true)
    }

    /** Moves the rows to their new place, instead of having them jump, after what changes right after this */
    fun glideRows() {
        val list = recyclerView?.takeIf { it.isLaidOut && it.scrollState == RecyclerView.SCROLL_STATE_IDLE } ?: return
        val transition = TransitionSet().addTransition(ChangeBounds()).addTransition(Fade())
        transition.duration = list.resources.getInteger(android.R.integer.config_shortAnimTime).toLong()
        TransitionManager.beginDelayedTransition(list, transition)
    }

    fun getItemByChapterId(id: Long): RecentMangaItem? {
        return currentItems.find {
            val item = (it as? RecentMangaItem) ?: return@find false
            return@find id == item.chapter.id || id in item.mch.extraChapters.map { ch -> ch.id }
        } as? RecentMangaItem
    }

    private fun <T> Preference<T>.register(notify: Boolean = true, onChanged: (T) -> Unit) {
        changes()
            .drop(1)
            .onEach {
                onChanged(it)
                if (notify) {
                    notifyDataSetChanged()
                }
            }
            .launchIn(delegate.scope())
    }

    interface RecentsInterface : GroupedDownloadInterface {
        fun onCoverClick(position: Int)
        fun onRemoveHistoryClicked(position: Int)
        fun onSubChapterClicked(position: Int, chapter: Chapter, view: View)
        fun updateExpandedExtraChapters(position: Int, expanded: Boolean)
        fun areExtraChaptersExpanded(position: Int): Boolean
        fun markAsRead(position: Int)
        fun markGroupAsRead(position: Int)
        fun downloadGroup(position: Int)
        fun onHeaderClicked(recentsType: Int)
        fun onStopCheckClicked()
        fun onProblemsClicked()
        fun alwaysExpanded(): Boolean
        fun scope(): CoroutineScope
        fun getViewType(): RecentsViewType
        fun onItemLongClick(position: Int, chapter: ChapterHistory): Boolean
    }

    override fun onItemSwiped(position: Int, direction: Int) {
        super.onItemSwiped(position, direction)
        when (direction) {
            ItemTouchHelper.LEFT -> delegate.markAsRead(position)
            ItemTouchHelper.RIGHT -> delegate.markAsRead(position)
        }
    }

    enum class ShowRecentsDLs {
        None,
        OnlyUnread,
        OnlyDownloaded,
        UnreadOrDownloaded,
        All,
    }

    private companion object {
        // Chapter rows use their (always positive) chapter id; keep headers well
        // clear of that range and of RecyclerView.NO_ID (-1).
        const val HEADER_ID_BASE = -1000L
        const val DATE_ID_BASE = -3000L

        const val DONE_SHOWN_FOR = 60_000L
    }
}
