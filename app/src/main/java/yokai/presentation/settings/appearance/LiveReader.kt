package yokai.presentation.settings.appearance

import android.graphics.PointF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.ui.reader.settings.ReadingModeType
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.LNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.RightAndLeftNavigation
import eu.kanade.tachiyomi.util.system.animatorDurationScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val ReadingModeType.isStrip get() = ReadingModeType.isWebtoonType(flagValue)

/** The mode to show the pages with, as the strips aren't turned page by page */
internal fun pagedModeOf(preference: Int) =
    ReadingModeType.fromPreference(preference).takeUnless { it.isStrip } ?: ReadingModeType.RIGHT_TO_LEFT

internal fun defaultNavigationOf(mode: ReadingModeType) =
    if (mode.isStrip || mode == ReadingModeType.VERTICAL) LNavigation() else RightAndLeftNavigation()

/** The zones that answer to a touch with this mode, as chosen */
@Composable
internal fun PreferencesHelper.navigationAsState(mode: ReadingModeType): ViewerNavigation {
    val selected by (if (mode.isStrip) navigationModeWebtoon() else navigationModePager()).collectAsState()
    val inverted by (if (mode.isStrip) webtoonNavInverted() else pagerNavInverted()).collectAsState()
    return remember(selected, inverted, mode) {
        ViewerNavigation.of(selected, defaultNavigationOf(mode)).also { it.invertMode = inverted }
    }
}

/**
 * The pages of a preview, which go on by themselves for a while. They stop doing so once touched, and answer to it as
 * the reader would.
 *
 * @param startDelay so that two of them don't move together
 * @param onMenu called when what's touched isn't for going to another page. All the zones are shown otherwise
 * @param over drawn over the pages, with the page that's shown and how far it is into all of them
 */
@Composable
internal fun LiveReader(
    mode: ReadingModeType,
    preferences: PreferencesHelper,
    pageCount: Int = PREVIEW_PAGES,
    firstPage: Int = 0,
    startDelay: Long = 0,
    onMenu: (() -> Unit)? = null,
    over: @Composable BoxScope.(page: Int, progress: () -> Float) -> Unit = { _, _ -> },
    page: @Composable (index: Int) -> Unit,
) {
    val canAnimate = LocalContext.current.animatorDurationScale > 0f
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val hasTransitions by preferences.pageTransitions().collectAsState()
    val navigation = preferences.navigationAsState(mode)
    val isLeftToRight = mode != ReadingModeType.RIGHT_TO_LEFT
    val pager = rememberPagerState(firstPage) { pageCount }
    val strip = rememberLazyListState(firstPage)

    val zones = navigation.regions.map {
        it.invert(navigation.invertMode).rectF to it.type.directionalRegion(isLeftToRight).color()
    }
    // Which of the zones are lit, being all of them for a while after another way of dividing the screen is chosen
    var litZone by remember { mutableIntStateOf(ALL_ZONES) }
    val light = remember { Animatable(0f) }
    suspend fun lightUp(zone: Int) {
        litZone = zone
        light.snapTo(1f)
        if (canAnimate) {
            light.animateTo(0f, if (zone == ALL_ZONES) tween(1200, delayMillis = 500) else tween(450))
        } else {
            // It would be over before it could be seen
            delay(if (zone == ALL_ZONES) 1200 else 450)
            light.snapTo(0f)
        }
    }

    suspend fun turn(isNext: Boolean, from: Int = pager.targetPage) =
        if (mode.isStrip) strip.turn(isNext, hasTransitions) else pager.turn(isNext, from, hasTransitions)

    var isTouched by remember { mutableStateOf(false) }
    val currentTurn by rememberUpdatedState<suspend () -> Unit> { turn(isNext = true) }
    LaunchedEffect(hasTransitions) {
        if (!canAnimate) return@LaunchedEffect
        delay(startDelay)
        repeat(TURNS_BY_ITSELF) {
            delay(TIME_ON_PAGE)
            // A page being turned is left to finish, instead of being stopped halfway
            if (isTouched) return@LaunchedEffect
            currentTurn()
        }
    }

    val firstNavigation = remember { navigation }
    LaunchedEffect(navigation) { if (navigation !== firstNavigation) lightUp(ALL_ZONES) }

    val onTap by rememberUpdatedState<(PointF, Int) -> Unit> { point, from ->
        val zone = navigation.regions.indexOfFirst { it.invert(navigation.invertMode).rectF.contains(point.x, point.y) }
        if (zone >= 0) scope.launch { lightUp(zone) }
        val action = navigation.getAction(point).directionalRegion(isLeftToRight)
        if (action == ViewerNavigation.NavigationRegion.NEXT || action == ViewerNavigation.NavigationRegion.PREV) {
            scope.launch {
                // Pages that were moving are held by the finger, which has to let go of them first
                delay(LET_GO)
                turn(action == ViewerNavigation.NavigationRegion.NEXT, from)
            }
        } else {
            onMenu?.invoke() ?: scope.launch { lightUp(ALL_ZONES) }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            // Before the pages get the touch, since they take the ones made while they move
            .pointerInput(mode) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val from = pager.targetPage
                    isTouched = true
                    // The list of settings would take the gesture otherwise
                    if (mode.isStrip || mode == ReadingModeType.VERTICAL) view.parent?.requestDisallowInterceptTouchEvent(true)
                    val isTap = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { awaitTap(down) }
                    if (isTap == true) onTap(PointF(down.position.x / size.width, down.position.y / size.height), from)
                }
            }
            .drawWithContent {
                drawContent()
                if (light.value > 0f) {
                    zones.forEachIndexed { index, (zone, color) ->
                        if (litZone != ALL_ZONES && litZone != index) return@forEachIndexed
                        drawRect(
                            color = color,
                            topLeft = Offset(zone.left * size.width, zone.top * size.height),
                            size = Size(zone.width() * size.width, zone.height() * size.height),
                            alpha = light.value * LIGHT_ALPHA,
                        )
                    }
                }
            },
    ) {
        // The side that the pages come from is up to the mode, and not to the language
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            when {
                mode.isStrip -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = strip,
                    verticalArrangement = Arrangement.spacedBy(if (mode == ReadingModeType.CONTINUOUS_VERTICAL) 15.dp else 0.dp),
                ) { items(pageCount) { page(it) } }

                mode == ReadingModeType.VERTICAL -> VerticalPager(pager, Modifier.fillMaxSize()) { LivePage(it, page) }

                else -> HorizontalPager(pager, Modifier.fillMaxSize(), reverseLayout = !isLeftToRight) { LivePage(it, page) }
            }
        }
        val shownPage by remember(mode) { derivedStateOf { if (mode.isStrip) strip.firstVisibleItemIndex else pager.currentPage } }
        over(shownPage) {
            val position = if (mode.isStrip) {
                val height = strip.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 1
                strip.firstVisibleItemIndex + strip.firstVisibleItemScrollOffset / height.toFloat()
            } else {
                pager.currentPage + pager.currentPageOffsetFraction
            }
            (position / (pageCount - 1)).coerceIn(0f, 1f)
        }
    }
}

@Composable
private fun LivePage(index: Int, page: @Composable (index: Int) -> Unit) = Box(Modifier.fillMaxSize().clipToBounds()) { page(index) }

/** Whether it's let go where it was put down */
private suspend fun AwaitPointerEventScope.awaitTap(down: PointerInputChange): Boolean {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return false
        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return false
        // It comes consumed when the gesture is taken away
        if (!change.pressed) return !change.isConsumed
    }
}

private suspend fun PagerState.turn(isNext: Boolean, from: Int, isAnimated: Boolean) {
    // Goes on from the start after the last one, since there's no other chapter
    val target = if (isNext) (from + 1) % pageCount else (from - 1).coerceAtLeast(0)
    if (isAnimated) animateScrollToPage(target, animationSpec = tween(TURN_DURATION, easing = MOVE_EASING)) else scrollToPage(target)
}

/** As far as the reader goes with a touch */
private suspend fun LazyListState.turn(isNext: Boolean, isAnimated: Boolean) {
    if (isNext && !canScrollForward) return if (isAnimated) animateScrollToItem(0) else scrollToItem(0)
    val distance = layoutInfo.viewportSize.height * (if (isNext) 0.75f else -0.75f)
    if (isAnimated) animateScrollBy(distance, tween(TURN_DURATION, easing = MOVE_EASING)) else scrollBy(distance)
}

internal fun <T> moveSpec() = tween<T>(MOVE_DURATION, easing = MOVE_EASING)

internal val MOVE_EASING = CubicBezierEasing(0.2f, 0f, 0f, 1f)
internal const val MOVE_DURATION = 250
internal const val PREVIEW_PAGES = 12

private const val TURN_DURATION = 450
private const val TURNS_BY_ITSELF = 5
private const val TIME_ON_PAGE = 1600L
private const val LET_GO = 50L
private const val ALL_ZONES = -1
private const val LIGHT_ALPHA = 0.5f
