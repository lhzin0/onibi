package eu.kanade.tachiyomi.data.sync

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupSyncMark
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import kotlin.math.max

/**
 * Puts together the libraries of two devices.
 *
 * What was read, the history and the series only add up, no matter in which order or how many times
 * it's done. That way a device that overwrites the file with an outdated copy loses nothing: the
 * others put it back the next time. Only what was undone needs a [BackupSyncMark], the latest wins.
 */
object SyncMerger {

    private data class MangaKey(val source: Long, val url: String)

    private data class MarkKey(val manga: MangaKey, val type: Int, val chapterUrl: String)

    private val BackupManga.key get() = MangaKey(source, url)
    private val BackupSyncMark.key get() = MarkKey(MangaKey(source, mangaUrl), type, chapterUrl)

    /**
     * Finds out what was undone on this device.
     *
     * @param last how this device was after it last synced, along with the marks known by then
     * @param local how it is now
     * @param remote what's in the file
     * @return all the marks known by this device
     */
    fun marksOf(last: Backup?, local: Backup, remote: Backup?, now: Long): List<BackupSyncMark> {
        last ?: return marksOfNewcomer(local, remote, now)
        val marks = last.syncMarks.associateByTo(linkedMapOf()) { it.key }
        val localManga = local.backupManga.associateBy { it.key }
        val lastFavorites = last.backupManga.filter { it.favorite }
        val removed = lastFavorites.count { localManga[it.key]?.favorite != true }
        // Rather a library that was lost than one that was cleaned up
        if (removed > MIN_LOST && removed > lastFavorites.size / 2) return last.syncMarks

        fun mark(manga: BackupManga, type: Int, value: Boolean, chapterUrl: String = "") {
            val mark = BackupSyncMark(manga.source, manga.url, type, now, value, chapterUrl)
            // Doing something only has to be told if it was undone before
            if (!value || type == BackupSyncMark.DETAILS || mark.key in marks) {
                marks[mark.key] = mark
            }
        }

        val lastCategories = last.categoryNames()
        val localCategories = local.categoryNames()
        last.backupManga.forEach { before ->
            val after = localManga[before.key]
            val isFavorite = after?.favorite == true
            if (before.favorite != isFavorite) mark(before, BackupSyncMark.FAVORITE, isFavorite)
            after ?: return@forEach
            if (
                before.notes != after.notes ||
                before.namesIn(lastCategories) != after.namesIn(localCategories) ||
                before.excludedScanlators.toSet() != after.excludedScanlators.toSet()
            ) {
                // Removing a series clears its categories
                if (isFavorite) mark(after, BackupSyncMark.DETAILS, true)
            }
            if (isFavorite) {
                val trackers = after.tracking.map { it.syncId }
                val trackersBefore = before.tracking.map { it.syncId }
                (trackersBefore - trackers.toSet()).forEach { mark(after, BackupSyncMark.TRACKER, false, it.toString()) }
                (trackers - trackersBefore.toSet()).forEach { mark(after, BackupSyncMark.TRACKER, true, it.toString()) }
            }
            val chapters = after.chapters.associateBy { it.url }
            before.chapters.forEach { chapterBefore ->
                val chapter = chapters[chapterBefore.url] ?: return@forEach
                if (chapterBefore.read != chapter.read) {
                    mark(after, BackupSyncMark.READ, chapter.read, chapter.url)
                }
                if (chapterBefore.bookmark != chapter.bookmark) {
                    mark(after, BackupSyncMark.BOOKMARK, chapter.bookmark, chapter.url)
                }
            }
            val history = after.history.associateBy { it.url }
            before.history.forEach { entryBefore ->
                val entry = history[entryBefore.url]
                // It's also gone when the source takes the chapter down
                if (entryBefore.lastRead <= 0L || (entry?.lastRead ?: 0L) > 0L || entryBefore.url !in chapters) return@forEach
                val mark = BackupSyncMark(
                    after.source,
                    after.url,
                    BackupSyncMark.HISTORY,
                    entryBefore.lastRead,
                    value = entry != null,
                    entryBefore.url,
                )
                marks[mark.key] = mark
            }
        }
        // Read again, or added back, before ever being synced as such
        val lastKeys = last.backupManga.mapTo(hashSetOf()) { it.key }
        local.backupManga.filter { it.favorite && it.key !in lastKeys }.forEach { mark(it, BackupSyncMark.FAVORITE, true) }

        fun markCategory(name: String, exists: Boolean) {
            val mark = BackupSyncMark(0L, name, BackupSyncMark.CATEGORY, now, exists)
            if (!exists || mark.key in marks) marks[mark.key] = mark
        }
        val oldNames = lastCategories.values.toSet()
        val newNames = localCategories.values.toSet()
        (oldNames - newNames).forEach { markCategory(it, false) }
        (newNames - oldNames).forEach { markCategory(it, true) }
        return marks.values.toList()
    }

    /** Whatever a device has when it joins is kept, even if the others had undone it before */
    private fun marksOfNewcomer(local: Backup, remote: Backup?, now: Long): List<BackupSyncMark> {
        val undone = remote?.syncMarks?.filter { !it.value && it.type !in listOf(BackupSyncMark.DETAILS, BackupSyncMark.HISTORY) }.orEmpty()
        if (undone.isEmpty()) return emptyList()
        val localManga = local.backupManga.associateBy { it.key }
        val names = local.categoryNames().values.toSet()
        return undone.filter { mark ->
            val manga = localManga[MangaKey(mark.source, mark.mangaUrl)]
            fun chapter() = manga?.chapters?.find { it.url == mark.chapterUrl }
            when (mark.type) {
                BackupSyncMark.FAVORITE -> manga?.favorite == true
                BackupSyncMark.READ -> chapter()?.read == true
                BackupSyncMark.BOOKMARK -> chapter()?.bookmark == true
                BackupSyncMark.CATEGORY -> mark.mangaUrl in names
                BackupSyncMark.TRACKER -> manga?.tracking?.any { it.syncId.toString() == mark.chapterUrl } == true
                else -> false
            }
        }.map { it.copy(at = now, value = true) }
    }

    /** @param localMarks from [marksOf] */
    fun merge(local: Backup, remote: Backup, localMarks: List<BackupSyncMark>): Backup {
        val ownMarks = localMarks.associateBy { it.key }
        val otherMarks = remote.syncMarks.groupBy { it.key }.mapValues { (_, marks) -> marks.maxWith(LATEST) }
        val marks = (ownMarks.values + otherMarks.values).groupBy { it.key }.mapValues { (_, marks) -> marks.maxWith(LATEST) }

        val categories = mergeCategories(local.backupCategories, remote.backupCategories)
            .filter { marks[MarkKey(MangaKey(0L, it.name), BackupSyncMark.CATEGORY, "")]?.value != false }
        val orders = categories.associate { it.name to it.order }
        val localNames = local.categoryNames()
        val remoteNames = remote.categoryNames()

        fun BackupManga.applyMarks(sides: List<BackupManga>): BackupManga {
            fun markOf(type: Int, chapterUrl: String = "") = marks[MarkKey(key, type, chapterUrl)]
            val favoriteMark = markOf(BackupSyncMark.FAVORITE)
            // A device may have added it again without knowing that another one had removed it
            val addedAgain = favoriteMark?.let { mark -> sides.filter { it.favorite && it.dateAdded > mark.at }.maxOfOrNull { it.dateAdded } }
            val lastRead = sides.flatMap { it.history }.groupBy { it.url }.mapValues { (_, entries) -> entries.maxOf { it.lastRead } }
            return copy(
                tracking = tracking.filter { markOf(BackupSyncMark.TRACKER, it.syncId.toString())?.value != false },
                favorite = addedAgain != null || favoriteMark?.value ?: favorite,
                dateAdded = addedAgain ?: dateAdded,
                chapters = chapters.map { chapter ->
                    val readMark = markOf(BackupSyncMark.READ, chapter.url)
                    val readAgain = readMark != null && chapter.read && (lastRead[chapter.url] ?: 0L) > readMark.at
                    val read = readAgain || readMark?.value ?: chapter.read
                    val bookmark = markOf(BackupSyncMark.BOOKMARK, chapter.url)?.value ?: chapter.bookmark
                    if (read == chapter.read && bookmark == chapter.bookmark) return@map chapter
                    // The page of a chapter that's no longer read is the one where it ended
                    val startsOver = chapter.read && !read
                    chapter.copy(
                        read = read,
                        bookmark = bookmark,
                        lastPageRead = if (startsOver) 0 else chapter.lastPageRead,
                        pagesLeft = if (startsOver) 0 else chapter.pagesLeft,
                    )
                },
            )
        }

        // Has to be done on each side: a chapter read again is still the same entry
        fun BackupManga.withoutErasedHistory(): BackupManga {
            var isChanged = false
            val left = history.mapNotNull { entry ->
                val mark = marks[MarkKey(key, BackupSyncMark.HISTORY, entry.url)]
                if (mark == null || entry.lastRead <= 0L || entry.lastRead > mark.at) return@mapNotNull entry
                isChanged = true
                if (mark.value) BackupHistory(entry.url, 0L, entry.readDuration) else null
            }
            return if (isChanged) copy(history = left) else this
        }

        val remoteManga = remote.backupManga.associateBy { it.key }
        val localKeys = local.backupManga.mapTo(hashSetOf()) { it.key }
        val merged = local.backupManga.map { own ->
            val other = remoteManga[own.key] ?: return@map own.withoutErasedHistory().copy(
                categories = own.categories.filter { localNames[it] == null || localNames[it] in orders },
            ).applyMarks(listOf(own))
            val detailsKey = MarkKey(own.key, BackupSyncMark.DETAILS, "")
            val ownChange = ownMarks[detailsKey]?.at ?: 0L
            val otherChange = otherMarks[detailsKey]?.at ?: 0L
            val ownNames = own.namesIn(localNames)
            val otherNames = other.namesIn(remoteNames)
            val (allNames, notes, scanlators) = when {
                ownChange < otherChange -> Triple(otherNames, other.notes, other.excludedScanlators)

                ownChange > otherChange -> Triple(ownNames, own.notes, own.excludedScanlators)

                // Neither was changed since they first met, so there's nothing to tell which to keep
                ownChange == 0L -> Triple(
                    ownNames + otherNames,
                    own.notes.ifBlank { other.notes },
                    (own.excludedScanlators + other.excludedScanlators).distinct(),
                )

                else -> Triple(ownNames, own.notes, own.excludedScanlators)
            }
            val names = allNames.filterTo(linkedSetOf()) { it in orders }
            mergeManga(own.withoutErasedHistory(), other.withoutErasedHistory()).copy(
                categories = if (names == ownNames) own.categories else names.mapNotNull(orders::get),
                notes = notes,
                excludedScanlators = if (scanlators.toSet() == own.excludedScanlators.toSet()) own.excludedScanlators else scanlators,
            ).applyMarks(listOf(own, other))
        } + remote.backupManga.filter { it.key !in localKeys }.map { other ->
            other.withoutErasedHistory().copy(categories = other.namesIn(remoteNames).mapNotNull(orders::get)).applyMarks(listOf(other))
        }

        return Backup(
            backupManga = merged,
            backupCategories = categories,
            backupSources = (local.backupSources + remote.backupSources).distinctBy { it.sourceId },
            syncMarks = marks.values.sortedWith(compareBy({ it.source }, { it.mangaUrl }, { it.type }, { it.chapterUrl })),
            syncVersion = VERSION,
        )
    }

    /**
     * The series of [merged] that [local] has yet to get something from, with what it has of each.
     * Chapters it once had, going by [last], were taken down by the source and aren't brought back.
     */
    fun changesFor(local: Backup, merged: Backup, last: Backup?): List<Pair<BackupManga, BackupManga?>> {
        val localManga = local.backupManga.associateBy { it.key }
        val lastManga = last?.backupManga.orEmpty().associateBy { it.key }
        return merged.backupManga.mapNotNull { manga ->
            val before = localManga[manga.key]
            // Removed before anything was read, so there's nothing to keep about it
            if (before == null) return@mapNotNull (manga to null).takeIf { manga.favorite || manga.chapters.any { it.read } }
            val dropped = droppedChapters(before, lastManga[manga.key]).mapTo(hashSetOf()) { it.url }
            val wanted = if (dropped.isEmpty()) {
                manga
            } else {
                manga.copy(
                    chapters = manga.chapters.filter { it.url !in dropped },
                    history = manga.history.filter { it.url !in dropped },
                )
            }
            (wanted to before).takeIf { wanted != before }
        }
    }

    /** What to remember about [local], which includes the chapters it no longer has */
    fun remember(local: Backup, last: Backup?, marks: List<BackupSyncMark>): Backup {
        val lastManga = last?.backupManga.orEmpty().associateBy { it.key }
        return local.copy(
            backupManga = local.backupManga.map { manga ->
                val dropped = droppedChapters(manga, lastManga[manga.key])
                if (dropped.isEmpty()) manga else manga.copy(chapters = manga.chapters + dropped)
            },
            syncMarks = marks,
        )
    }

    private fun droppedChapters(manga: BackupManga, last: BackupManga?): List<BackupChapter> {
        last ?: return emptyList()
        val urls = manga.chapters.mapTo(hashSetOf()) { it.url }
        return last.chapters.filter { it.url !in urls }
    }

    private fun mergeManga(own: BackupManga, other: BackupManga): BackupManga {
        val ownHistory = own.history.associateBy { it.url }
        val otherHistory = other.history.associateBy { it.url }
        val otherChapters = other.chapters.associateBy { it.url }
        val ownUrls = own.chapters.mapTo(hashSetOf()) { it.url }
        val chapters = own.chapters.map { chapter ->
            val otherChapter = otherChapters[chapter.url] ?: return@map chapter
            mergeChapter(
                chapter,
                otherChapter,
                isOtherLater = (otherHistory[chapter.url]?.lastRead ?: 0L).compareTo(ownHistory[chapter.url]?.lastRead ?: 0L),
            )
        } + other.chapters.filter { it.url !in ownUrls }.distinctBy { it.url }

        val history = own.history.map { entry ->
            val otherEntry = otherHistory[entry.url] ?: return@map entry
            BackupHistory(
                url = entry.url,
                lastRead = max(entry.lastRead, otherEntry.lastRead),
                readDuration = max(entry.readDuration, otherEntry.readDuration),
            )
        } + other.history.filter { it.url !in ownHistory }

        val hasOwnInfo = own.getCustomMangaInfo() != null
        return own.copy(
            favorite = own.favorite || other.favorite,
            dateAdded = listOf(own, other).filter { it.favorite && it.dateAdded > 0 }.minOfOrNull { it.dateAdded } ?: own.dateAdded,
            chapters = chapters,
            history = history,
            tracking = mergeTracking(own.tracking, other.tracking),
            customTitle = if (hasOwnInfo) own.customTitle else other.customTitle,
            customArtist = if (hasOwnInfo) own.customArtist else other.customArtist,
            customAuthor = if (hasOwnInfo) own.customAuthor else other.customAuthor,
            customDescription = if (hasOwnInfo) own.customDescription else other.customDescription,
            customGenre = if (hasOwnInfo) own.customGenre else other.customGenre,
            customStatus = if (hasOwnInfo) own.customStatus else other.customStatus,
        )
    }

    private fun mergeChapter(own: BackupChapter, other: BackupChapter, isOtherLater: Int): BackupChapter {
        val usesOther = isOtherLater > 0 || (isOtherLater == 0 && other.lastPageRead > own.lastPageRead)
        return own.copy(
            read = own.read || other.read,
            bookmark = own.bookmark || other.bookmark,
            lastPageRead = if (usesOther) other.lastPageRead else own.lastPageRead,
            pagesLeft = if (usesOther) other.pagesLeft else own.pagesLeft,
        )
    }

    private fun mergeTracking(own: List<BackupTracking>, other: List<BackupTracking>): List<BackupTracking> {
        val otherById = other.associateBy { it.syncId }
        val ownIds = own.map { it.syncId }
        return own.map { track ->
            track.copy(lastChapterRead = maxOf(track.lastChapterRead, otherById[track.syncId]?.lastChapterRead ?: 0f))
        } +
            other.filter { it.syncId !in ownIds }
    }

    private fun mergeCategories(own: List<BackupCategory>, other: List<BackupCategory>): List<BackupCategory> {
        val ownNames = own.map { it.name }
        var order = own.maxOfOrNull { it.order } ?: -1
        return own + other.filter { it.name !in ownNames }.distinctBy { it.name }.sortedBy { it.order }
            .map { BackupCategory(it.name, ++order, it.flags, it.mangaSort) }
    }

    private fun Backup.categoryNames() = backupCategories.associate { it.order to it.name }

    /** Devices number their categories on their own, so only the names can be compared */
    private fun BackupManga.namesIn(names: Map<Int, String>) = categories.mapNotNullTo(sortedSetOf(), names::get) as Set<String>

    const val VERSION = 1
    private const val MIN_LOST = 5
    private val LATEST = compareBy<BackupSyncMark>({ it.at }, { it.value })
}
