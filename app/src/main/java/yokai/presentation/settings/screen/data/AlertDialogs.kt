package yokai.presentation.settings.screen.data

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hippo.unifile.UniFile
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.data.backup.BackupFileValidator
import eu.kanade.tachiyomi.data.backup.BackupFileValidator.Results
import eu.kanade.tachiyomi.data.backup.create.BackupCreatorJob
import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreJob
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.system.withIOContext
import yokai.domain.DialogHostState
import yokai.i18n.MR
import yokai.presentation.component.AlertDialog
import yokai.presentation.component.LabeledCheckbox
import yokai.presentation.component.LoadingRing
import yokai.presentation.theme.Size
import android.R as AR

suspend fun DialogHostState.awaitRestoreBackup(
    context: Context,
    uri: Uri,
): Unit = dialog { cont ->
    val reading by produceState<Result<Results>?>(null) {
        value = withIOContext {
            try {
                Result.success(BackupFileValidator().validate(context, uri))
            } catch (e: IllegalStateException) {
                Result.failure(e)
            }
        }
    }
    val results = reading?.getOrNull()
    var options by remember { mutableStateOf(RestoreOptions()) }

    // A single one for all of it, since another one would make the screen blink
    AlertDialog(
        onDismissRequest = { cont.cancel() },
        confirmButton = {
            if (results != null) {
                TextButton(
                    enabled = options.canRestore(),
                    onClick = {
                        context.toast(MR.strings.restoring_backup)
                        BackupRestoreJob.start(context, uri, options)
                        cont.cancel()
                    },
                ) {
                    Text(text = stringResource(MR.strings.restore))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { cont.cancel() }) {
                Text(text = stringResource(AR.string.cancel))
            }
        },
        title = {
            Text(text = stringResource(if (reading?.isFailure == true) MR.strings.invalid_backup_file else MR.strings.restore_backup))
        },
        text = {
            if (results != null) {
                RestoreContent(results, options) { options = it }
            } else if (reading == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(Size.medium), verticalAlignment = Alignment.CenterVertically) {
                    LoadingRing(size = 24.dp)
                    Text(text = stringResource(MR.strings.reading_backup))
                }
            } else {
                reading?.exceptionOrNull()?.message?.let { Text(text = it) }
            }
        },
    )
}

@Composable
private fun RestoreContent(results: Results, options: RestoreOptions, onOptionsChange: (RestoreOptions) -> Unit) {
    var message = stringResource(MR.strings.restore_content_full)
    if (results.missingSources.isNotEmpty()) {
        message += "\n\n${stringResource(MR.strings.restore_missing_sources)}\n${
            results.missingSources.joinToString("\n") { "- $it" }
        }"
    }
    if (results.missingTrackers.isNotEmpty()) {
        message += "\n\n${stringResource(MR.strings.restore_missing_trackers)}\n${
            results.missingTrackers.joinToString("\n") { "- $it" }
        }"
    }
    LazyColumn {
        item {
            Text(text = message)
        }
        RestoreOptions.getEntries().forEach { option ->
            item {
                LabeledCheckbox(
                    label = stringResource(option.label),
                    checked = option.getter(options),
                    onCheckedChange = { onOptionsChange(option.setter(options, it)) },
                    enabled = option.enabled(options),
                )
            }
        }
        item {
            CleanUpOption(results, options.cleanUp) { onOptionsChange(options.copy(cleanUp = it)) }
        }
    }
}

/** Asks whether to leave out what's of no use, and says what that is */
@Composable
private fun CleanUpOption(results: Results, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val extras = listOfNotNull(
        stringResource(MR.strings.clean_up_entries, results.extraEntries).takeIf { results.extraEntries > 0 },
        stringResource(MR.strings.clean_up_source_settings, results.extraSettings).takeIf { results.extraSettings > 0 },
    )
    Column(
        modifier = Modifier
            .padding(top = Size.small)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.large)
            .padding(Size.medium),
    ) {
        Text(text = stringResource(MR.strings.clean_up_backup), style = MaterialTheme.typography.titleSmall)
        Text(
            text = if (extras.isEmpty()) {
                stringResource(MR.strings.clean_up_nothing)
            } else {
                stringResource(MR.strings.clean_up_info) + extras.joinToString("") { "\n- $it" }
            },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = Size.tiny),
        )
        if (extras.isNotEmpty()) {
            LabeledCheckbox(
                label = stringResource(MR.strings.clean_up_confirm),
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

suspend fun DialogHostState.awaitCreateBackup(
    context: Context,
    uri: Uri,
): Unit = dialog { cont ->
    var options by remember { mutableStateOf(BackupOptions()) }

    AlertDialog(
        onDismissRequest = { cont.cancel() },
        confirmButton = {
            TextButton(onClick = {
                val actualUri = UniFile.fromUri(context, uri)?.createFile(Backup.getBackupFilename())?.uri
                if (actualUri == null) {
                    context.toast(MR.strings.invalid_location_generic)
                    return@TextButton
                }
                context.toast(MR.strings.creating_backup)
                BackupCreatorJob.startNow(context, actualUri, options)
                cont.cancel()
            }) {
                Text(stringResource(MR.strings.create))
            }
        },
        dismissButton = {
            TextButton(onClick = { cont.cancel() }) {
                Text(stringResource(MR.strings.cancel))
            }
        },
        title = { Text(text = stringResource(MR.strings.create_backup)) },
        text = {
            Box {
                val state = rememberLazyListState()
                LazyColumn(state = state) {
                    BackupOptions.getEntries().forEach { option ->
                        item {
                            LabeledCheckbox(
                                label = stringResource(option.label),
                                checked = option.getter(options),
                                onCheckedChange = { options = option.setter(options, it) },
                                enabled = option.enabled(options),
                            )
                        }
                    }
                }
            }
        },
    )
}
