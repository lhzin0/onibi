package eu.kanade.tachiyomi.data.library

/** How the latest check for new chapters is going, or how it ended */
sealed interface LibraryCheck {

    /** @param total is 0 until the series to check are known */
    data class Running(val done: Int, val total: Int) : LibraryCheck

    data class Done(val newChapters: Int, val time: Long) : LibraryCheck

    data class Failed(val isOffline: Boolean) : LibraryCheck

    companion object {
        /**
         * Some sources failing is usual, and has its own notification. It only counts here when nothing
         * could be checked, or without internet, as local series can still be checked then.
         *
         * @param total series that should be checked
         * @param tried the ones among them whose source is installed
         */
        fun resultOf(total: Int, tried: Int, failed: Int, newChapters: Int, isOnline: Boolean, time: Long) = when {
            !isOnline && failed > 0 -> Failed(isOffline = true)
            total > 0 && failed >= tried -> Failed(isOffline = !isOnline)
            else -> Done(newChapters, time)
        }
    }
}
