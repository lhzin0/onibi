package yokai.presentation.extension.repo.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.getResourceColor
import yokai.domain.extension.repo.model.ExtensionRepo
import yokai.i18n.MR

@Composable
fun ExtensionRepoItem(
    extensionRepo: ExtensionRepo,
    onDeleteClick: (String) -> Unit,
    onEditClick: (String, String) -> Unit,
    onCopyUrl: (String) -> Unit,
) {
    val url = extensionRepo.indexUrl ?: extensionRepo.baseUrl
    var editedUrl by remember(url) { mutableStateOf<String?>(null) }

    Row(
        modifier = Modifier
            .combinedClickable(onClick = {}, onLongClick = { onCopyUrl(url) })
            .heightIn(min = 72.dp)
            .padding(start = dimensionResource(R.dimen.row_side_margin), end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExtensionRepoIcon(extensionRepo.iconUrl)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(
                text = extensionRepo.name,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            editedUrl?.let { edited ->
                OutlinedTextField(
                    value = edited,
                    onValueChange = { editedUrl = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
            } ?: Text(
                text = url.removePrefix("https://"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (editedUrl == null) {
            RepoButton(R.drawable.ic_edit_24dp, MR.strings.edit) { editedUrl = url }
            RepoButton(R.drawable.ic_delete_24dp, MR.strings.delete) { onDeleteClick(extensionRepo.baseUrl) }
        } else {
            RepoButton(R.drawable.ic_close_24dp, MR.strings.cancel) { editedUrl = null }
            RepoButton(R.drawable.ic_check_24dp, MR.strings.save) {
                val newUrl = editedUrl.orEmpty().trim()
                if (newUrl.isNotEmpty() && newUrl != url) onEditClick(extensionRepo.baseUrl, newUrl)
                // An address that leads to the saved one changes nothing in the row, so nothing else would close it
                editedUrl = null
            }
        }
    }
}

@Composable
private fun ExtensionRepoIcon(iconUrl: String?) {
    var failed by remember(iconUrl) { mutableStateOf(false) }
    if (iconUrl != null && !failed) {
        AsyncImage(
            model = iconUrl,
            contentDescription = null,
            onError = { failed = true },
            modifier = Modifier.size(24.dp).clip(MaterialTheme.shapes.extraSmall),
        )
    } else {
        Icon(
            painter = painterResource(R.drawable.ic_extension_24dp),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
        )
    }
}

/** Looks like the search bar of the main pages */
@Composable
fun ExtensionRepoInput(
    inputText: String,
    inputHint: String,
    onInputChange: (String) -> Unit,
    onAddClick: (String) -> Unit,
) {
    val surface = Color(LocalContext.current.getResourceColor(R.attr.colorFloatingSurface))
    OutlinedTextField(
        value = inputText,
        onValueChange = onInputChange,
        placeholder = { Text(inputHint) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_link_24dp), contentDescription = null) },
        trailingIcon = {
            if (inputText.isNotBlank()) {
                RepoButton(R.drawable.ic_add_24dp, MR.strings.add, MaterialTheme.colorScheme.secondary) { onAddClick(inputText) }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = surface,
            unfocusedContainerColor = surface,
            focusedBorderColor = MaterialTheme.colorScheme.secondary,
            unfocusedBorderColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun RepoButton(
    @DrawableRes icon: Int,
    description: StringResource,
    tint: Color = LocalContentColor.current,
    onClick: () -> Unit,
) {
    IconButton(onClick) {
        Icon(painterResource(icon), contentDescription = stringResource(description), tint = tint)
    }
}
