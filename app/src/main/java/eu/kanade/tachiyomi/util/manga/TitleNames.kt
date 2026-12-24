package eu.kanade.tachiyomi.util.manga

import eu.kanade.tachiyomi.domain.manga.models.Manga
import java.lang.Character.UnicodeScript.LATIN
import java.text.Normalizer

/** Every name that a title goes by, for comparing: its own, and the others that its description lists */
internal fun Manga.comparableNames(): Set<String> =
    // The user may have renamed it
    (listOf(title, originalTitle) + alternativeNames(originalDescription))
        .mapNotNullTo(HashSet()) { it.toComparableName() }

/** What else to look for it by in other sources. Each one is another search, so only the ones most likely to work */
internal fun Manga.otherNames(): List<String> =
    (listOf(originalTitle) + alternativeNames(originalDescription))
        .filter { name -> name.all { !it.isLetter() || Character.UnicodeScript.of(it.code) == LATIN } }
        .distinctBy { it.toComparableName() }
        // A single short word would find other titles
        .filter { (it.toComparableName()?.length ?: 0) >= MIN_SEARCH_LENGTH }
        .filterNot { it.toComparableName() == title.toComparableName() }
        .take(MAX_OTHER_NAMES)

/** The names that sources put in the description, in a list of "Alternative titles" and the like */
internal fun alternativeNames(description: String?): List<String> {
    if (description.isNullOrBlank()) return emptyList()
    val text = description.replace("\r", "")
    return alternativeNamesLabel.findAll(text).flatMap { label ->
        val rest = text.substring(label.range.last + 1)
        val names = rest.substringBefore('\n').ifBlank { rest.trimStart().substringBefore("\n\n") }.trim()
        // A name can have a comma, so it only tells them apart when there's nothing else that could
        names.split(if (strongSeparators.containsMatchIn(names)) strongSeparators else commas)
    }.map { it.trim(' ', '-', '*', '_') }.filter(String::isNotEmpty).toList()
}

/** Accents, capitals, spaces and punctuation don't tell names apart. Null when it's too short to tell anything */
internal fun String.toComparableName(): String? =
    Normalizer.normalize(this, Normalizer.Form.NFKD)
        .lowercase()
        .filter(Char::isLetterOrDigit)
        .takeIf { it.length >= MIN_LENGTH }

private const val MIN_LENGTH = 4
private const val MIN_SEARCH_LENGTH = 8
private const val MAX_OTHER_NAMES = 2

private val strongSeparators = Regex("[\\n;|•]|\\s/\\s")
private val commas = Regex(",")

/** On its own line or at the start of one, with whatever marks a list or bold text around it */
private val alternativeNamesLabel = Regex(
    "^[^\\p{L}\\n]*(?:" +
        listOf(
            "alt(?:ernat\\w*)?\\.? (?:names?|titles?)",
            "(?:associated|other) (?:names?|titles?)",
            "synonyms?",
            "also known as",
            "(?:nomes?|nombres?|t[ií]tulos?) alternativos?",
            "(?:outros|otros) (?:nomes|nombres|t[ií]tulos)",
            "sin[oôó]nimos?",
            "tamb[eé]m conhecid[oa]s? (?:como|por)",
        ).joinToString("|") +
        ")(?:[^\\p{L}\\n]*:[^\\p{L}\\p{N}\\n]*|[^\\p{L}\\n]*$)",
    setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
)
