package yokai.presentation.settings.screen.data

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import co.touchlab.kermit.Logger
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.sync.SyncError
import eu.kanade.tachiyomi.data.sync.SyncJob
import eu.kanade.tachiyomi.util.relativeTimeSpanString
import eu.kanade.tachiyomi.util.system.launchNonCancellableIO
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.system.withUIContext
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.domain.backup.SyncPreferences
import yokai.i18n.MR
import yokai.presentation.component.preference.Preference

@Composable
fun getSyncGroup(): Preference.PreferenceGroup {
    val preferences = remember { Injekt.get<SyncPreferences>() }
    val file by preferences.file().collectAsState()
    return Preference.PreferenceGroup(
        title = stringResource(MR.strings.sync_between_devices),
        preferenceItems = if (file.isEmpty()) chooseFile() else syncing(preferences),
    )
}

@Composable
private fun chooseFile() = run {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun use(uri: Uri?) {
        uri ?: return
        scope.launchNonCancellableIO {
            try {
                SyncJob.turnOn(context.applicationContext, uri)
            } catch (e: SecurityException) {
                Logger.e(e) { "The sync file can't be kept" }
                withUIContext { context.toast(MR.strings.sync_error_not_kept, Toast.LENGTH_LONG) }
            }
        }
    }

    val createFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
        ::use,
    )
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), ::use)

    fun pick(launch: () -> Unit) = try {
        launch()
    } catch (e: ActivityNotFoundException) {
        context.toast(MR.strings.file_picker_error)
    }

    persistentListOf(
        Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.sync_create_file),
            subtitle = stringResource(MR.strings.sync_create_file_summary),
            onClick = { pick { createFile.launch(SyncJob.FILE_NAME) } },
        ),
        Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.sync_open_file),
            subtitle = stringResource(MR.strings.sync_open_file_summary),
            onClick = { pick { openFile.launch(arrayOf("*/*")) } },
        ),
        Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.sync_info)),
    )
}

@Composable
private fun syncing(preferences: SyncPreferences) = run {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lastSync by preferences.lastSync().collectAsState()
    val lastError by preferences.lastError().collectAsState()
    val isRunning by remember { SyncJob.isRunningFlow(context) }.collectAsState(false)
    val error = SyncError.entries.find { it.name == lastError }

    persistentListOf(
        Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.sync_now),
            subtitle = when {
                isRunning -> stringResource(MR.strings.syncing)
                error != null -> stringResource(error.message)
                else -> stringResource(MR.strings.last_sync_, relativeTimeSpanString(lastSync))
            },
            enabled = !isRunning,
            onClick = { SyncJob.startNow(context) },
        ),
        Preference.PreferenceItem.SwitchPreference(
            pref = preferences.whenOpening(),
            title = stringResource(MR.strings.sync_when_opening),
        ),
        Preference.PreferenceItem.ListPreference(
            pref = preferences.interval(),
            title = stringResource(MR.strings.sync_frequency),
            entries = persistentMapOf(
                0 to stringResource(MR.strings.manual),
                6 to stringResource(MR.strings.every_6_hours),
                12 to stringResource(MR.strings.every_12_hours),
                24 to stringResource(MR.strings.daily),
            ),
            onValueChanged = {
                SyncJob.setupTask(context, it)
                true
            },
        ),
        Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.sync_stop),
            subtitle = stringResource(MR.strings.sync_stop_summary),
            onClick = { scope.launchNonCancellableIO { SyncJob.turnOff(context.applicationContext) } },
        ),
        Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.sync_info)),
    )
}
