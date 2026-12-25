package yokai.presentation.settings.appearance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.ui.reader.settings.ReaderBottomButton
import eu.kanade.tachiyomi.ui.reader.settings.ReadingModeType
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation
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
    val background = readerBackground(preferences)
    val defaultMode by preferences.defaultReadingMode().collectAsState()
    val hasPageNumber by preferences.showPageNumber().collectAsState()
    val isFullscreen by preferences.fullscreen().collectAsState()

    val mode = ReadingModeType.fromPreference(defaultMode)
    val modes = listOf(
        if (mode.isStrip) ReadingModeType.RIGHT_TO_LEFT else mode,
        if (mode.isStrip) mode else ReadingModeType.LONG_STRIP,
    )
    PhonePair {
        modes.forEachIndexed { index, shownMode ->
            var areBarsShown by remember { mutableStateOf(hasBars) }
            Column(Modifier.width(SCREEN_WIDTH * SCREEN_SCALE), horizontalAlignment = Alignment.CenterHorizontally) {
                Phone(background, colors, Modifier, SCREEN_WIDTH, SCREEN_HEIGHT, SCREEN_SCALE) {
                    val statusBar by animateDpAsState(if (isFullscreen) 0.dp else 40.dp, moveSpec(), label = "status bar")
                    StatusBar(if (background.luminance() > 0.5f) Color.Black else Color.White, statusBar)
                    Crossfade(
                        targetState = shownMode,
                        modifier = Modifier.padding(top = statusBar),
                        animationSpec = tween(MOVE_DURATION),
                        label = "mode",
                    ) { liveMode ->
                        LiveReader(
                            mode = liveMode,
                            preferences = preferences,
                            firstPage = 2,
                            startDelay = index * HALF_A_TURN,
                            onMenu = { areBarsShown = !areBarsShown },
                            over = { page, progress ->
                                PageNumber("${page + 1}/$PREVIEW_PAGES", hasPageNumber && !areBarsShown)
                                ReaderBars(areBarsShown, colors, liveMode, preferences, progress)
                            },
                        ) {
                            if (liveMode.isStrip) {
                                StripPage(it, SCREEN_WIDTH, preferences)
                            } else {
                                Box(Modifier.fillMaxSize(), Alignment.Center) {
                                    MangaPage(Modifier.fillMaxWidth().height(540.dp), index = it)
                                }
                            }
                        }
                    }
                }
                Caption(stringResource(shownMode.stringRes), isSelected = shownMode == mode)
            }
        }
    }
}

/** Takes its room from the pages, when they don't have the whole screen */
@Composable
private fun BoxScope.StatusBar(color: Color, height: Dp) {
    Row(
        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(height).clipToBounds().padding(horizontal = 30.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label("12:30", color, 18.sp, FontWeight.SemiBold, Modifier.weight(1f))
        Box(Modifier.size(14.dp).background(color, CircleShape))
        Box(Modifier.size(32.dp, 14.dp).background(color, CircleShape))
    }
}

/** White with a dark outline, to be seen over any page */
@Composable
private fun BoxScope.PageNumber(text: String, isShown: Boolean) {
    val style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold)
    AnimatedVisibility(isShown, Modifier.align(Alignment.BottomCenter), fadeIn(moveSpec()), fadeOut(tween(120))) {
        Box(Modifier.padding(bottom = 14.dp)) {
            Text(text, color = Color.Black, style = style.copy(drawStyle = Stroke(width = 6f, join = StrokeJoin.Round)))
            Text(text, color = Color.White, style = style)
        }
    }
}

/** Each of them comes from the edge that it's at, as on the reader */
@Composable
private fun BoxScope.ReaderBars(
    areShown: Boolean,
    colors: PreviewColors,
    mode: ReadingModeType,
    preferences: PreferencesHelper,
    progress: () -> Float,
) {
    val verticalModes by preferences.readerVerticalSeekbarModes().collectAsState()
    val isOnLeft by preferences.readerVerticalSeekbarDockLeft().collectAsState()
    val heightPercent by preferences.readerVerticalSeekbarHeightPercent().collectAsState()
    val buttons by preferences.readerBottomButtons().collectAsState()
    val barHeight by animateFloatAsState(heightPercent / 100f, moveSpec(), label = "height")
    val side by animateFloatAsState(if (isOnLeft) -1f else 1f, moveSpec(), label = "side")
    val isVertical = mode.prefValue.toString() in verticalModes
    val exit = fadeOut(tween(120))
    AnimatedVisibility(areShown, Modifier, fadeIn(moveSpec()) + slideInVertically(moveSpec()) { -it }, exit) {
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
    }
    AnimatedVisibility(
        visible = areShown,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = fadeIn(moveSpec()) + slideInVertically(moveSpec()) { it },
        exit = exit,
    ) {
        Column(Modifier.padding(16.dp)) {
            AnimatedVisibility(
                visible = !isVertical,
                enter = fadeIn(moveSpec()) + expandVertically(moveSpec()),
                exit = exit + shrinkVertically(moveSpec()),
            ) {
                Bar(colors, Modifier.padding(bottom = 12.dp).height(56.dp)) {
                    Track(
                        colors = colors,
                        modifier = Modifier.padding(horizontal = 28.dp).fillMaxWidth().height(14.dp),
                        isVertical = false,
                        isReversed = mode == ReadingModeType.RIGHT_TO_LEFT,
                        progress = progress,
                    )
                }
            }
            Bar(colors, Modifier.height(66.dp).animateContentSize(moveSpec()), Arrangement.SpaceEvenly) {
                READER_ICONS.filter { (button) -> button == null || (button.value in buttons && button.isFor(mode)) }
                    .forEach { (_, icon) -> Symbol(icon, colors.text, 26.dp) }
            }
        }
    }
    AnimatedVisibility(areShown && isVertical, Modifier, fadeIn(moveSpec()), exit) {
        // Only what's between the other bars is available
        Box(Modifier.fillMaxSize().padding(start = 16.dp, top = 98.dp, end = 16.dp, bottom = 98.dp)) {
            Box(
                modifier = Modifier
                    .align(BiasAlignment(side, 0f))
                    .fillMaxHeight(barHeight)
                    .width(56.dp)
                    .background(colors.bars, CircleShape)
                    .border(1.dp, colors.text.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Track(colors, Modifier.padding(vertical = 28.dp).fillMaxHeight().width(14.dp), isVertical = true, isReversed = false, progress)
            }
        }
    }
}

/** Follows the page that's shown */
@Composable
private fun Track(colors: PreviewColors, modifier: Modifier, isVertical: Boolean, isReversed: Boolean, progress: () -> Float) {
    Box(
        modifier.drawBehind {
            val far = if (isVertical) Offset(center.x, size.height) else Offset(size.width, center.y)
            val near = if (isVertical) Offset(center.x, 0f) else Offset(0f, center.y)
            val start = if (isReversed) far else near
            val end = if (isReversed) near else far
            val length = (end - start).getDistance()
            val room = 8.dp.toPx()
            // Away from the ends, where one of the lines would have no length
            val thumb = start + (end - start) * progress().coerceIn(room / length, 1f - room / length)
            val gap = (end - start) / length * room
            val across = Offset(gap.y, gap.x) * 2f
            drawLine(colors.accent, start, thumb - gap, size.minDimension)
            drawLine(colors.text.copy(alpha = 0.25f), thumb + gap, end, size.minDimension)
            drawLine(colors.accent, thumb - across, thumb + across, 4.dp.toPx(), StrokeCap.Round)
        },
    )
}

/** @param index gives each page its own order of pictures, so that they can be told apart */
@Composable
internal fun MangaPage(modifier: Modifier, margin: Dp = 14.dp, index: Int = 0) {
    fun cover(position: Int) = PAGE_COVERS[(index + position) % PAGE_COVERS.size]
    Column(modifier.background(Color.White).padding(margin), Arrangement.spacedBy(10.dp)) {
        CoverPicture(cover(0), Modifier.fillMaxWidth().weight(1f))
        Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
            CoverPicture(cover(1), Modifier.fillMaxHeight().weight(if (index % 2 == 0) 1f else 1.4f))
            CoverPicture(cover(2), Modifier.fillMaxHeight().weight(if (index % 2 == 0) 1.4f else 1f))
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
    val mode = if (isPaged) pagedModeOf(readingMode) else ReadingModeType.LONG_STRIP
    val isLeftToRight = mode != ReadingModeType.RIGHT_TO_LEFT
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
                    TapZones(ViewerNavigation.of(index, defaultNavigationOf(mode)), invertMode, isLeftToRight, isSelected)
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
    val zones = navigation.regions.map { region ->
        // Has as many of them as the way to divide the screen, which may change with the mode
        key(navigation.regions.size, region) {
            val zone = region.invert(invertMode).rectF
            val shown by animateRectAsState(Rect(zone.left, zone.top, zone.right, zone.bottom), moveSpec(), label = "zone")
            shown to region.type.directionalRegion(isLeftToRight).color()
        }
    }
    val ring by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.secondary.copy(alpha = if (isSelected) 1f else 0f),
        animationSpec = tween(MOVE_DURATION),
        label = "ring",
    )
    Box(Modifier.border(2.dp, ring, RoundedCornerShape(16.dp)).padding(4.dp)) {
        Box(
            Modifier.size(50.dp, 88.dp).clip(shape).drawBehind {
                drawRect(menu)
                zones.forEach { (zone, color) ->
                    drawRect(color, Offset(zone.left * size.width, zone.top * size.height), Size(zone.width * size.width, zone.height * size.height))
                }
            },
        )
    }
}

@Composable
internal fun ViewerNavigation.NavigationRegion.color() = when (this) {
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

private val PAGE_COVERS = listOf(SampleCover.PEAK, SampleCover.STREET, SampleCover.SUN)

/** In the order of the bar. The last one is always there */
private val READER_ICONS = listOf(
    ReaderBottomButton.ViewChapters to R.drawable.ic_format_list_numbered_24dp,
    ReaderBottomButton.WebView to R.drawable.ic_open_in_webview_24dp,
    ReaderBottomButton.ReadingMode to R.drawable.ic_reader_default_24dp,
    ReaderBottomButton.Rotation to R.drawable.ic_screen_rotation_24dp,
    ReaderBottomButton.CropBordersPaged to R.drawable.ic_crop_24dp,
    ReaderBottomButton.CropBordersWebtoon to R.drawable.ic_crop_24dp,
    ReaderBottomButton.PageLayout to R.drawable.ic_book_open_variant_24dp,
    null to R.drawable.ic_tune_24dp,
)

private fun ReaderBottomButton.isFor(mode: ReadingModeType) = when (this) {
    ReaderBottomButton.CropBordersWebtoon -> mode.isStrip
    ReaderBottomButton.CropBordersPaged, ReaderBottomButton.PageLayout -> !mode.isStrip
    else -> true
}

private val SCREEN_WIDTH = 390.dp
private val SCREEN_HEIGHT = 780.dp
private const val SCREEN_SCALE = 0.3f
