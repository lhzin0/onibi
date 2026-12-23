package eu.kanade.tachiyomi.data.track

import eu.kanade.tachiyomi.data.track.model.TrackSearch
import yokai.util.normalizedLevenshteinSimilarity
import java.text.Normalizer

/**
 * Finds an entry of a tracker when its title says nothing to it. They only know the original name and
 * a few of the translated ones, while many sources go by the name in their own language.
 */
class TrackFinder(
    private val service: TrackService,
    /** Tells the original title of a translated one. Only used when nothing else brought the entry */
    private val mainTitlesOf: suspend (String) -> List<String>,
) {

    /** @param clue what brought the [entries], or null when it was the title itself */
    class Result(val entries: List<TrackSearch>, val clue: String?)

    /**
     * @param linkedTitles names that the same entry has in other trackers. They come first, as some
     * services answer to a name that they don't know with whatever is close to it
     * @param otherTitles names to look for when the title isn't enough
     * @param people who made it, in the order in which they are looked for
     */
    suspend fun find(
        title: String,
        linkedTitles: List<String>,
        otherTitles: List<String>,
        people: List<String>,
    ): Result {
        val names = linkedTitles + title + otherTitles.take(MAX_CLUES)
        findByName(title, names)?.let { return it }
        findByName(title, mainTitlesOf(title).filter { it !in names }.take(MAX_CLUES))?.let { return it }
        people.distinct().take(MAX_CLUES).forEach { person ->
            spellingsOf(person).forEach { name ->
                service.searchByAuthor(name).takeIf { it.isNotEmpty() }?.let { return Result(it, person) }
            }
        }
        return Result(emptyList(), null)
    }

    private suspend fun findByName(title: String, names: List<String>): Result? {
        names.distinctBy { it.lowercase() }.forEach { name ->
            service.search(name).takeIf { it.isNotEmpty() }
                ?.let { return Result(it, name.takeUnless { it.equals(title, ignoreCase = true) }) }
        }
        return null
    }

    companion object {
        private const val MAX_CLUES = 4

        private const val TITLES = "(?:t[ií]tulos?|nomes?|names?|titles?)"
        private const val KINDS = "(?:alternativ[oe]s?|original|originais|associad[oa]s?|associated|other|outros|" +
            "(?:em )?ingl[eê]s|english)"
        private val otherTitlesRegex =
            Regex(
                """^\W*(?:$KINDS $TITLES|$TITLES $KINDS|synonyms|sin[oô]nimos)\W*:\s*(.+)$""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
            )
        private val separators = Regex("""\s*[;|/•\n]\s*""")
        private val peopleSeparators = Regex("""\s*[,;|/&]\s*""")
        private val loneU = Regex("""(?<![aeio])u(?![aeiou])""")
        private val note = Regex("""\s*\([^)]*\)\s*$""")
        private val accents = Regex("""\p{M}+""")

        /** The other names that some sources write in the description */
        fun titlesIn(description: String?): List<String> = otherTitlesRegex.findAll(description.orEmpty())
            .flatMap { match ->
                val names = match.groupValues[1].trim()
                // Commas are common in titles too, so they only count when there's nothing else
                if (separators.containsMatchIn(names)) names.split(separators) else names.split(", ")
            }
            .map { it.trim() }
            .filter { it.length > 1 }
            .toList()

        fun peopleIn(vararg credits: String?): List<String> = credits.filterNotNull()
            .flatMap { it.split(peopleSeparators) }
            .map { it.trim() }
            .filter { it.length > 2 }
            .distinctBy { it.lowercase() }

        /** Whether [name] is [title], leaving out what tells its language and the other name it may have before */
        fun isSameTitle(name: String, title: String): Boolean {
            val bareName = name.replace(note, "")
            return wordsOf(title).isNotEmpty() &&
                wordsOf(title) in listOf(wordsOf(bareName), wordsOf(bareName.substringAfterLast(" - ")))
        }

        /** Korean names go either way, such as Juwoon and Joowoon, and trackers only find the one they have */
        fun spellingsOf(person: String): List<String> = listOf(person, person.replace(loneU, "oo")).distinct()

        /** Whether both are the same name, in any order and give or take how it was romanized */
        fun isSamePerson(name: String, other: String): Boolean {
            val words = wordsOf(name)
            val otherWords = wordsOf(other)
            if (words.isEmpty() || words.size != otherWords.size) return false
            return words.all { word -> otherWords.any { normalizedLevenshteinSimilarity(word, it) >= 0.6 } }
        }

        private fun wordsOf(name: String) = Normalizer.normalize(name.lowercase(), Normalizer.Form.NFD)
            .replace(accents, "")
            .replace("-", "")
            .split(" ")
            .filter { it.isNotBlank() }
    }
}
