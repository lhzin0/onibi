package eu.kanade.tachiyomi.ui.library.display

import android.content.Context
import android.util.AttributeSet
import eu.kanade.tachiyomi.databinding.LibraryBadgesLayoutBinding
import eu.kanade.tachiyomi.util.bindToPreference
import eu.kanade.tachiyomi.widget.BaseLibraryDisplayView
import eu.kanade.tachiyomi.widget.bindToPreference
import yokai.i18n.MR
import yokai.util.lang.getString

class LibraryBadgesView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    BaseLibraryDisplayView<LibraryBadgesLayoutBinding>(context, attrs) {

    override fun inflateBinding() = LibraryBadgesLayoutBinding.bind(this)
    override fun initGeneralPreferences() {
        binding.unreadBadgeGroup.filterTitle.text = context.getString(MR.strings.unread_badge)
        binding.unreadBadgeGroup.filterChips.bindToPreference(
            preferences.unreadBadgeType(),
            listOf(MR.strings.unread_badge_none, MR.strings.unread_badge_mark, MR.strings.unread_badge_count)
                .map { context.getString(it) },
        ) {
            controller?.presenter?.requestUnreadBadgesUpdate()
        }
        binding.hideReading.bindToPreference(preferences.hideStartReadingButton())
        binding.downloadBadge.bindToPreference(preferences.downloadBadge()) {
            controller?.presenter?.requestDownloadBadgesUpdate()
        }
        binding.languageBadge.bindToPreference(preferences.languageBadge()) {
            controller?.presenter?.requestLanguageBadgesUpdate()
        }
        binding.showNumberOfItems.bindToPreference(preferences.categoryNumberOfItems())
    }
}
