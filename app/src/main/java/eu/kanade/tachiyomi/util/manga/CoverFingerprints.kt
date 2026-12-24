package eu.kanade.tachiyomi.util.manga

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.domain.manga.models.Manga
import yokai.domain.manga.models.cover
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Reads the [CoverFingerprint] of covers. The ones of the library are kept while the app is open */
internal class CoverFingerprints(
    private val context: Context,
    private val coverCache: CoverCache,
) {
    private class Saved(val modifiedAt: Long, val fingerprint: CoverFingerprint?)

    private val saved = ConcurrentHashMap<String, Saved>()

    /** Only from what is already on the device, as this is asked for every title of the library */
    fun ofLibrary(manga: Manga): CoverFingerprint? {
        // The one of the source, even if the user chose another
        val file = coverCache.getCoverFile(manga.thumbnail_url)?.takeIf { it.exists() } ?: return null
        val modifiedAt = file.lastModified()
        saved[file.name]?.takeIf { it.modifiedAt == modifiedAt }?.let { return it.fingerprint }
        return read(file).also { saved[file.name] = Saved(modifiedAt, it) }
    }

    /** Of a title that may not be in the library, whose cover is most likely on the screen */
    suspend fun of(manga: Manga): CoverFingerprint? {
        if (manga.thumbnail_url.isNullOrBlank()) return null
        val request = ImageRequest.Builder(context)
            .data(manga.cover())
            .size(MIN_SIZE)
            // The pixels of the ones that are drawn by the hardware can't be read
            .allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult ?: return null
        return fingerprintOf(result.image.toBitmap())
    }

    private fun read(file: File): CoverFingerprint? = try {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        options.inSampleSize = sampleSizeOf(options.outWidth, options.outHeight)
        options.inJustDecodeBounds = false
        BitmapFactory.decodeFile(file.path, options)?.let { bitmap ->
            try {
                fingerprintOf(bitmap)
            } finally {
                bitmap.recycle()
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun fingerprintOf(bitmap: Bitmap): CoverFingerprint? {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return CoverFingerprint.of(pixels, bitmap.width, bitmap.height)
    }

    private fun sampleSizeOf(width: Int, height: Int): Int {
        var size = 1
        while (minOf(width, height) / (size * 2) >= MIN_SIZE) size *= 2
        return size
    }

    private companion object {
        /** Of the shorter side, in pixels */
        const val MIN_SIZE = 72
    }
}
