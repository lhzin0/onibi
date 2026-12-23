package yokai.presentation.settings.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.ui.reader.settings.ReaderBackgroundColor
import eu.kanade.tachiyomi.ui.reader.settings.ReadingModeType
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.LNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.RightAndLeftNavigation
import eu.kanade.tachiyomi.util.system.ThemeUtil
import eu.kanade.tachiyomi.util.system.getResourceColor
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.i18n.MR

/**
 * A page and a strip on the reader, as they look with what's been chosen.
 *
 * @param hasBars whether the page was touched, to show the bars
 */
@Composable
fun ReaderPreview(hasBars: Boolean, preferences: PreferencesHelper = Injekt.get()) {
    val context = LocalContext.current
    val colors = remember { context.previewColors() }
    val theme by preferences.readerTheme().collectAsState()
    val defaultMode by preferences.defaultReadingMode().collectAsState()
    val hasPageNumber by preferences.showPageNumber().collectAsState()
    val sidePadding by preferences.webtoonSidePadding().collectAsState()
    val verticalModes by preferences.readerVerticalSeekbarModes().collectAsState()

    // The smart ones follow the page, which is white here
    val background = when (ReaderBackgroundColor.fromPreference(theme)) {
        ReaderBackgroundColor.SMART_PAGE -> Color.White
        ReaderBackgroundColor.SMART_THEME -> Color(context.getResourceColor(R.attr.readerBackground))
        else -> Color(ThemeUtil.readerBackgroundColor(theme))
    }
    val mode = ReadingModeType.fromPreference(defaultMode)
    val isStrip = ReadingModeType.isWebtoonType(defaultMode)
    val modes = listOf(
        if (isStrip) ReadingModeType.RIGHT_TO_LEFT else mode,
        if (isStrip) mode else ReadingModeType.LONG_STRIP,
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
    ) {
        modes.forEachIndexed { index, shownMode ->
            Column(Modifier.width(SCREEN_WIDTH * SCREEN_SCALE), horizontalAlignment = Alignment.CenterHorizontally) {
                Phone(background, colors, SCREEN_WIDTH, SCREEN_HEIGHT, SCREEN_SCALE) {
                    if (index == 0) {
                        MangaPage(Modifier.align(Alignment.Center).fillMaxWidth().height(540.dp))
                    } else {
                        Column(
                            Modifier
                                .wrapContentHeight(Alignment.Top, unbounded = true)
                                .padding(horizontal = SCREEN_WIDTH * (sidePadding / 100f)),
                        ) { repeat(2) { MangaPage(Modifier.fillMaxWidth().height(540.dp)) } }
                    }
                    if (hasBars) {
                        ReaderBars(colors, shownMode.prefValue.toString() in verticalModes, preferences)
                    } else if (hasPageNumber) {
                        PageNumber()
                    }
                }
                Caption(stringResource(shownMode.stringRes), isSelected = false)
            }
        }
    }
}

/** White with a dark outline, to be seen over any page */
@Composable
private fun BoxScope.PageNumber() {
    val modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
    val style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold)
    Text("3/12", modifier, Color.Black, style = style.copy(drawStyle = Stroke(width = 6f, join = StrokeJoin.Round)))
    Text("3/12", modifier, Color.White, style = style)
}

@Composable
private fun BoxScope.ReaderBars(colors: PreviewColors, isVertical: Boolean, preferences: PreferencesHelper) {
    val isOnLeft by preferences.readerVerticalSeekbarDockLeft().collectAsState()
    val heightPercent by preferences.readerVerticalSeekbarHeightPercent().collectAsState()
    Bar(colors, Modifier.padding(16.dp).height(66.dp)) {
        Spacer(Modifier.width(20.dp))
        Symbol(R.drawable.ic_arrow_back_24dp, colors.text, 26.dp)
        Label(
            text = stringResource(MR.strings.chapter_, "53"),
            color = colors.text,
            size = 20.sp,
            weight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
    Column(Modifier.align(Alignment.BottomCenter).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        if (!isVertical) {
            Bar(colors, Modifier.height(56.dp)) {
                Track(colors, Modifier.padding(horizontal = 28.dp).fillMaxWidth().height(14.dp), isVertical = false)
            }
        }
        Bar(colors, Modifier.height(66.dp), Arrangement.SpaceEvenly) {
            READER_ICONS.forEach { Symbol(it, colors.text, 26.dp) }
        }
    }
    if (isVertical) {
        // Only what's between the other bars is available
        Box(Modifier.fillMaxSize().padding(start = 16.dp, top = 98.dp, end = 16.dp, bottom = 98.dp)) {
            Box(
                modifier = Modifier
                    .align(if (isOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                    .fillMaxHeight(heightPercent / 100f)
                    .width(56.dp)
                    .background(colors.bars, CircleShape)
                    .border(1.dp, colors.text.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Track(colors, Modifier.padding(vertical = 28.dp).fillMaxHeight().width(14.dp), isVertical = true)
            }
        }
    }
}

@Composable
private fun Track(colors: PreviewColors, modifier: Modifier, isVertical: Boolean) {
    Box(
        modifier.drawBehind {
            val end = if (isVertical) Offset(center.x, size.height) else Offset(size.width, center.y)
            val start = if (isVertical) Offset(center.x, 0f) else Offset(0f, center.y)
            val thumb = start + (end - start) * 0.3f
            val gap = (end - start) / (end - start).getDistance() * 8.dp.toPx()
            val across = Offset(gap.y, gap.x) * 2f
            drawLine(colors.accent, start, thumb - gap, size.minDimension)
            drawLine(colors.text.copy(alpha = 0.25f), thumb + gap, end, size.minDimension)
            drawLine(colors.accent, thumb - across, thumb + across, 4.dp.toPx(), StrokeCap.Round)
        },
    )
}

@Composable
private fun MangaPage(modifier: Modifier) {
    Column(modifier.background(Color.White).padding(14.dp), Arrangement.spacedBy(10.dp)) {
        CoverPicture(SampleCover.PEAK, Modifier.fillMaxWidth().weight(1f))
        Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
            CoverPicture(SampleCover.STREET, Modifier.fillMaxHeight().weight(1f))
            CoverPicture(SampleCover.SUN, Modifier.fillMaxHeight().weight(1.4f))
        }
    }
}

/** Where each of the ways to divide the screen has its buttons, to be chosen by looking at them */
@Composable
fun TapZonesSection(isPaged: Boolean, preferences: PreferencesHelper = Injekt.get()) {
    val preference = if (isPaged) preferences.navigationModePager() else preferences.navigationModeWebtoon()
    val selected by preference.collectAsState()
    val invertMode by (if (isPaged) preferences.pagerNavInverted() else preferences.webtoonNavInverted()).collectAsState()
    val readingMode by preferences.defaultReadingMode().collectAsState()
    val isLeftToRight = !isPaged || ReadingModeType.fromPreference(readingMode) != ReadingModeType.RIGHT_TO_LEFT
    val default = if (isPaged && ReadingModeType.fromPreference(readingMode) != ReadingModeType.VERTICAL) {
        RightAndLeftNavigation()
    } else {
        LNavigation()
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Box(Modifier.padding(horizontal = 16.dp)) { SettingTitle(stringResource(MR.strings.tap_zones)) }
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(start = 10.dp, top = 10.dp, end = 10.dp)
                .selectableGroup(),
        ) {
            stringArrayResource(R.array.reader_nav).forEachIndexed { index, name ->
                val isSelected = index == selected
                Column(
                    modifier = Modifier
                        .width(78.dp)
                        .clip(MaterialTheme.shapes.large)
                        .selectable(isSelected, role = Role.RadioButton) { preference.set(index) }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TapZones(ViewerNavigation.of(index, default), invertMode, isLeftToRight, isSelected)
                    Caption(name, isSelected)
                }
            }
        }
        Row(Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp), Arrangement.spacedBy(16.dp)) {
            listOf(
                ViewerNavigation.NavigationRegion.PREV,
                ViewerNavigation.NavigationRegion.NEXT,
                ViewerNavigation.NavigationRegion.MENU,
            ).forEach { region ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(region.color(), CircleShape))
                    Text(
                        text = stringResource(region.nameRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TapZones(
    navigation: ViewerNavigation,
    invertMode: ViewerNavigation.TappingInvertMode,
    isLeftToRight: Boolean,
    isSelected: Boolean,
) {
    val shape = RoundedCornerShape(12.dp)
    val menu = ViewerNavigation.NavigationRegion.MENU.color()
    val zones = navigation.regions.map { it.invert(invertMode).rectF to it.type.directionalRegion(isLeftToRight).color() }
    val ring = if (isSelected) MaterialTheme.colorScheme.secondary else Color.Transparent
    Box(Modifier.border(2.dp, ring, RoundedCornerShape(16.dp)).padding(4.dp)) {
        Box(
            Modifier.size(50.dp, 88.dp).clip(shape).drawBehind {
                drawRect(menu)
                zones.forEach { (zone, color) ->
                    drawRect(color, Offset(zone.left * size.width, zone.top * size.height), Size(zone.width() * size.width, zone.height() * size.height))
                }
            },
        )
    }
}

@Composable
private fun ViewerNavigation.NavigationRegion.color() = when (this) {
    ViewerNavigation.NavigationRegion.NEXT -> MaterialTheme.colorScheme.secondary
    ViewerNavigation.NavigationRegion.MENU -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
}

@Composable
private fun Caption(text: String, isSelected: Boolean) {
    Text(
        text = text,
        color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier = Modifier.padding(top = 6.dp),
    )
}

private val READER_ICONS = listOf(
    R.drawable.ic_format_list_numbered_24dp,
    R.drawable.ic_open_in_webview_24dp,
    R.drawable.ic_reader_rtl_24dp,
    R.drawable.ic_tune_24dp,
)

private val SCREEN_WIDTH = 390.dp
private val SCREEN_HEIGHT = 780.dp
private const val SCREEN_SCALE = 0.3f
