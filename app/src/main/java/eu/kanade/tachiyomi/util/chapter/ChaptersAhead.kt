package eu.kanade.tachiyomi.util.chapter

/**
 * The first [amount] unread items from the one with [nextId] on. The receiver has to be in the order
 * they're read.
 */
inline fun <T> List<T>.chaptersAhead(
    nextId: Long,
    amount: Int,
    id: (T) -> Long?,
    isRead: (T) -> Boolean,
): List<T> = dropWhile { id(it) != nextId }.filterNot(isRead).take(amount)
