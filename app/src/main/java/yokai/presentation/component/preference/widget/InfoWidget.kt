package yokai.presentation.component.preference.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import yokai.presentation.theme.Size
import yokai.util.secondaryItemAlpha

@Composable
internal fun InfoWidget(text: String) {
    Row(
        modifier = Modifier
            .padding(
                horizontal = PrefsHorizontalPadding,
                vertical = Size.medium,
            )
            .secondaryItemAlpha(),
        // The text starts where the ones of the rows do
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
