package eu.kanade.tachiyomi.data.download

import android.content.Context
import co.touchlab.kermit.Logger
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceManager
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.util.storage.DiskUtil
import eu.kanade.tachiyomi.util.system.ImageUtil
import eu.kanade.tachiyomi.util.system.launchIO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy
import yokai.data.Database
import yokai.domain.chapter.interactor.GetChapter
import yokai.domain.download.DownloadPreferences
import yokai.domain.manga.interactor.GetManga
import yokai.i18n.MR
import yokai.util.lang.getString
import java.io.IOException

/**
 * This class is used to manage chapter downloads in the application. It must be instantiated once
 * and retrieved through dependency injection. You can use this class to queue new chapters or query
 * downloaded chapters.
 *
 * @param context the application context.
 */
class DownloadManager(
    val context: Context,
    private val sourceManager: SourceManager = Injekt.get(),
    private val provider: DownloadProvider = Injekt.get(),
    private val cache: DownloadCache = Injekt.get(),
) {

    private val preferences by injectLazy<PreferencesHelper>()

    private val downloadPreferences by injectLazy<DownloadPreferences>()

    private val database by injectLazy<Database>()

    private val getManga by injectLazy<GetManga>()

    private val getChapter by injectLazy<GetChapter>()

    /**
     * Downloader whose only task is to download chapters.
     */
    private val downloader = Downloader(context)

    val isRunning: Boolean get() = downloader.isRunning

    /**
     * Queue to delay the deletion of a list of chapters until triggered.
     */
    private val pendingDeleter = DownloadPendingDeleter(context)

    /**
     * Downloads queue, where the pending chapters are stored.
     */
    val queueState
        get() = downloader.queueState

    val isDownloaderRunning
        get() = DownloadJob.isRunningFlow(context)

    /**
     * Tells the downloader to begin downloads.
     *
     * @return true if it's started, false otherwise (empty queue).
     */
    fun startDownloads(): Boolean {
        val hasStarted = downloader.start()
        return hasStarted
    }

    /** Until then the queue may look empty only because it wasn't read yet */
    suspend fun awaitQueue() = downloader.awaitRestored()

    /** Stops what is being downloaded without ending the job, which has to start it again */
    fun holdDownloads() = downloader.pause()

    /**
     * Tells the downloader to stop downloads.
     *
     * @param reason an optional reason for being stopped, used to notify the user.
     */
    fun stopDownloads(reason: String? = null) = downloader.stop(reason)

    /**
     * Tells the downloader to pause downloads.
     */
    fun pauseDownloads() {
        downloader.pause()
        downloader.stop()
    }

    /**
     * Empties the download queue.
     *
     * @param isNotification value that determines if status is set (needed for view updates)
     */
    fun clearQueue() {
        deletePendingDownloads(*queueState.value.toTypedArray())
        downloader.clearQueue()
        downloader.stop()
    }

    fun startDownloadNow(chapter: Chapter) {
        val download = queueState.value.find { it.chapter.id == chapter.id } ?: return
        val queue = queueState.value.toMutableList()
        queue.remove(download)
        queue.add(0, download)
        reorderQueue(queue)
        if (isPaused()) {
            if (DownloadJob.isRunning(context)) {
                downloader.start()
            } else {
                DownloadJob.start(context)
            }
        }
    }

    /**
     * Reorders the download queue.
     *
     * @param downloads value to set the download queue to
     */
    fun reorderQueue(downloads: List<Download>) {
        downloader.updateQueue(downloads)
    }

    fun isPaused() = !downloader.isRunning

    fun hasQueue() = queueState.value.isNotEmpty()

    /**
     * Tells the downloader to enqueue the given list of chapters.
     *
     * @param manga the manga of the chapters.
     * @param chapters the list of chapters to enqueue.
     * @param autoStart whether to start the downloader after enqueing the chapters.
     */
    fun downloadChapters(manga: Manga, chapters: List<Chapter>, autoStart: Boolean = true) {
        downloader.queueChapters(manga, chapters, autoStart)
    }

    /**
     * Tells the downloader to enqueue the given list of downloads at the start of the queue.
     *
     * @param downloads the list of downloads to enqueue.
     */
    fun addDownloadsToStartOfQueue(downloads: List<Download>) {
        if (downloads.isEmpty()) return
        reorderQueue(downloads + queueState.value)
        if (!DownloadJob.isRunning(context)) DownloadJob.start(context)
    }

    /**
     * Builds the page list of a downloaded chapter.
     *
     * @param chapterDir the folder of the downloaded chapter.
     * @return the list of pages from the chapter.
     */
    fun buildPageList(chapterDir: UniFile?): List<Page> {
        val files = chapterDir?.listFiles().orEmpty()
            // The name is enough for nearly all of them, and anything else has to ask the system about each one
            .filter { ImageUtil.isImage(it.name) || (it.isFile && ImageUtil.isImage(it.name) { it.openInputStream() }) }

        if (files.isEmpty()) {
            throw Exception(context.getString(MR.strings.no_pages_found))
        }

        return files.sortedBy { it.name }
            .mapIndexed { i, file ->
                Page(i, uri = file.uri).apply { status = Page.State.Ready }
            }
    }

    /**
     * Returns true if the chapter is downloaded.
     *
     * @param chapter the chapter to check.
     * @param manga the manga of the chapter.
     * @param skipCache whether to skip the directory cache and check in the filesystem.
     */
    fun isChapterDownloaded(chapter: Chapter, manga: Manga, skipCache: Boolean = false): Boolean {
        return cache.isChapterDownloaded(chapter, manga, skipCache)
    }

    /**
     * Returns the download from queue if the chapter is queued for download
     * else it will return null which means that the chapter is not queued for download
     *
     * @param chapter the chapter to check.
     */
    fun getChapterDownloadOrNull(chapter: Chapter): Download? {
        return queueState.value
            .firstOrNull { it.chapter.id == chapter.id && it.chapter.manga_id == chapter.manga_id }
    }

    /**
     * Returns the amount of downloaded chapters for a manga.
     *
     * @param manga the manga to check.
     */
    fun getDownloadCount(manga: Manga): Int {
        return cache.getDownloadCount(manga)
    }

    /**
     * Calls delete chapter, which deletes temp downloads
     *  @param downloads list of downloads to cancel
     */
    fun deletePendingDownloads(vararg downloads: Download) {
        val downloadsByManga = downloads.groupBy { it.manga.id }
        downloadsByManga.map { entry ->
            val manga = entry.value.first().manga
            val source = entry.value.first().source
            deleteChapters(entry.value.map { it.chapter }, manga, source)
        }
    }

    /**
     * Deletes the directories of a list of partially downloaded chapters.
     *
     * @param chapters the list of chapters to delete.
     * @param manga the manga of the chapters.
     * @param source the source of the chapters.
     */
    fun deleteChapters(chapters: List<Chapter>, manga: Manga, source: Source, force: Boolean = false) {
        launchIO {
            val filteredChapters = if (force) chapters else getChaptersToDelete(chapters, manga)
            if (filteredChapters.isEmpty()) {
                return@launchIO
            }

            removeFromDownloadQueue(filteredChapters)

            val chapterDirs =
                provider.findChapterDirs(filteredChapters, manga, source) + provider.findTempChapterDirs(
                    filteredChapters,
                    manga,
                    source,
                )
            chapterDirs.forEach { it.delete() }
            cache.removeChapters(filteredChapters, manga)

            if (cache.getDownloadCount(manga, true) == 0) { // Delete manga directory if empty
                chapterDirs.firstOrNull()?.parentFile?.delete()
            }
        }
    }

    private fun removeFromDownloadQueue(chapters: List<Chapter>) {
        val wasRunning = downloader.isRunning
        if (wasRunning) {
            downloader.pause()
        }

        downloader.removeFromQueue(chapters)

        if (wasRunning) {
            if (queueState.value.isEmpty()) {
                downloader.stop()
            } else if (queueState.value.isNotEmpty()) {
                downloader.start()
            }
        }
    }

    /**
     * return the list of all manga folders
     */
    fun getMangaFolders(source: Source): List<UniFile> {
        return provider.findSourceDir(source)?.listFiles()?.toList() ?: emptyList()
    }

    /**
     * Deletes the directories of chapters that were read or have no match
     *
     * @param allChapters the chapters of every title that has its downloads in the folder of [manga].
     * @param manga the manga of the chapters.
     * @param source the source of the chapters.
     */
    suspend fun cleanupChapters(
        allChapters: List<Chapter>,
        manga: Manga,
        source: Source,
        removeRead: Boolean,
        removeNonFavorite: Boolean,
    ): Int {
        var cleaned = 0

        if (removeNonFavorite && !manga.favorite) {
            val mangaFolder = provider.getMangaDir(manga, source)
            cleaned += 1 + (mangaFolder.listFiles()?.size ?: 0)
            mangaFolder.delete()
            cache.removeManga(manga)
            return cleaned
        }

        val filesWithNoChapter = provider.findUnmatchedChapterDirs(allChapters, manga, source)
        cleaned += filesWithNoChapter.size
        cache.removeChapterFolders(filesWithNoChapter.mapNotNull { it.chapterDirName }, manga)
        filesWithNoChapter.forEach { it.delete() }

        if (removeRead) {
            val (readChapters, unreadChapters) = allChapters.partition { it.read }
            val kept = dirNamesOf(unreadChapters)
            val readChapterDirs = provider.findChapterDirs(readChapters, manga, source).filter { it.chapterDirName !in kept }
            cache.removeChapterFolders(readChapterDirs.mapNotNull { it.chapterDirName }, manga)
            readChapterDirs.forEach { it.delete() }
            cleaned += readChapterDirs.size
        }

        if (cache.getDownloadCount(manga) == 0) {
            val mangaFolder = provider.getMangaDir(manga, source)
            val size = mangaFolder.listFiles()?.size ?: 0
            if (size == 0) {
                mangaFolder.delete()
                cache.removeManga(manga)
            } else {
                Logger.e { "Cache and download folder doesn't match for ${manga.title}" }
            }
        }
        return cleaned
    }

    /**
     * Deletes the directory of a downloaded manga.
     *
     * @param manga the manga to delete.
     * @param source the source of the manga.
     */
    fun deleteManga(manga: Manga, source: Source, removeQueued: Boolean = true) {
        launchIO {
            if (removeQueued) {
                downloader.removeFromQueue(manga)
            }
            val others = titlesInSameFolder(manga)
            if (others.isNotEmpty()) {
                deleteOnlyFrom(manga, others, source)
                return@launchIO
            }
            provider.findMangaDir(manga, source)?.delete()
            cache.removeManga(manga)

            // Delete source directory if empty
            val sourceDir = provider.findSourceDir(source)
            if (sourceDir?.listFiles()?.isEmpty() == true) {
                sourceDir.delete()
                cache.removeSource(source)
            }
        }
    }

    /** The folder only has the name of the title, and a source may have two with the same one */
    private suspend fun titlesInSameFolder(manga: Manga): List<Manga> {
        val dirName = provider.getMangaDirName(manga)
        return getManga.awaitFavorites()
            .filter { it.source == manga.source && it.id != manga.id && provider.getMangaDirName(it) == dirName }
    }

    private suspend fun deleteOnlyFrom(manga: Manga, others: List<Manga>, source: Source) {
        val kept = dirNamesOf(others.flatMap { getChapter.awaitAllUnfiltered(it.id!!) })
        val chapterDirs = provider.findChapterDirs(getChapter.awaitAllUnfiltered(manga.id ?: return), manga, source)
            .filter { it.chapterDirName !in kept }
        cache.removeChapterFolders(chapterDirs.mapNotNull { it.chapterDirName }, manga)
        chapterDirs.forEach { it.delete() }
    }

    /** Every name under which the downloads of these chapters may be */
    private fun dirNamesOf(chapters: List<Chapter>): Set<String> =
        chapters.flatMapTo(HashSet()) { provider.getValidChapterDirNames(it) }

    private val UniFile.chapterDirName get() = name?.removeSuffix(".cbz")

    /**
     * Of the downloaded chapters that a source doesn't have anymore, the ones that didn't come back under another url.
     * Those have the same name, so their files are the ones of the chapter that took their place.
     */
    suspend fun withoutReplacement(removed: List<Chapter>, manga: Manga): List<Chapter> {
        val source = sourceManager.get(manga.source) ?: return removed
        val downloaded = removed.filter { isChapterDownloaded(it, manga) }
        if (downloaded.isEmpty()) return downloaded
        val kept = dirNamesOf(getChapter.awaitAllUnfiltered(manga.id ?: return downloaded))
        return downloaded.filterNot { provider.findChapterDir(it, manga, source)?.chapterDirName in kept }
    }

    /**
     * Takes the downloads of a title along when its source changes its name
     *
     * @return false if some couldn't be written under the new name
     */
    fun renameManga(manga: Manga, from: String, to: String): Boolean {
        val fromName = DiskUtil.buildValidFilename(from)
        // It may be called from inside of a transaction, where waiting for another thread to read would never end
        val others = database.mangasQueries.findOtherFavoriteTitlesOfSource(manga.source, manga.id ?: -1L).executeAsList()
            .filter { DiskUtil.buildValidFilename(it.title) == fromName }
        fun dirNamesOf(mangaId: Long) =
            dirNamesOf(database.chaptersQueries.getAllChaptersByMangaId(mangaId, Chapter::mapper).executeAsList())
        // What another title has there too stays with it
        val dirNames = if (others.isEmpty()) {
            null
        } else {
            manga.id?.let(::dirNamesOf).orEmpty() - others.flatMapTo(HashSet()) { dirNamesOf(it._id) }
        }
        try {
            if (provider.renameMangaFolder(from, to, manga.source, dirNames)) cache.renameManga(from, to, manga.source, dirNames)
        } catch (e: IOException) {
            Logger.e(e) { "Could not move the downloads of $from to $to" }
            cache.forceRenewCache()
            return false
        }
        return true
    }

    /**
     * Adds a list of chapters to be deleted later.
     *
     * @param chapters the list of chapters to delete.
     * @param manga the manga of the chapters.
     */
    fun enqueueDeleteChapters(chapters: List<Chapter>, manga: Manga) {
        pendingDeleter.addChapters(getChaptersToDelete(chapters, manga), manga)
    }

    /**
     * Triggers the execution of the deletion of pending chapters.
     */
    suspend fun deletePendingChapters() {
        val pendingChapters = pendingDeleter.getPendingChapters()
        for ((manga, chapters) in pendingChapters) {
            val source = sourceManager.get(manga.source) ?: continue
            // They may have been bookmarked or marked as unread after being read to the end
            val chaptersToDelete = chapters.mapNotNull { saved ->
                val chapter = getChapter.awaitById(saved.id!!) ?: return@mapNotNull saved
                chapter.takeIf { it.read }
            }
            deleteChapters(chaptersToDelete, manga, source)
        }
    }

    /**
     * Renames an already downloaded chapter
     *
     * @param manga the manga of the chapter.
     * @param oldChapter the existing chapter with the old name.
     * @param newChapter the target chapter with the new name.
     */
    suspend fun renameChapter(source: Source, manga: Manga, oldChapter: Chapter, newChapter: Chapter) {
        val oldNames = provider.getValidChapterDirNames(oldChapter).map { listOf(it, "$it.cbz") }.flatten()
        // The one that comes from the source has no id yet
        val renamedChapter = newChapter.copy().apply { id = oldChapter.id }
        var newName = provider.getChapterDirName(renamedChapter, includeId = downloadPreferences.downloadWithId().get())
        val mangaDir = provider.getMangaDir(manga, source)

        // Assume there's only 1 version of the chapter name formats present
        val oldDownload = oldNames.asSequence()
            .mapNotNull { mangaDir.findFile(it) }
            .firstOrNull() ?: return

        if (oldDownload.isFile && oldDownload.name?.endsWith(".cbz") == true) {
            newName += ".cbz"
        }

        if (oldDownload.name == newName) return

        if (provider.rename(oldDownload, newName)) {
            cache.removeChapters(listOf(oldChapter), manga)
            cache.addChapter(newName.removeSuffix(".cbz"), mangaDir, manga)
        } else {
            Logger.e { "Could not rename downloaded chapter: ${oldNames.joinToString()}" }
        }
    }

    // forceRefresh the download cache
    fun refreshCache() {
        cache.forceRenewCache()
    }

    private fun getChaptersToDelete(chapters: List<Chapter>, manga: Manga): List<Chapter> {
        // Retrieve the categories that are set to exclude from being deleted on read
        return if (!preferences.removeBookmarkedChapters().get()) {
            chapters.filterNot { it.bookmark }
        } else {
            chapters
        }
    }

    fun statusFlow(): Flow<Download> = queueState
        .flatMapLatest { downloads ->
            downloads
                .map { download ->
                    download.statusFlow.drop(1).map { download }
                }
                .merge()
        }
        .onStart {
            emitAll(
                queueState.value.filter { download -> download.status == Download.State.DOWNLOADING }.asFlow(),
            )
        }

    fun progressFlow(): Flow<Download> = queueState
        .flatMapLatest { downloads ->
            downloads
                .map { download ->
                    download.progressFlow.drop(1).map { download }
                }
                .merge()
        }
        .onStart {
            emitAll(
                queueState.value.filter { download -> download.status == Download.State.DOWNLOADING }
                    .asFlow(),
            )
        }
}
