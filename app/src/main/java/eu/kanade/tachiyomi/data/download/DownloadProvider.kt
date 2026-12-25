package eu.kanade.tachiyomi.data.download

import android.content.Context
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.LocalSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceManager
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.util.storage.DiskUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import uy.kohesive.injekt.injectLazy
import yokai.domain.storage.StorageManager
import yokai.i18n.MR
import yokai.util.lang.getString
import java.io.IOException

/**
 * This class is used to provide the directories where the downloads should be saved.
 * It uses the following path scheme: /<root downloads dir>/<source name>/<manga>/<chapter>
 *
 * @param context the application context.
 */
class DownloadProvider(private val context: Context) {

    private val storageManager: StorageManager by injectLazy()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * The root directory for downloads. The system may take long to answer about it, so it's left for who needs it.
     */
    @Volatile
    private var lazyDownloadsDir = lazy { storageManager.getDownloadsDirectory() }
    private val downloadsDir get() = lazyDownloadsDir.value

    init {
        storageManager.changes.onEach {
            lazyDownloadsDir = lazyOf(storageManager.getDownloadsDirectory())
        }.launchIn(scope)
    }

    /**
     * Returns the download directory for a manga. For internal use only.
     *
     * @param manga the manga to query.
     * @param source the source of the manga.
     */
    internal fun getMangaDir(manga: Manga, source: Source): UniFile {
        try {
            return downloadsDir?.createDirectory(getSourceDirName(source))!!
                .createDirectory(getMangaDirName(manga))!!
        } catch (e: NullPointerException) {
            throw InvalidDownloadLocationException(context.getString(MR.strings.invalid_download_location))
        }
    }

    /**
     * Returns the download directory for a source if it exists.
     *
     * @param source the source to query.
     */
    fun findSourceDir(source: Source): UniFile? {
        return downloadsDir?.findFile(getSourceDirName(source))
    }

    /**
     * Returns the download directory for a manga if it exists.
     *
     * @param manga the manga to query.
     * @param source the source of the manga.
     */
    fun findMangaDir(manga: Manga, source: Source): UniFile? {
        val sourceDir = findSourceDir(source)
        return sourceDir?.findFile(getMangaDirName(manga))
    }

    /**
     * Returns the download directory for a chapter if it exists.
     *
     * @param chapter the chapter to query.
     * @param manga the manga of the chapter.
     * @param source the source of the chapter.
     */
    fun findChapterDir(chapter: Chapter, manga: Manga, source: Source): UniFile? {
        val mangaDir = findMangaDir(manga, source) ?: return null
        return findChapterDir(chapter, mangaDir::findFile)
    }

    private inline fun findChapterDir(chapter: Chapter, find: (String) -> UniFile?): UniFile? {
        return getValidChapterDirNames(chapter).firstNotNullOfOrNull { find(it) ?: find("$it.cbz") }
    }

    /**
     * Returns the chapters that aren't downloaded yet, going by what is in the folder.
     *
     * @param chapters the chapters to query.
     * @param manga the manga of the chapters.
     * @param source the source of the chapters.
     */
    fun filterNotDownloaded(chapters: List<Chapter>, manga: Manga, source: Source): List<Chapter> {
        val find = findMangaDir(manga, source)?.finderFor(chapters) ?: return chapters
        return chapters.filter { findChapterDir(it, find) == null }
    }

    /**
     * Returns how to find a file by its name in this folder. Each search asks the system about the folder and then
     * about the file, a few times per chapter, so when there are many it's asked only once for all that is in it.
     */
    private fun UniFile.finderFor(chapters: List<Chapter>): (String) -> UniFile? {
        if (chapters.size < CHAPTERS_WORTH_LISTING) return ::findFile
        // The storage of Android doesn't tell upper from lower case either
        val files = listFiles().orEmpty().associateBy { it.name?.lowercase() }
        return { files[it.lowercase()] }
    }

    /**
     * Returns a list of downloaded directories for the chapters that exist.
     *
     * @param chapters the chapters to query.
     * @param manga the manga of the chapter.
     * @param source the source of the chapter.
     */
    fun findChapterDirs(chapters: List<Chapter>, manga: Manga, source: Source): List<UniFile> {
        val find = findMangaDir(manga, source)?.finderFor(chapters) ?: return emptyList()
        return chapters.mapNotNull { findChapterDir(it, find) }
    }

    /**
     * @param dirNames the only downloads to take, when another title has its own in the same folder
     * @return whether the downloads are now under the name [to]
     * @throws IOException if some couldn't be written there. They stay as they were
     */
    fun renameMangaFolder(from: String, to: String, sourceId: Long, dirNames: Set<String>? = null): Boolean {
        val fromName = DiskUtil.buildValidFilename(from)
        val toName = DiskUtil.buildValidFilename(to)
        // Asked for a name that is taken, even if by the folder itself, the system makes up another one
        if (fromName == toName) return false
        val sourceManager by injectLazy<SourceManager>()
        val source = sourceManager.get(sourceId) ?: return false
        val sourceDir = findSourceDir(source) ?: return false
        val mangaDir = sourceDir.findFile(fromName) ?: return false
        if (dirNames != null) {
            val files = mangaDir.listFiles().orEmpty().filter { it.name?.removeSuffix(".cbz") in dirNames }
            // The storage takes a name that only changes upper and lower case for the same folder
            if (files.isEmpty() || fromName.equals(toName, ignoreCase = true)) return false
            val newDir = sourceDir.createDirectory(toName) ?: throw IOException("Could not create $toName")
            mangaDir.moveInto(newDir, files)
            return true
        }
        if (fromName.equals(toName, ignoreCase = true)) return rename(mangaDir, toName)
        val newDir = sourceDir.findFile(toName) ?: return mangaDir.renameTo(toName)
        mangaDir.moveInto(newDir, mangaDir.listFiles().orEmpty().toList())
        return true
    }

    /** When only upper and lower case change the storage takes the new name as taken, by the file itself */
    fun rename(file: UniFile, to: String): Boolean {
        val from = file.name
        if (!to.equals(from, ignoreCase = true)) return file.renameTo(to)
        if (!file.renameTo("$to${Downloader.TMP_DIR_SUFFIX}")) return false
        if (file.renameTo(to)) return true
        from?.let(file::renameTo)
        return false
    }

    /** What [target] already has stays as it is, here and there */
    private fun UniFile.moveInto(target: UniFile, files: List<UniFile>) {
        files.forEach { file ->
            val name = file.name ?: return@forEach
            if (target.findFile(name) != null) return@forEach
            // Under another name until it's whole, or it would pass for a download if the app closed in the middle
            val copyName = "$name${Downloader.TMP_DIR_SUFFIX}"
            target.findFile(copyName)?.delete()
            try {
                file.copyTo(target, copyName)
                if (target.findFile(copyName)?.renameTo(name) != true) throw IOException("Could not rename $copyName")
            } catch (e: IOException) {
                target.findFile(copyName)?.delete()
                throw e
            }
            file.delete()
        }
        if (listFiles().isNullOrEmpty()) delete()
    }

    private fun UniFile.copyTo(target: UniFile, name: String) {
        if (isDirectory) {
            val copy = target.createDirectory(name) ?: throw IOException("Could not create $name")
            listFiles().orEmpty().forEach { it.copyTo(copy, it.name ?: throw IOException("A file of $name has no name")) }
            return
        }
        val copy = target.createFile(name) ?: throw IOException("Could not create $name")
        openInputStream().use { input -> copy.openOutputStream().use { input.copyTo(it) } }
    }

    /**
     * Returns a list of all files in manga directory
     *
     * @param chapters the chapters to query.
     * @param manga the manga of the chapter.
     * @param source the source of the chapter.
     */
    fun findUnmatchedChapterDirs(
        chapters: List<Chapter>,
        manga: Manga,
        source: Source,
    ): List<UniFile> {
        val mangaDir = findMangaDir(manga, source) ?: return emptyList()
        val chapterNameHashSet = chapters.map { it.name }.toHashSet()
        // Match both the ID-suffixed and plain names, regardless of the current
        // "Download with ID" setting - otherwise toggling it would make existing
        // downloads look unmatched and get deleted by the cleanup this backs.
        val scanlatorNameHashSet = chapters.flatMap {
            listOf(getChapterDirName(it), getChapterDirName(it, includeId = true))
        }.toHashSet()
        val scanlatorCbzNameHashSet = chapters.flatMap {
            listOf("${getChapterDirName(it)}.cbz", "${getChapterDirName(it, includeId = true)}.cbz")
        }.toHashSet()

        return mangaDir.listFiles().orEmpty().asList().filter { file ->
            file.name?.let { fileName ->
                if (fileName.endsWith(Downloader.TMP_DIR_SUFFIX)) {
                    return@filter true
                }
                // check this first because this is the normal name format
                if (scanlatorNameHashSet.contains(fileName)) {
                    return@filter false
                }
                if (scanlatorCbzNameHashSet.contains(fileName)) {
                    return@filter false
                }

                val afterScanlatorCheck = fileName.substringAfter("_")
                // check both these don't exist because who knows how a chapter name is and it might not trim scanlator correctly
                return@filter !chapterNameHashSet.contains(fileName) &&
                    !chapterNameHashSet.contains(afterScanlatorCheck)
            }
            // everything else is considered true
            return@filter true
        }
    }

    /**
     * Returns a list of downloaded directories for the chapters that exist.
     *
     * @param chapters the chapters to query.
     * @param manga the manga of the chapter.
     * @param source the source of the chapter.
     */
    fun findTempChapterDirs(chapters: List<Chapter>, manga: Manga, source: Source): List<UniFile> {
        val find = findMangaDir(manga, source)?.finderFor(chapters) ?: return emptyList()
        return chapters.flatMap {
            listOfNotNull(
                find("${getChapterDirName(it)}_tmp"),
                find("${getChapterDirName(it, includeId = true)}_tmp"),
            )
        }
    }

    /**
     * Returns the download directory name for a source.
     *
     * @param source the source to query.
     */
    fun getSourceDirName(source: Source): String {
        // A source implementing Source directly keeps Any.toString, which changes on every launch
        return if (source is HttpSource || source is LocalSource || source is SourceManager.StubSource) {
            source.toString()
        } else {
            "${source.name} (${source.lang.uppercase()})"
        }
    }

    /**
     * Returns the download directory name for a manga.
     *
     * @param manga the manga to query.
     */
    fun getMangaDirName(manga: Manga): String {
        return DiskUtil.buildValidFilename(manga.originalTitle)
    }

    /**
     * Returns the chapter directory name for a chapter.
     *
     * @param chapter the chapter to query.
     */
    fun getChapterDirName(chapter: Chapter, includeBlank: Boolean = false, includeId: Boolean = false): String {
        return DiskUtil.buildValidFilename(
            if (!chapter.scanlator.isNullOrBlank()) {
                "${chapter.scanlator}_${chapter.name}"
            } else {
                (if (includeBlank) "_" else "") + chapter.name
            } + (if (includeId) "_${chapter.id}" else ""),
        )
    }

    /**
     * Returns valid downloaded chapter directory names.
     *
     * @param chapter the chapter to query.
     */
    fun getValidChapterDirNames(chapter: Chapter): List<String> = validChapterDirNames(chapter).distinct().toList()

    /** Whether [dirNames] has the chapter. It's nearly always under the first name, so the others are only made without it */
    fun hasChapterDir(dirNames: Set<String>, chapter: Chapter): Boolean =
        dirNames.isNotEmpty() && validChapterDirNames(chapter).any { it in dirNames }

    private fun validChapterDirNames(chapter: Chapter) = sequence {
        yield(getChapterDirName(chapter))
        yield(getChapterDirName(chapter, includeBlank = true))

        yield(getChapterDirName(chapter, includeBlank = false, includeId = true))
        yield(getChapterDirName(chapter, includeBlank = true, includeId = true))

        // Legacy chapter directory name used in v0.8.4 and before
        yield(DiskUtil.buildValidFilename(chapter.name))
    }

    private companion object {
        /** From how many chapters on it's faster to read the whole folder than to look for each one of them */
        const val CHAPTERS_WORTH_LISTING = 3
    }
}

class InvalidDownloadLocationException(message: String) : Exception(message)
