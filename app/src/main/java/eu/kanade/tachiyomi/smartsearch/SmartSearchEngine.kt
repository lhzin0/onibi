package eu.kanade.tachiyomi.smartsearch

import eu.kanade.tachiyomi.data.database.models.create
import eu.kanade.tachiyomi.data.library.errorKind
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.util.lang.toNormalized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import uy.kohesive.injekt.injectLazy
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorKind
import yokai.domain.manga.interactor.GetManga
import yokai.domain.manga.interactor.InsertManga
import yokai.util.normalizedLevenshteinSimilarity
import java.text.Normalizer
import kotlin.coroutines.CoroutineContext

class SmartSearchEngine(
    parentContext: CoroutineContext,
    val extraSearchParams: String? = null,
) : CoroutineScope {
    override val coroutineContext: CoroutineContext = parentContext + Job() + Dispatchers.Default

    private val getManga: GetManga by injectLazy()
    private val insertManga: InsertManga by injectLazy()

    /**
     * Tries several variations of [title] against [source], from most to least specific (full
     * cleaned title first, then progressively shorter word combinations), stopping at the first
     * variation that finds an eligible candidate. A single full-title query often misses a
     * legitimate match if the source's own search doesn't rank it highly for the exact (possibly
     * noisy) title text - e.g. subtitles, alternate symbols/punctuation, or word order the
     * source's search doesn't handle well - but the shorter, more generic fallback queries (down
     * to a single word) are also much more likely to coincidentally match a completely different
     * manga. Only escalating to those once the safer full-title query comes up empty (matching
     * Mihon's regularSearch-by-default, deepSearch-as-fallback split) keeps that risk as a last
     * resort instead of blending it in with every migration.
     *
     * @param otherNames that it may have in [source] instead, as in translations. What's found by its title can match
     * them, and they are only searched for when that finds nothing.
     * @throws Exception if [source] can't be searched at all, in which case the other variations aren't tried
     */
    suspend fun smartSearch(
        source: CatalogueSource,
        title: String,
        otherNames: List<String> = emptyList(),
    ): SManga? {
        val names = listOf(title) + otherNames
        val queries = getSmartSearchQueries(cleanSmartSearchTitle(title)) +
            otherNames.map(::cleanSmartSearchTitle).filter(String::isNotEmpty)

        queries.distinct().forEach { query ->
            val builtQuery = if (extraSearchParams != null) {
                "$query ${extraSearchParams.trim()}"
            } else {
                query
            }

            val searchResults = try {
                source.getSearchManga(1, builtQuery, source.getFilterList())
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Nor would the other variations be answered
                if (e.errorKind() == LibraryUpdateErrorKind.SOURCE_UNREACHABLE) throw e
                return@forEach
            }

            val bestMatch = searchResults.mangas
                .map { result -> SearchEntry(result, names.maxOf { titleSimilarity(it, result.title) }) }
                .filter { it.dist >= MIN_SIMILARITY }
                .maxByOrNull { it.dist }

            if (bestMatch != null) return bestMatch.manga
        }

        return null
    }

    /**
     * How alike two titles are, from 0 to 1. Accents, articles, spaces and punctuation don't count, while different
     * numbers make them different ones, as in the seasons of a series.
     */
    internal fun titleSimilarity(first: String, second: String): Double {
        val (a, b) = listOf(first, second).map { cleanSmartSearchTitle(it).withoutAccents() }
        if (numbersRegex.findAll(a).map { it.value }.toList() != numbersRegex.findAll(b).map { it.value }.toList()) {
            return 0.0
        }
        return normalizedLevenshteinSimilarity(a.onlyWhatMatters(), b.onlyWhatMatters())
    }

    private fun String.onlyWhatMatters(): String {
        val words = split(" ", "-").filter { it.isNotEmpty() }
        return words.filterNot { it in articles }.ifEmpty { words }.joinToString("")
    }

    private fun String.withoutAccents() = Normalizer.normalize(this, Normalizer.Form.NFD).replace(accentsRegex, "")

    internal fun cleanSmartSearchTitle(title: String): String {
        val preTitle = title.toNormalized().lowercase()

        // Remove text in brackets
        var cleanedTitle = removeTextInBrackets(preTitle, true)
        if (cleanedTitle.length <= 5) { // Title is suspiciously short, try parsing it backwards
            cleanedTitle = removeTextInBrackets(preTitle, false)
        }

        // Strip non-special characters
        cleanedTitle = cleanedTitle.replace(titleRegex, " ")

        // Strip splitters and consecutive spaces
        cleanedTitle = cleanedTitle.trim().replace(" - ", " ").replace(consecutiveSpacesRegex, " ").trim()

        return cleanedTitle
    }

    internal fun getSmartSearchQueries(cleanedTitle: String): List<String> {
        if (cleanedTitle.isEmpty()) return emptyList()

        val splitSortedByLargest = cleanedTitle.split(" ").sortedByDescending { it.length }

        // Search cleaned title
        // Search two largest words
        // Search largest word
        val searchQueries = listOf(
            listOf(cleanedTitle),
            splitSortedByLargest.take(2),
            splitSortedByLargest.take(1),
        )

        return searchQueries
            .map { it.joinToString(" ").trim() }
            .distinct()
    }

    private fun removeTextInBrackets(text: String, readForward: Boolean): String {
        val bracketPairs = listOf(
            '(' to ')',
            '[' to ']',
            '<' to '>',
            '{' to '}',
        )
        var openingBracketPairs = bracketPairs.mapIndexed { index, (opening, _) ->
            opening to index
        }.toMap()
        var closingBracketPairs = bracketPairs.mapIndexed { index, (_, closing) ->
            closing to index
        }.toMap()

        // Reverse pairs if reading backwards
        if (!readForward) {
            val tmp = openingBracketPairs
            openingBracketPairs = closingBracketPairs
            closingBracketPairs = tmp
        }

        val depthPairs = bracketPairs.map { 0 }.toMutableList()

        val result = StringBuilder()
        for (c in if (readForward) text else text.reversed()) {
            val openingBracketDepthIndex = openingBracketPairs[c]
            if (openingBracketDepthIndex != null) {
                depthPairs[openingBracketDepthIndex]++
            } else {
                val closingBracketDepthIndex = closingBracketPairs[c]
                if (closingBracketDepthIndex != null) {
                    depthPairs[closingBracketDepthIndex]--
                } else {
                    if (depthPairs.all { it <= 0 }) {
                        result.append(c)
                    } else {
                        // In brackets, do not append to result
                    }
                }
            }
        }

        return result.toString()
    }

    /**
     * Returns a manga from the database for the given manga from network. It creates a new entry
     * if the manga is not yet in the database.
     *
     * @param sManga the manga from the source.
     * @return a manga from the database.
     */
    suspend fun networkToLocalManga(sManga: SManga, sourceId: Long): Manga {
        var localManga = getManga.awaitByUrlAndSource(sManga.url, sourceId)
        if (localManga == null) {
            val newManga = Manga.create(sManga.url, sManga.title, sourceId)
            newManga.copyFrom(sManga)
            newManga.id = insertManga.await(newManga)
            localManga = newManga
        }
        return localManga
    }

    companion object {
        /** Only leaves room for typos and spellings: migrating to another title is worse than not finding one */
        const val MIN_SIMILARITY = 0.85

        private val articles = setOf("a", "an", "the", "o", "as", "os", "um", "uma")
        private val numbersRegex = Regex("\\p{N}+")

        private val titleRegex = Regex("[^\\p{L}\\p{M}\\p{N}- ]")
        private val accentsRegex = Regex("\\p{Mn}+")
        private val consecutiveSpacesRegex = Regex(" +")
    }
}

data class SearchEntry(val manga: SManga, val dist: Double)
