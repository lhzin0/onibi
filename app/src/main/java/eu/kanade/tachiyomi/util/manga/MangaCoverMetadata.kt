package eu.kanade.tachiyomi.util.manga

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Process
import androidx.annotation.ColorInt
import androidx.palette.graphics.Palette
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.coil.getBestColor
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.domain.manga.models.Manga
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import uy.kohesive.injekt.injectLazy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** Object that holds info about a covers size ratio + dominant colors */
object MangaCoverMetadata {
    private class Covers(
        ratios: Map<Long, Float> = emptyMap(),
        colors: Map<Long, Pair<Int, Int>> = emptyMap(),
        seeds: Map<Long, CoverSeed> = emptyMap(),
    ) {
        val ratios = ConcurrentHashMap(ratios)
        val colors = ConcurrentHashMap(colors)

        /** What each cover gave the last time it was decoded, so that it isn't at every start of the app */
        val seeds = ConcurrentHashMap(seeds)
        val vibrantColors = ConcurrentHashMap(seeds.mapValues { it.value.color })
    }

    private var loading: Deferred<Covers>? = null

    /** Whoever needs a cover before they are all loaded waits for them */
    private val covers by lazy { loading?.let { runBlocking { it.await() } } ?: Covers() }
    private val coverRatioMap get() = covers.ratios
    private val coverColorMap get() = covers.colors
    private val coverSeedMap get() = covers.seeds
    private val vibrantCoverColorMap get() = covers.vibrantColors

    @Volatile
    private var hasUnsavedChanges = false

    private val preferences by injectLazy<PreferencesHelper>()
    private val coverCache by injectLazy<CoverCache>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Decoding a cover and running a palette over it is CPU work; a background-priority thread
     * gets a smaller OS-scheduled share of CPU under contention, so it competes less with the UI
     * thread while the library is scrolling.
     */
    private val metadataScope =
        CoroutineScope(
            SupervisorJob() +
                Executors
                    .newSingleThreadExecutor { runnable ->
                        Thread {
                            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                            runnable.run()
                        }.apply { name = "cover-metadata" }
                    }.asCoroutineDispatcher(),
        )

    /** Starts to read what was saved, while the rest of the app opens */
    fun load() {
        loading = scope.async {
            val ratios = preferences.coverRatios().get().mapNotNull {
                val splits = it.split("|")
                val id = splits.firstOrNull()?.toLongOrNull()
                val ratio = splits.lastOrNull()?.toFloatOrNull()
                if (id != null && ratio != null) {
                    id to ratio
                } else {
                    null
                }
            }
            val colors = preferences.coverColors().get().mapNotNull(SavedCoverColors::parse)
            Covers(
                ratios = ratios.toMap(),
                colors = colors.associate { it.mangaId to (it.color to it.textColor) },
                seeds = colors.mapNotNull { saved -> saved.seed?.let { saved.mangaId to it } }.toMap(),
            )
        }
    }

    fun setRatioAndColors(mangaId: Long?, mangaThumbnailUrl: String?, isInLibrary: Boolean, ogFile: UniFile? = null, force: Boolean = false) {
        if (!isInLibrary) {
            remove(mangaId)
        }
        if (getVibrantColor(mangaId) != null && !isInLibrary) return
        val file = ogFile
            ?: UniFile.fromFile(coverCache.getCustomCoverFile(mangaId))?.takeIf { it.exists() }
            ?: UniFile.fromFile(coverCache.getCoverFile(mangaThumbnailUrl, !isInLibrary))
        // if the file exists and the there was still an error then the file is corrupted
        if (file?.exists() == true) {
            val modifiedAt = file.lastModified()
            val hasVibrantColor = !isInLibrary ||
                (getVibrantColor(mangaId) != null && coverSeedMap[mangaId]?.modifiedAt == modifiedAt)
            val hasColors = getColors(mangaId) != null && hasVibrantColor && !force
            // Only another file could change any of it
            if (hasColors && isInLibrary && coverRatioMap[mangaId] != null) return

            if (isInLibrary) {
                val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                decode(file, size)
                if (size.outWidth > 0 && size.outHeight > 0) {
                    addCoverRatio(mangaId, size.outWidth / size.outHeight.toFloat())
                }
            }
            if (hasColors) return

            val bitmap = decode(file, BitmapFactory.Options().apply { inSampleSize = 4 }) ?: return
            try {
                val palette = Palette.from(bitmap).generate()
                if (isInLibrary) {
                    palette.dominantSwatch?.let { swatch ->
                        addCoverColor(mangaId, swatch.rgb, swatch.titleTextColor)
                    }
                }
                palette.getBestColor()?.let {
                    setVibrantColor(mangaId, it)
                    if (isInLibrary && mangaId != null) {
                        coverSeedMap[mangaId] = CoverSeed(it, modifiedAt)
                        hasUnsavedChanges = true
                    }
                }
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun decode(file: UniFile, options: BitmapFactory.Options): Bitmap? = try {
        file.openInputStream().use { BitmapFactory.decodeStream(it, null, options) }
    } catch (_: Throwable) {
        null
    }

    /** Queues [setRatioAndColors] onto the background-priority thread above. */
    fun setRatioAndColorsAsync(mangaId: Long?, mangaThumbnailUrl: String?, isInLibrary: Boolean, ogFile: UniFile? = null, force: Boolean = false) {
        metadataScope.launch {
            setRatioAndColors(mangaId, mangaThumbnailUrl, isInLibrary, ogFile, force)
        }
    }

    fun remove(manga: Manga) {
        remove(manga.id)
    }

    fun remove(mangaId: Long?) {
        mangaId ?: return
        val hadRatio = coverRatioMap.remove(mangaId) != null
        val hadColor = coverColorMap.remove(mangaId) != null
        coverSeedMap.remove(mangaId)
        if (hadRatio || hadColor) hasUnsavedChanges = true
    }

    fun addCoverRatio(manga: Manga, ratio: Float) {
        addCoverRatio(manga.id, ratio)
    }

    fun addCoverRatio(mangaId: Long?, ratio: Float) {
        mangaId ?: return
        if (coverRatioMap.put(mangaId, ratio) != ratio) hasUnsavedChanges = true
    }

    fun addCoverColor(manga: Manga, @ColorInt color: Int, @ColorInt textColor: Int) {
        addCoverColor(manga.id, color, textColor)
    }

    fun addCoverColor(mangaId: Long?, @ColorInt color: Int, @ColorInt textColor: Int) {
        mangaId ?: return
        val colors = color to textColor
        if (coverColorMap.put(mangaId, colors) != colors) hasUnsavedChanges = true
    }

    fun getColors(manga: Manga): Pair<Int, Int>? = getColors(manga.id)

    fun getColors(mangaId: Long?): Pair<Int, Int>? {
        return coverColorMap[mangaId]
    }

    fun getRatio(manga: Manga): Float? {
        return coverRatioMap[manga.id]
    }

    fun setVibrantColor(mangaId: Long?, @ColorInt color: Int?) {
        mangaId ?: return

        if (color == null) {
            vibrantCoverColorMap.remove(mangaId)
            return
        }

        vibrantCoverColorMap[mangaId] = color
    }

    fun getVibrantColor(mangaId: Long?): Int? {
        return vibrantCoverColorMap[mangaId]
    }

    fun savePrefs() {
        if (!hasUnsavedChanges) return
        hasUnsavedChanges = false
        scope.launch {
            val mapCopy = coverRatioMap.toMap()
            preferences.coverRatios().set(mapCopy.map { "${it.key}|${it.value}" }.toSet())
            val mapColorCopy = coverColorMap.toMap()
            preferences.coverColors().set(
                mapColorCopy.map { (id, colors) ->
                    SavedCoverColors(id, colors.first, colors.second, coverSeedMap[id]).toString()
                }.toSet(),
            )
        }
    }
}

/** @param modifiedAt when the file of the cover had last been changed */
internal data class CoverSeed(@ColorInt val color: Int, val modifiedAt: Long)

/** The colors of a cover, as they are kept in the preferences. Older versions didn't keep the [seed] */
internal data class SavedCoverColors(
    val mangaId: Long,
    @ColorInt val color: Int,
    @ColorInt val textColor: Int,
    val seed: CoverSeed?,
) {
    override fun toString() =
        listOfNotNull(mangaId, color, textColor, seed?.color, seed?.modifiedAt).joinToString("|")

    companion object {
        fun parse(saved: String): SavedCoverColors? {
            val parts = saved.split("|")
            val seedColor = parts.getOrNull(3)?.toIntOrNull()
            val modifiedAt = parts.getOrNull(4)?.toLongOrNull()
            return SavedCoverColors(
                mangaId = parts.first().toLongOrNull() ?: return null,
                color = parts.getOrNull(1)?.toIntOrNull() ?: return null,
                textColor = parts.getOrNull(2)?.toIntOrNull() ?: 0,
                seed = if (seedColor != null && modifiedAt != null) CoverSeed(seedColor, modifiedAt) else null,
            )
        }
    }
}
