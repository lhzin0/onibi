package eu.kanade.tachiyomi.data.backup

import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.data.track.TrackManager
import eu.kanade.tachiyomi.source.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.i18n.MR
import yokai.util.lang.getString

class BackupFileValidator(
    private val sourceManager: SourceManager = Injekt.get(),
    private val trackManager: TrackManager = Injekt.get(),
) {

    /**
     * Reads the whole file, which takes a while with a large library.
     *
     * @throws Exception if manga cannot be found.
     * @return what the app is missing to use the backup, and what a clean restore would leave out.
     */
    fun validate(context: Context, uri: Uri): Results {
        val summary = try {
            BackupSummary.of(BackupDecoder(context), uri)
        } catch (e: Exception) {
            throw IllegalStateException(e)
        }

        val names = summary.metadata.backupSources.associate { it.sourceId to it.name }
        // The file has the ID for a name when the source was already missing as it was created
        val (named, unnamed) = summary.entriesBySource.toList()
            .filter { (id, _) -> sourceManager.get(id) == null }
            .map { (id, count) ->
                listOf(names[id], sourceManager.getOrStub(id).name)
                    .firstOrNull { !it.isNullOrBlank() && it != id.toString() } to count
            }
            .partition { (name, _) -> name != null }
        val missingSources = named.sortedByDescending { it.second }.map { (name, count) ->
            context.getString(MR.strings.missing_source_, name!!, context.titleCount(count))
        } + listOfNotNull(
            unnamed.takeIf { it.isNotEmpty() }?.let {
                context.getString(MR.strings.missing_sources_unnamed, it.size, context.titleCount(it.sumOf { (_, count) -> count }))
            },
        )

        val missingTrackers = summary.trackerIds
            .mapNotNull { trackManager.getService(it) }
            .filter { !it.isLogged }
            .map { context.getString(it.nameRes()) }
            .sorted()

        return Results(
            missingSources = missingSources,
            missingTrackers = missingTrackers,
            extraEntries = summary.extraEntries,
            extraSettings = summary.extraSourcePreferences { sourceManager.get(it) != null }.size,
        )
    }

    private fun Context.titleCount(count: Int) = getString(MR.plurals.titles_plural, count, count)

    data class Results(
        val missingSources: List<String>,
        val missingTrackers: List<String>,
        val extraEntries: Int,
        val extraSettings: Int,
    )
}
