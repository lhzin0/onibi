package yokai.presentation.onboarding.steps

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.core.storage.AndroidStorageFolderProvider
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.helpUrl
import eu.kanade.tachiyomi.util.system.toast
import uy.kohesive.injekt.injectLazy
import yokai.domain.storage.StoragePreferences
import yokai.i18n.MR
import yokai.presentation.component.preference.storageLocationText
import yokai.presentation.settings.screen.data.storageLocationPicker
import yokai.presentation.theme.Size
import yokai.util.secondaryItemAlpha

internal class StorageStep : OnboardingStep {

    private val storagePref: StoragePreferences by injectLazy()

    private val folderProvider: AndroidStorageFolderProvider by injectLazy()
    private val suggestion by lazy { folderProvider.suggestedDirectory() }

    override val isComplete: Boolean = true

    /** Goes with the suggested folder unless another one was picked */
    override fun onNext() {
        if (storagePref.baseStorageDirectory().isSet()) return
        storagePref.baseStorageDirectory().set(folderProvider.create(suggestion).toUri().toString())
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val handler = LocalUriHandler.current

        val pickStorageLocation = storageLocationPicker(storagePref.baseStorageDirectory())
        val location by storagePref.baseStorageDirectory().collectAsState()
        val isPicked = remember(location) { storagePref.baseStorageDirectory().isSet() }

        Column(
            modifier = Modifier.padding(Size.medium).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Size.small),
        ) {
            Text(
                stringResource(
                    MR.strings.onboarding_storage_info,
                    stringResource(MR.strings.app_name),
                    if (isPicked) storageLocationText(storagePref.baseStorageDirectory()) else suggestion.path,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!isPicked) {
                Text(
                    stringResource(
                        if (AndroidStorageFolderProvider.isSuggestionKept) {
                            MR.strings.onboarding_storage_suggestion
                        } else {
                            MR.strings.onboarding_storage_suggestion_temporary
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    try {
                        pickStorageLocation.launch(null)
                    } catch (e: ActivityNotFoundException) {
                        context.toast(MR.strings.file_picker_error)
                    }
                },
            ) {
                Text(stringResource(if (isPicked) MR.strings.onboarding_storage_action_select else MR.strings.onboarding_storage_action_other))
            }

            Text(
                text = stringResource(MR.strings.onboarding_storage_help_info),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.secondaryItemAlpha().padding(top = Size.small),
            )
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    handler.openUri(
                        helpUrl("storage"),
                    )
                },
            ) {
                Text(stringResource(MR.strings.onboarding_storage_help_action))
            }
        }
    }
}
