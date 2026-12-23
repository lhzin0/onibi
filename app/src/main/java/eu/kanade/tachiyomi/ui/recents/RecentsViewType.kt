package eu.kanade.tachiyomi.ui.recents

import androidx.annotation.StringRes
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import yokai.i18n.MR
import yokai.util.lang.getString

enum class RecentsViewType(val mainValue: Int, val stringRes: StringResource) {
    GroupedAll(0, MR.strings.recents_all),
    UngroupedAll(1, MR.strings.recents_all),
    History(2, MR.strings.history),
    Updates(3, MR.strings.updates),
    ;

    val isAll get() = this == GroupedAll || this == UngroupedAll
    val isHistory get() = this == History
    val isUpdates get() = this == Updates

    /** Both kinds of "All" share the first tab */
    val tab get() = (mainValue - 1).coerceAtLeast(0)

    companion object {
        fun valueOf(value: Int?) = entries.find { it.mainValue == value } ?: GroupedAll

        fun allType(isGrouped: Boolean) = if (isGrouped) GroupedAll else UngroupedAll

        fun ofTab(tab: Int?, isGrouped: Boolean) = entries.find { !it.isAll && it.tab == tab } ?: allType(isGrouped)

        fun tabs(isGrouped: Boolean) = listOf(allType(isGrouped), History, Updates)
    }
}
