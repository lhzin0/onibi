package yokai.presentation.onboarding.steps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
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
import yokai.presentation.settings.screen.data.pickerUriOf
import yokai.presentation.settings.screen.data.storageLocationPicker
import yokai.presentation.theme.Size
import yokai.util.secondaryItemAlpha

internal class StorageStep : OnboardingStep {

    private val storagePref: StoragePreferences by injectLazy()
    private val defaultFolder by lazy { injectLazy<AndroidStorageFolderProvider>().value.directory() }

    override var isComplete by mutableStateOf(false)
        private set

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val handler = LocalUriHandler.current

        val pickFolder = storageLocationPicker(storagePref.baseStorageDirectory())
        val location by storagePref.baseStorageDirectory().collectAsState()
        val isPicked = remember(location) { storagePref.baseStorageDirectory().isSet() }
        LaunchedEffect(isPicked) { isComplete = isPicked }

        var folderExists by remember { mutableStateOf(defaultFolder.isDirectory) }
        // Apps can't create a folder outside of the shared ones by themselves, only through the picker
        val createFolder = rememberLauncherForActivityResult(CreateFolder) { folder ->
            if (folder != null) {
                folderExists = true
                pickFolder.launch(folder)
            }
        }

        fun openPicker(open: () -> Unit) = try {
            open()
        } catch (e: ActivityNotFoundException) {
            context.toast(MR.strings.file_picker_error)
        }

        Column(
            modifier = Modifier.padding(Size.medium).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Size.small),
        ) {
            val appName = stringResource(MR.strings.app_name)
            Text(
                when {
                    isPicked -> stringResource(
                        MR.strings.onboarding_storage_info,
                        appName,
                        storageLocationText(storagePref.baseStorageDirectory()),
                    )

                    folderExists -> stringResource(MR.strings.onboarding_storage_existing, appName, defaultFolder.path)

                    else -> stringResource(MR.strings.onboarding_storage_new, appName, defaultFolder.path)
                },
                style = MaterialTheme.typography.bodyMedium,
            )

            if (!isPicked) {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        openPicker {
                            if (folderExists) {
                                pickFolder.launch(pickerUriOf(defaultFolder.toUri()))
                            } else {
                                createFolder.launch(defaultFolder.name)
                            }
                        }
                    },
                ) {
                    Text(
                        if (folderExists) {
                            stringResource(MR.strings.onboarding_storage_action_reuse)
                        } else {
                            stringResource(MR.strings.onboarding_storage_action_create, defaultFolder.name)
                        },
                    )
                }
            }
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { openPicker { pickFolder.launch(pickerUriOf(location.toUri())) } },
            ) {
                Text(stringResource(MR.strings.onboarding_storage_action_select))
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

    /** Opens the picker at the root of the storage, with the name of the folder already filled in */
    private object CreateFolder : ActivityResultContracts.CreateDocument(DocumentsContract.Document.MIME_TYPE_DIR) {
        override fun createIntent(context: Context, input: String): Intent =
            super.createIntent(context, input).putExtra(DocumentsContract.EXTRA_INITIAL_URI, ROOT)
    }
}

private val ROOT: Uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:")
