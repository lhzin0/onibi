package yokai.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.getResourceColor
import yokai.presentation.theme.Size
import yokai.util.secondaryItemAlpha

@Composable
fun InfoScreen(
    icon: ImageVector,
    headingText: String,
    subtitleText: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    acceptText: String,
    onAcceptClick: () -> Unit,
    canAccept: Boolean,
    rejectText: String? = null,
    onRejectClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    InfoScreen(
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier
                    .padding(bottom = Size.small)
                    .size(Size.huge),
                tint = tint,
            )
        },
        headingText = headingText,
        subtitleText = subtitleText,
        acceptText = acceptText,
        onAcceptClick = onAcceptClick,
        canAccept = canAccept,
        rejectText = rejectText,
        onRejectClick = onRejectClick,
        content = content,
    )
}

@Composable
fun InfoScreen(
    icon: @Composable () -> Unit,
    headingText: String,
    subtitleText: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    acceptText: String,
    onAcceptClick: () -> Unit,
    canAccept: Boolean,
    rejectText: String? = null,
    onRejectClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        bottomBar = {
            Column(
                modifier =
                Modifier
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                    .padding(
                        horizontal = Size.medium,
                        vertical = Size.small,
                    ),
                verticalArrangement = Arrangement.spacedBy(Size.small),
            ) {
                Button(
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    enabled = canAccept,
                    colors = ButtonDefaults.buttonColors(containerColor = tint),
                    onClick = onAcceptClick,
                ) {
                    Text(text = acceptText)
                }
                if (rejectText != null && onRejectClick != null) {
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        onClick = onRejectClick,
                    ) {
                        Text(text = rejectText)
                    }
                }
            }
        },
    ) { paddingValues ->
        // Status bar scrim
        Box(
            modifier = Modifier
                .zIndex(2f)
                .secondaryItemAlpha()
                .background(MaterialTheme.colorScheme.background)
                .fillMaxWidth()
                .height(paddingValues.calculateTopPadding()),
        )

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .padding(paddingValues)
                .padding(top = Size.huge)
                .padding(horizontal = Size.medium),
        ) {
            icon()

            Text(
                text = headingText,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitleText,
                modifier = Modifier
                    .secondaryItemAlpha()
                    .padding(vertical = Size.small),
                style = MaterialTheme.typography.bodyMedium,
                letterSpacing = 0.sp,
            )

            content()
        }
    }
}

/** Same as the cards of the settings */
@Composable
fun InfoCard(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .padding(vertical = Size.small)
            .clip(RoundedCornerShape(dimensionResource(R.dimen.settings_card_corner)))
            .fillMaxWidth()
            .background(Color(LocalContext.current.getResourceColor(R.attr.colorSettingsCard))),
        content = content,
    )
}

@Preview
@Composable
private fun InfoScreenPreview() {
    InfoScreen(
        icon = Icons.Outlined.RocketLaunch,
        headingText = "Welcome!",
        subtitleText = "Subtitle",
        acceptText = "Accept",
        onAcceptClick = {},
        canAccept = true,
        rejectText = "Reject",
        onRejectClick = {},
    ) {
        Text(text = "Hello World")
    }
}
