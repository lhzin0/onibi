package yokai.domain.history.models

import java.util.Calendar

/**
 * What was read of a title.
 *
 * @param firstRead when it was first read, or null if there's no telling
 * @param hasReadChapters whether any of its chapters is still marked as read
 */
data class TitleReading(
    val mangaId: Long,
    val timeRead: Long,
    val firstRead: Long?,
    val hasReadChapters: Boolean,
) {
    /** The year in which it was started, if it was */
    val startYear: Int?
        get() = firstRead?.takeIf { hasReadChapters }
            ?.let { Calendar.getInstance().apply { timeInMillis = it }.get(Calendar.YEAR) }
}
