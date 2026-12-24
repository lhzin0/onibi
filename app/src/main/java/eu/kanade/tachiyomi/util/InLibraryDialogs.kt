package eu.kanade.tachiyomi.util

import android.app.Activity
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.ui.migration.MigrationFlags
import eu.kanade.tachiyomi.util.lang.asButton
import eu.kanade.tachiyomi.util.manga.LibraryMatch
import eu.kanade.tachiyomi.util.system.materialAlertDialog
import eu.kanade.tachiyomi.util.system.setCustomTitleAndMessage
import eu.kanade.tachiyomi.util.system.withIOContext
import eu.kanade.tachiyomi.util.system.withUIContext
import eu.kanade.tachiyomi.util.view.setNegativeButton
import eu.kanade.tachiyomi.util.view.setNeutralButton
import eu.kanade.tachiyomi.util.view.setPositiveButton
import eu.kanade.tachiyomi.util.view.setTitle
import kotlinx.coroutines.suspendCancellableCoroutine
import yokai.i18n.MR
import yokai.util.lang.getString
import kotlin.coroutines.resume
import android.R as AR

internal enum class InLibraryChoice { SHOW, ADD, MIGRATE, REMOVE }

internal class MigrationChoice(val flags: Int, val replace: Boolean)

/** Of a title that is itself in the library. Null when the user gives up */
internal suspend fun Activity.askAboutTitleInLibrary(manga: Manga, sourceName: String): InLibraryChoice? = choose(
    MR.strings.already_in_library,
    getString(MR.strings.in_library_from_source, manga.title, sourceName),
    listOfNotNull(
        InLibraryChoice.SHOW to getString(MR.strings.open),
        (InLibraryChoice.MIGRATE to getString(MR.strings.migrate_to_another_source)).takeUnless { manga.isLocal() },
        InLibraryChoice.REMOVE to getString(MR.strings.remove_from_library),
    ),
)

/** Of a title that isn't in the library, but whose [match] is. Null when the user gives up */
internal suspend fun Activity.askAboutLibraryMatch(
    match: LibraryMatch,
    matchSourceName: String,
    newSourceName: String,
): InLibraryChoice? = choose(
    if (match.hasSameName) MR.strings.already_in_library else MR.strings.seems_already_in_library,
    getString(
        if (match.hasSameName) MR.strings.in_library_from_source else MR.strings.in_library_by_another_name,
        match.manga.title,
        matchSourceName,
    ),
    listOf(
        InLibraryChoice.SHOW to getString(MR.strings.open_the_one_in_library),
        InLibraryChoice.MIGRATE to getString(MR.strings.migrate_to_, newSourceName),
        InLibraryChoice.ADD to getString(MR.strings.add_anyway),
    ),
)

/** What of [old] goes along, and whether it leaves the library. Null when the user gives up */
internal suspend fun Activity.askWhatToMigrate(old: Manga): MigrationChoice? {
    val titles = withIOContext { MigrationFlags.titles(this@askWhatToMigrate, old) }
    val (replace, enabled) = awaitDialog<Pair<Boolean, Array<Boolean>>> { answer ->
        fun answerWith(dialog: AlertDialog, replace: Boolean) =
            answer(replace to titles.indices.map(dialog.listView::isItemChecked).toTypedArray())

        setTitle(MR.strings.migration)
        setMultiChoiceItems(titles, BooleanArray(titles.size) { true }, null)
        setPositiveButton(MR.strings.migrate) { dialog, _ -> answerWith(dialog as AlertDialog, true) }
        setNegativeButton(AR.string.copy) { dialog, _ -> answerWith(dialog as AlertDialog, false) }
        setNeutralButton(MR.strings.cancel, null)
    } ?: return null
    return withIOContext { MigrationChoice(MigrationFlags.getFlagsFromPositions(enabled, old), replace) }
}

private suspend fun Activity.choose(
    title: StringResource,
    message: String,
    choices: List<Pair<InLibraryChoice, String>>,
): InLibraryChoice? = awaitDialog { answer ->
    setCustomTitleAndMessage(title, message)
    setItems(choices.map { (_, label) -> label.asButton(context) }.toTypedArray()) { _, i -> answer(choices[i].first) }
    setNegativeButton(MR.strings.cancel, null)
}

/** Suspends until the dialog is gone, which is also what happens when whoever asked leaves */
private suspend fun <T : Any> Activity.awaitDialog(
    build: MaterialAlertDialogBuilder.(answer: (T) -> Unit) -> Unit,
): T? = withUIContext {
    suspendCancellableCoroutine { continuation ->
        var answer: T? = null
        val dialog = materialAlertDialog()
            .apply { build { answer = it } }
            .setOnDismissListener { if (continuation.isActive) continuation.resume(answer) }
            .show()
        continuation.invokeOnCancellation { dialog.dismiss() }
    }
}
