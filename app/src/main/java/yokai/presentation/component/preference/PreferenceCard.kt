package yokai.presentation.component.preference

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.getResourceColor

/** The part of a card of settings that's behind one of its rows, as these are items of a lazy list */
@Composable
fun PreferenceCard(
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    hasIcon: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val color = remember(context) { Color(context.getResourceColor(R.attr.colorSettingsCard)) }
    val dividerColor = colorResource(R.color.panel_card_surface)
    val corner = dimensionResource(R.dimen.settings_card_corner)
    val top = if (isFirst) corner else 0.dp
    val bottom = if (isLast) corner else 0.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(R.dimen.settings_card_margin))
            .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
            .background(color)
            .drawBehind {
                if (isLast) return@drawBehind
                val inset = 16.dp.toPx()
                // From where the text does, as on the other pages
                val start = if (hasIcon) 72.dp.toPx() else inset
                val y = size.height - 0.5.dp.toPx()
                val isRtl = layoutDirection == LayoutDirection.Rtl
                drawLine(
                    color = dividerColor,
                    start = Offset(if (isRtl) inset else start, y),
                    end = Offset(size.width - (if (isRtl) start else inset), y),
                    strokeWidth = 1.dp.toPx(),
                )
            },
    ) {
        content()
    }
}
