package eu.kanade.tachiyomi.util.manga

import eu.kanade.tachiyomi.domain.manga.models.Manga
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import yokai.domain.manga.interactor.GetManga

/** @param hasSameName or it was found by its cover or by another of its names, and could be something else */
internal data class LibraryMatch(val manga: Manga, val hasSameName: Boolean)

/** Finds what is already in the library, even when each source calls it by a name of its own, as in translations */
internal class LibraryMatcher(
    private val getManga: GetManga,
    private val coverFingerprints: CoverFingerprints,
) {
    private val dispatcher = Dispatchers.Default.limitedParallelism(4)

    suspend fun find(manga: Manga): LibraryMatch? {
        getManga.awaitDuplicateFavorite(manga.title, manga.source)?.let { return LibraryMatch(it, true) }
        return withContext(dispatcher) {
            // Whoever is adding a title waits for this
            withTimeoutOrNull(TIMEOUT_MS) {
                val library = getManga.awaitFavorites().filter { it.id != manga.id }
                findByName(manga, library) ?: findByCover(manga, library)
            }
        }
    }

    private fun findByName(manga: Manga, library: List<Manga>): LibraryMatch? {
        val names = manga.comparableNames()
        if (names.isEmpty()) return null
        // A source has its reasons to have two of the same name, as when one of them is in color
        val found = library.find { it.source != manga.source && it.comparableNames().any(names::contains) }
        return found?.let { LibraryMatch(it, it.title.toComparableName() == manga.title.toComparableName()) }
    }

    private suspend fun findByCover(manga: Manga, library: List<Manga>): LibraryMatch? {
        if (library.isEmpty()) return null
        val fingerprint = coverFingerprints.of(manga) ?: return null
        val sameCover = coroutineScope {
            library.map { async { it to coverFingerprints.ofLibrary(it)?.differenceFrom(fingerprint) } }.awaitAll()
        }.filter { (_, difference) -> difference != null && difference <= CoverFingerprint.MAX_DIFFERENCE }
        // Then it's the image that a source has for the titles without a cover
        if (sameCover.size > MAX_WITH_SAME_COVER) return null
        return sameCover.minByOrNull { (_, difference) -> difference!! }?.let { LibraryMatch(it.first, false) }
    }

    private companion object {
        const val TIMEOUT_MS = 4000L
        const val MAX_WITH_SAME_COVER = 3
    }
}
