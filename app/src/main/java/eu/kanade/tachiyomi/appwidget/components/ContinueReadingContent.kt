package eu.kanade.tachiyomi.appwidget.components

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.annotation.ColorRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.appwidget.ContainerModifier
import eu.kanade.tachiyomi.appwidget.ContinueReadingItem
import eu.kanade.tachiyomi.appwidget.ContinueReadingWidget
import eu.kanade.tachiyomi.appwidget.util.appWidgetInnerRadius
import eu.kanade.tachiyomi.appwidget.util.stringResource
import eu.kanade.tachiyomi.ui.main.MainActivity
import yokai.i18n.MR
import yokai.presentation.core.Constants
import yokai.util.lang.getString

val ContinueReadingCoverWidth = 42.dp
val ContinueReadingCoverHeight = 60.dp

private const val PADDING = 12f
private const val HEADER_HEIGHT = 26f
private const val ROW_SPACING = 8f
private const val ROW_TEXT_HEIGHT = 58f

/** Fits the cover, as well as the texts next to it when they're larger */
private fun rowHeight(fontScale: Float) =
    maxOf(ContinueReadingCoverHeight.value, ROW_TEXT_HEIGHT * fontScale) + ROW_SPACING

/** @return how many series fit in [height], and whether there's room for the header above them */
fun continueReadingRows(height: Float, fontScale: Float = 1f): Pair<Int, Boolean> {
    val space = height - PADDING * 2
    val rowHeight = rowHeight(fontScale)
    val headerHeight = HEADER_HEIGHT * fontScale
    val hasHeader = space >= headerHeight + rowHeight
    val rows = ((space - if (hasHeader) headerHeight else 0f) / rowHeight).toInt()
    // The size that launchers give isn't reliable, so show at least one
    return rows.coerceIn(1, ContinueReadingWidget.MAX_ITEMS) to hasHeader
}

@Composable
fun ContinueReadingContent(items: List<ContinueReadingItem>) {
    val context = LocalContext.current
    val size = LocalSize.current
    val fontScale = context.resources.configuration.fontScale
    val (rows, hasHeader) = continueReadingRows(size.height.value, fontScale)
    val textColor = context.dayNightColor(R.color.appwidget_on_secondary_container)
    val recentsIntent = Intent(context, MainActivity::class.java).setAction(Constants.SHORTCUT_RECENTS)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    Column(
        modifier = ContainerModifier.clickable(actionStartActivity(recentsIntent)).padding(PADDING.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (items.isEmpty()) {
            Text(
                text = stringResource(MR.strings.no_recently_read_manga),
                style = TextStyle(color = textColor, fontSize = 14.sp, textAlign = TextAlign.Center),
                modifier = GlanceModifier.fillMaxWidth(),
            )
            return@Column
        }
        if (hasHeader) {
            Text(
                text = stringResource(MR.strings.continue_reading),
                style = TextStyle(color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
                modifier = GlanceModifier.fillMaxWidth().height((HEADER_HEIGHT * fontScale).dp),
            )
        }
        // With large texts, a short widget only has room for what tells the series apart
        val showsProgress = hasHeader || size.height.value - PADDING * 2 >= ROW_TEXT_HEIGHT * fontScale
        items.take(rows).forEach {
            ContinueReadingRow(it, textColor, showsProgress, showsPlay = size.width >= 200.dp)
        }
    }
}

@Composable
private fun ContinueReadingRow(
    item: ContinueReadingItem,
    textColor: ColorProvider,
    showsProgress: Boolean,
    showsPlay: Boolean,
) {
    val context = LocalContext.current
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(rowHeight(context.resources.configuration.fontScale).dp)
            .clickable(actionStartActivity(item.intent(context))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            provider = item.cover?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.appwidget_cover_error),
            contentDescription = null,
            modifier = GlanceModifier
                .size(ContinueReadingCoverWidth, ContinueReadingCoverHeight)
                .appWidgetInnerRadius(),
            contentScale = ContentScale.Crop,
        )
        Spacer(GlanceModifier.width(12.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.title,
                style = TextStyle(color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
            Text(
                text = item.chapter,
                style = TextStyle(color = textColor, fontSize = 12.sp),
                maxLines = 1,
            )
            item.progress?.takeIf { showsProgress }?.let {
                Spacer(GlanceModifier.height(6.dp))
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = it,
                        modifier = GlanceModifier.defaultWeight().height(4.dp),
                        color = textColor,
                        backgroundColor = context.dayNightColor(R.color.appwidget_on_secondary_container, alpha = 0.2f),
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        text = "${item.page + 1}/${item.pageCount}",
                        style = TextStyle(color = textColor, fontSize = 11.sp),
                        maxLines = 1,
                    )
                }
            }
        }
        if (showsPlay) {
            Spacer(GlanceModifier.width(12.dp))
            Box(
                modifier = GlanceModifier.size(40.dp).background(ImageProvider(R.drawable.appwidget_play_background)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_play_arrow_24dp),
                    contentDescription = context.getString(MR.strings.continue_reading),
                    colorFilter = ColorFilter.tint(context.dayNightColor(R.color.appwidget_secondary_container)),
                    modifier = GlanceModifier.size(24.dp),
                )
            }
        }
    }
}

/** Follows the theme of the system along with the background, without waiting for the next update */
private fun Context.dayNightColor(@ColorRes color: Int, alpha: Float = 1f): ColorProvider {
    fun of(nightMode: Int): Color {
        val configuration = Configuration(resources.configuration)
        configuration.uiMode = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightMode
        return Color(createConfigurationContext(configuration).getColor(color)).copy(alpha = alpha)
    }
    return ColorProvider(
        day = of(Configuration.UI_MODE_NIGHT_NO),
        night = of(Configuration.UI_MODE_NIGHT_YES),
    )
}
