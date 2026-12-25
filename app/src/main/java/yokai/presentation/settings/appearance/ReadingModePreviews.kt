package yokai.presentation.settings.appearance

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.ui.reader.settings.PageLayout
import eu.kanade.tachiyomi.ui.reader.settings.ReaderBackgroundColor
import eu.kanade.tachiyomi.ui.reader.settings.ReadingModeType
import eu.kanade.tachiyomi.util.system.ThemeUtil
import eu.kanade.tachiyomi.util.system.getResourceColor
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.i18n.MR

/** How the pages fit on the screen, upright and on its side, with what's been chosen */
@Composable
fun PagedPreview(preferences: PreferencesHelper = Injekt.get()) {
    val context = LocalContext.current
    val colors = remember { context.previewColors() }
    val layout by preferences.pageLayout().collectAsState()
    val defaultMode by preferences.defaultReadingMode().collectAsState()
    val isInverted by preferences.invertDoublePages().collectAsState()
    val mode = pagedModeOf(defaultMode)
    val isRightToLeft = mode != ReadingModeType.LEFT_TO_RIGHT && mode != ReadingModeType.VERTICAL
    val background = readerBackground(preferences)
    PhonePair {
        listOf(false, true).forEachIndexed { index, isOnSide ->
            val width = if (isOnSide) SCREEN_LONG else SCREEN_SHORT
            val height = if (isOnSide) SCREEN_SHORT else SCREEN_LONG
            val hasTwoPages = when (PageLayout.fromPreference(layout)) {
                PageLayout.DOUBLE_PAGES -> true
                PageLayout.AUTOMATIC -> isOnSide
                else -> false
            }
            Phone(background, colors, Modifier, width, height, SCREEN_SCALE) {
                Crossfade(hasTwoPages, animationSpec = tween(MOVE_DURATION), label = "pages") { isDouble ->
                    Crossfade(mode, animationSpec = tween(MOVE_DURATION), label = "mode") { shownMode ->
                        LiveReader(
                            mode = shownMode,
                            preferences = preferences,
                            pageCount = if (isDouble) PREVIEW_PAGES / 2 else PREVIEW_PAGES,
                            startDelay = index * HALF_A_TURN,
                        ) { FittedPages(it, width, height, shownMode, isDouble, isInverted != isRightToLeft, preferences) }
                    }
                }
            }
        }
    }
}

/** One or two pages with the size that the reader would give them */
@Composable
private fun FittedPages(
    index: Int,
    screenWidth: Dp,
    screenHeight: Dp,
    mode: ReadingModeType,
    isDouble: Boolean,
    isFirstOnRight: Boolean,
    preferences: PreferencesHelper,
) {
    val scaleType by preferences.imageScaleType().collectAsState()
    val zoomStart by preferences.zoomStart().collectAsState()
    val isCropped by preferences.cropBorders().collectAsState()
    val pages = if (isDouble) 2 else 1
    val pagesWidth = PAGE_WIDTH * pages
    val fitWidth = screenWidth / pagesWidth
    val fitHeight = screenHeight / PAGE_HEIGHT
    val scale = when (scaleType) {
        SCALE_STRETCH -> maxOf(fitWidth, fitHeight)
        SCALE_FIT_WIDTH -> fitWidth
        SCALE_FIT_HEIGHT -> fitHeight
        SCALE_ORIGINAL -> 1f
        SCALE_SMART -> if (PAGE_HEIGHT > pagesWidth) fitWidth else fitHeight
        else -> minOf(fitWidth, fitHeight)
    }
    val width by animateDpAsState(pagesWidth * scale, moveSpec(), label = "width")
    val height by animateDpAsState(PAGE_HEIGHT * scale, moveSpec(), label = "height")
    val margin by animateDpAsState(if (isCropped) 0.dp else PAGE_MARGIN, moveSpec(), label = "margin")
    // Only matters to what doesn't fit
    val start by animateFloatAsState(
        targetValue = when {
            pagesWidth * scale <= screenWidth -> 0f
            zoomStart == ZOOM_LEFT -> -1f
            zoomStart == ZOOM_RIGHT -> 1f
            zoomStart == ZOOM_CENTER || mode == ReadingModeType.VERTICAL -> 0f
            else -> if (mode == ReadingModeType.LEFT_TO_RIGHT) -1f else 1f
        },
        animationSpec = moveSpec(),
        label = "start",
    )
    val top = if (PAGE_HEIGHT * scale <= screenHeight) 0f else -1f
    Box(Modifier.fillMaxSize().wrapContentSize(BiasAlignment(start, top), unbounded = true)) {
        Row(Modifier.requiredSize(width, height)) {
            val numbers = if (isFirstOnRight) (pages downTo 1) else (1..pages)
            numbers.forEach { number ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    val pageIndex = index * pages + number - 1
                    MangaPage(Modifier.fillMaxSize(), margin, pageIndex)
                    if (isDouble) NumberOfPage(pageIndex + 1)
                }
            }
        }
    }
}

/** Tells which one is read first */
@Composable
private fun NumberOfPage(number: Int) {
    Box(
        modifier = Modifier.size(64.dp).background(Color.Black.copy(alpha = 0.72f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("$number", color = Color.White, fontSize = 34.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
    }
}

/** How a strip fits on the screen, upright and on its side, with what's been chosen */
@Composable
fun StripPreview(preferences: PreferencesHelper = Injekt.get()) {
    val context = LocalContext.current
    val colors = remember { context.previewColors() }
    val background = readerBackground(preferences)
    PhonePair {
        listOf(SCREEN_SHORT to SCREEN_LONG, SCREEN_LONG to SCREEN_SHORT).forEachIndexed { index, (width, height) ->
            Phone(background, colors, Modifier, width, height, SCREEN_SCALE) {
                LiveReader(ReadingModeType.LONG_STRIP, preferences, startDelay = index * HALF_A_TURN) {
                    StripPage(it, width, preferences)
                }
            }
        }
    }
}

@Composable
internal fun StripPage(index: Int, screenWidth: Dp, preferences: PreferencesHelper) {
    val sidePadding by preferences.webtoonSidePadding().collectAsState()
    val isCropped by preferences.cropBordersWebtoon().collectAsState()
    val padding by animateDpAsState(screenWidth * (sidePadding / 100f), moveSpec(), label = "padding")
    val margin by animateDpAsState(if (isCropped) 0.dp else 14.dp, moveSpec(), label = "margin")
    val pageHeight = (screenWidth - padding * 2) * 1.4f
    MangaPage(Modifier.padding(horizontal = padding).fillMaxWidth().height(pageHeight), margin, index)
}

/** Colour behind the pages. The smart ones follow the page, which is white here */
@Composable
internal fun readerBackground(preferences: PreferencesHelper): Color {
    val context = LocalContext.current
    val theme by preferences.readerTheme().collectAsState()
    val color = when (ReaderBackgroundColor.fromPreference(theme)) {
        ReaderBackgroundColor.SMART_PAGE -> Color.White
        ReaderBackgroundColor.SMART_THEME -> Color(context.getResourceColor(R.attr.readerBackground))
        else -> Color(ThemeUtil.readerBackgroundColor(theme))
    }
    return animateColorAsState(color, tween(MOVE_DURATION), label = "background").value
}

@Composable
internal fun PhonePair(phones: @Composable () -> Unit) {
    // Only shows what the settings below say in words
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp).clearAndSetSemantics {}) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) { phones() }
        PreviewHint(stringResource(MR.strings.reader_preview_hint), Modifier.padding(top = 12.dp))
    }
}

/** What to do with a preview */
@Composable
internal fun PreviewHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp),
    )
}

/** The second one goes on while the first one rests */
internal const val HALF_A_TURN = 1000L

private val SCREEN_SHORT = 390.dp
private val SCREEN_LONG = 780.dp
private const val SCREEN_SCALE = 0.24f

/** Larger than the screen, as pages usually are */
private val PAGE_WIDTH = 480.dp
private val PAGE_HEIGHT = 700.dp
private val PAGE_MARGIN = 30.dp

private const val SCALE_STRETCH = 2
private const val SCALE_FIT_WIDTH = 3
private const val SCALE_FIT_HEIGHT = 4
private const val SCALE_ORIGINAL = 5
private const val SCALE_SMART = 6
private const val ZOOM_LEFT = 2
private const val ZOOM_RIGHT = 3
private const val ZOOM_CENTER = 4
