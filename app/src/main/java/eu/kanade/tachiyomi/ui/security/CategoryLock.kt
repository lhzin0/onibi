package eu.kanade.tachiyomi.ui.security

import androidx.fragment.app.FragmentActivity
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import uy.kohesive.injekt.injectLazy
import yokai.domain.category.interactor.GetCategories
import yokai.i18n.MR
import yokai.util.lang.getString

/** Categories whose titles are only shown after the fingerprint, or the lock of the device, until the app is left */
object CategoryLock {

    private val preferences: PreferencesHelper by injectLazy()
    private val getCategories: GetCategories by injectLazy()

    private val opened = MutableStateFlow(emptySet<Int>())

    /** Ids of the locked categories that weren't opened */
    val closedFlow: Flow<Set<Int>>
        get() = combine(preferences.lockedCategories().changes(), opened, ::closedCategories).distinctUntilChanged()

    fun isLocked(categoryId: Int?) = categoryId.toString() in preferences.lockedCategories().get()

    fun isClosed(categoryId: Int?) =
        categoryId in closedCategories(preferences.lockedCategories().get(), opened.value)

    fun setLocked(categoryId: Int, isLocked: Boolean) {
        if (isLocked == isLocked(categoryId)) return
        opened.update { it - categoryId }
        val locked = preferences.lockedCategories()
        locked.set(if (isLocked) locked.get() + categoryId.toString() else locked.get() - categoryId.toString())
    }

    /** Asks for the fingerprint if the category is closed. Returns whether it's open */
    suspend fun open(activity: FragmentActivity, categoryId: Int, name: String): Boolean {
        if (!isClosed(categoryId)) return true
        val isAllowed = activity.authenticate(
            title = activity.getString(MR.strings.unlock_category),
            subtitle = name,
            confirmationRequired = false,
        )
        if (isAllowed) opened.update { it + categoryId }
        return isAllowed
    }

    fun closeAll() {
        opened.value = emptySet()
    }

    /**
     * Ids of the titles that can't be shown outside of the library either. The ones that are in another category too
     * aren't hidden.
     *
     * @param isOutsideApp for the widgets, shortcuts and notifications, that stay there after the app is left
     */
    suspend fun hiddenTitles(isOutsideApp: Boolean): Set<Long> {
        val categories = closedCategories(
            preferences.lockedCategories().get(),
            if (isOutsideApp) emptySet() else opened.value,
        )
        if (categories.isEmpty()) return emptySet()
        return getCategories.awaitTitlesOnlyIn(categories.map(Int::toLong)).toSet()
    }
}

internal fun closedCategories(locked: Set<String>, opened: Set<Int>): Set<Int> =
    locked.mapNotNullTo(HashSet()) { it.toIntOrNull() }.apply { removeAll(opened) }
