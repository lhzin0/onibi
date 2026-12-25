package yokai.presentation.settings.appearance

import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.pluralStringResource
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.util.system.SideNavMode
import eu.kanade.tachiyomi.util.system.animatorDurationScale
import eu.kanade.tachiyomi.util.system.isTablet
import eu.kanade.tachiyomi.widget.GlassLevel
import kotlinx.coroutines.delay
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.i18n.MR

/** How far the colour of a cover reaches on the page of its manga */
enum class CoverColor { OFF, BUTTONS, PAGE }

/** Two pages of the app as they look with [colors] */
@Composable
fun AppearancePreview(
    colors: PreviewColors,
    coverColor: CoverColor,
    glassLevel: GlassLevel,
    modifier: Modifier = Modifier,
) {
    val recents = rememberDemoScroll()
    val manga = rememberDemoScroll(startDelay = 1200, coverColor, glassLevel)
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .fillMaxWidth()
            // It's only a picture
            .clearAndSetSemantics {},
    ) {
        Phone(colors.background, colors, Modifier.playOnTap(recents)) { RecentsPreview(colors, recents) }
        val page =
            if (coverColor == CoverColor.PAGE) lerp(colors.background, SampleCover.SUN.light, 0.14f) else colors.background
        Phone(page, colors, Modifier.playOnTap(manga)) {
            MangaPreview(
                colors = if (coverColor == CoverColor.OFF) colors else colors.withAccentOf(SampleCover.SUN),
                page = page,
                glassLevel = glassLevel,
                demo = manga,
            )
        }
    }
}

/** Goes down a page of the app and back up, to show what changes with it */
private class DemoScroll(val state: ScrollState) {
    var plays by mutableIntStateOf(0)
    var isGoingDown by mutableStateOf(false)
        private set

    suspend fun play() {
        isGoingDown = true
        state.animateScrollTo(state.maxValue, tween(1100, easing = MOVE_EASING))
        delay(900)
        isGoingDown = false
        state.animateScrollTo(0, tween(900, easing = MOVE_EASING))
    }
}

/** Plays once it's seen, again as one of the [keys] changes, and whenever it's touched */
@Composable
private fun rememberDemoScroll(startDelay: Long = 600, vararg keys: Any?): DemoScroll {
    val canAnimate = LocalContext.current.animatorDurationScale > 0f
    val state = rememberScrollState()
    val demo = remember(state) { DemoScroll(state) }
    LaunchedEffect(demo, demo.plays, *keys) {
        if (!canAnimate) return@LaunchedEffect
        if (demo.plays == 0) delay(startDelay)
        demo.play()
    }
    return demo
}

/** Dragging it is left to the list of settings, as these take most of its width */
private fun Modifier.playOnTap(demo: DemoScroll) = pointerInput(demo) { detectTapGestures { demo.plays++ } }

private fun PreviewColors.withAccentOf(cover: SampleCover): PreviewColors {
    // Has to be seen over the page
    val isLight = background.luminance() > 0.5f
    val accent = if (isLight) lerp(cover.light, cover.dark, 0.7f) else lerp(cover.light, text, 0.15f)
    return copy(
        accent = accent,
        onAccent = if (isLight) Color.White else Color(0xFF2A1A05),
        selection = accent.copy(alpha = 0.3f).compositeOver(background),
    )
}

/** What the rest of the options of the appearance change, on a list and on the page of a manga */
@Composable
fun MoreOptionsPreview(preferences: PreferencesHelper = Injekt.get()) {
    val context = LocalContext.current
    val colors = remember { context.previewColors() }
    val hasLargeTitle by preferences.useLargeToolbar().collectAsState()
    val sideNavMode by preferences.sideNavMode().collectAsState()
    val sideNavAlignment by preferences.sideNavIconAlignment().collectAsState()
    val hasCards by preferences.groupedChapterCards().collectAsState()
    val hasImages by preferences.renderDescriptionImages().collectAsState()
    val hidesNav by preferences.hideBottomNavOnScroll().collectAsState()
    val hasSideNav = when (sideNavMode) {
        SideNavMode.ALWAYS.prefValue -> true
        SideNavMode.NEVER.prefValue -> false
        else -> context.isTablet()
    }
    val recents = rememberDemoScroll(startDelay = 600, hidesNav)
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp).clearAndSetSemantics {},
    ) {
        Phone(colors.background, colors, Modifier.playOnTap(recents)) {
            if (hasSideNav) {
                Row {
                    NavItems(colors, Modifier.width(84.dp).fillMaxHeight(), sideNavAlignment)
                    Box(Modifier.weight(1f)) { RecentsPreview(colors, recents, hasLargeTitle, hasNav = false) }
                }
            } else {
                RecentsPreview(colors, recents, hasLargeTitle, hidesNav = hidesNav)
            }
        }
        Phone(colors.background, colors) { ChaptersPreview(colors, hasCards, hasImages) }
    }
}

@Composable
private fun ChaptersPreview(colors: PreviewColors, hasCards: Boolean, hasImages: Boolean) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Label(stringResource(MR.strings.about_this_), colors.text, 18.sp, FontWeight.SemiBold)
        listOf(1f, 0.94f, 0.6f).forEach {
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth(it)
                    .height(8.dp)
                    .background(colors.mutedText.copy(alpha = 0.3f), CircleShape),
            )
        }
        AnimatedVisibility(
            visible = hasImages,
            enter = fadeIn(moveSpec()) + expandVertically(moveSpec()),
            exit = fadeOut(tween(120)) + shrinkVertically(moveSpec()),
        ) {
            CoverPicture(SampleCover.PEAK, Modifier.padding(top = 14.dp).fillMaxWidth().height(110.dp).clip(RoundedCornerShape(12.dp)))
        }
        Label(
            pluralStringResource(MR.plurals.chapters_plural, 53, "53"),
            colors.text,
            18.sp,
            FontWeight.SemiBold,
            Modifier.padding(top = 22.dp, bottom = 10.dp),
        )
        val card by animateFloatAsState(if (hasCards) 1f else 0f, moveSpec(), label = "cards")
        repeat(5) { index ->
            Row(
                modifier = Modifier
                    .padding(vertical = 2.dp)
                    .fillMaxWidth()
                    .background(colors.bars.copy(alpha = colors.bars.alpha * card), cardShape(isFirst = index == 0))
                    .padding(horizontal = 16.dp * card, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Label(stringResource(MR.strings.chapter_, "${53 - index}"), colors.text, 16.sp)
                    Label(timeAgo(7 + index * 26), colors.mutedText, 13.sp)
                }
                Symbol(R.drawable.ic_arrow_downward_24dp, colors.accent, 22.dp)
            }
        }
    }
}

private fun cardShape(isFirst: Boolean) =
    if (isFirst) RoundedCornerShape(12.dp, 12.dp, 3.dp, 3.dp) else RoundedCornerShape(3.dp)

/** The page is laid out in its full size, and then drawn small */
@Composable
internal fun Phone(
    background: Color,
    colors: PreviewColors,
    modifier: Modifier = Modifier,
    width: Dp = PAGE_WIDTH,
    height: Dp = PAGE_HEIGHT,
    scale: Float = SCALE,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .size(width * scale, height * scale)
            .clip(shape)
            .background(background)
            .border(1.dp, colors.text.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        // Without the size of the text of the system, as it's a picture
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * scale, fontScale = 1f)) {
            Box(Modifier.requiredSize(width, height), content = content)
        }
    }
}

@Composable
private fun BoxScope.RecentsPreview(
    colors: PreviewColors,
    demo: DemoScroll,
    hasLargeTitle: Boolean = true,
    hasNav: Boolean = true,
    hidesNav: Boolean = false,
) {
    val titleSize by animateFloatAsState(if (hasLargeTitle) 30f else 20f, moveSpec(), label = "title")
    // It's only moved by the demo, and drags go to the list of settings
    Column(Modifier.verticalScroll(demo.state, enabled = false).padding(bottom = 90.dp)) {
        Row(Modifier.padding(start = 20.dp, top = 20.dp, end = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(stringResource(MR.strings.recents), colors.text, titleSize.sp, FontWeight.Bold, Modifier.weight(1f))
            Symbol(R.drawable.ic_tune_24dp, colors.text, 22.dp)
            Spacer(Modifier.width(22.dp))
            Symbol(R.drawable.ic_more_vert_24dp, colors.text, 22.dp)
        }
        Bar(colors, Modifier.padding(horizontal = 16.dp).height(46.dp)) {
            Spacer(Modifier.width(18.dp))
            Symbol(R.drawable.ic_search_24dp, colors.text, 22.dp)
            Label(stringResource(MR.strings.search_recents), colors.mutedText, 16.sp, modifier = Modifier.padding(start = 16.dp))
        }
        Bar(colors, Modifier.padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 12.dp).height(46.dp)) {
            Spacer(Modifier.width(4.dp))
            Tab(MR.strings.recents_all, colors, isSelected = false)
            Tab(MR.strings.history, colors, isSelected = false)
            Tab(MR.strings.updates, colors, isSelected = true)
            Spacer(Modifier.width(4.dp))
        }
        UpdateRow(
            cover = SampleCover.PEAK,
            chapters = pluralStringResource(MR.plurals.x_new_chapters, 3, 3),
            info = stringResource(MR.strings.chapters_x_to_y, "104", "106") + " · " + timeAgo(6),
            colors = colors,
        ) {
            Row(
                modifier = Modifier.height(40.dp).background(colors.selection, CircleShape).padding(start = 14.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label("3", colors.onSelection, 14.sp, FontWeight.Bold)
                Symbol(R.drawable.ic_expand_more_24dp, colors.onSelection, 20.dp)
            }
        }
        UpdateRow(SampleCover.SUN, stringResource(MR.strings.chapter_, "30.5"), timeAgo(7), colors) {
            Symbol(R.drawable.ic_check_circle_24dp, colors.accent, 26.dp, Modifier.padding(end = 11.dp))
        }
        UpdateRow(SampleCover.STREET, stringResource(MR.strings.chapter_, "45"), timeAgo(26), colors) {
            Symbol(R.drawable.ic_arrow_downward_24dp, colors.accent, 22.dp, Modifier.padding(end = 13.dp))
        }
        SampleCover.entries.forEachIndexed { index, cover ->
            UpdateRow(cover, stringResource(MR.strings.chapter_, "${12 - index}"), timeAgo(50 + index * 24), colors) {
                Symbol(R.drawable.ic_arrow_downward_24dp, colors.accent, 22.dp, Modifier.padding(end = 13.dp))
            }
        }
    }
    if (!hasNav) return
    val hiddenNav by animateFloatAsState(if (hidesNav && demo.isGoingDown) 1f else 0f, moveSpec(), label = "nav")
    Bar(
        colors,
        Modifier
            .align(Alignment.BottomCenter)
            .graphicsLayer { translationY = size.height * 1.4f * hiddenNav }
            .padding(16.dp)
            .height(68.dp),
        Arrangement.spacedBy(4.dp),
    ) {
        Spacer(Modifier.width(2.dp))
        NAV_ITEMS.forEach { (icon, name) -> NavItem(icon, name, colors, Modifier.weight(1f)) }
        Spacer(Modifier.width(2.dp))
    }
}

/** @param alignment as in the preference: 0 for the top, 1 for the center and 2 for the bottom */
@Composable
private fun NavItems(colors: PreviewColors, modifier: Modifier, alignment: Int) {
    val position by animateFloatAsState(alignment - 1f, moveSpec(), label = "position")
    Box(modifier.background(colors.bars).padding(6.dp), BiasAlignment(0f, position)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NAV_ITEMS.forEach { (icon, name) -> NavItem(icon, name, colors, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun UpdateRow(
    cover: SampleCover,
    chapters: String,
    info: String,
    colors: PreviewColors,
    state: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverPicture(cover, Modifier.size(52.dp, 74.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Label(stringResource(cover.title), colors.text, 16.sp, FontWeight.SemiBold)
            Row(Modifier.padding(top = 2.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).background(colors.accent, CircleShape))
                Label(chapters, colors.text, 14.sp)
            }
            Label(info, colors.mutedText, 13.sp)
        }
        state()
    }
}

@Composable
private fun BoxScope.MangaPreview(
    colors: PreviewColors,
    page: Color,
    glassLevel: GlassLevel,
    demo: DemoScroll,
) {
    val glass = colors.bars.copy(alpha = glassLevel.buttonTint / 255f)
    Box(Modifier.verticalScroll(demo.state, enabled = false)) {
        Box(
            Modifier.fillMaxWidth().height(390.dp).drawBehind {
                drawRect(SampleCover.SUN.dark)
                val sun = Offset(size.width * 0.75f, size.height * 0.2f)
                drawRect(Brush.radialGradient(listOf(SampleCover.SUN.light, Color.Transparent), sun, size.width * 0.7f), alpha = 0.8f)
                drawRect(Brush.verticalGradient(0.3f to Color.Transparent, 1f to page))
            },
        )
        CoverPicture(
            SampleCover.SUN,
            Modifier.align(Alignment.TopCenter).padding(top = 70.dp).size(128.dp, 184.dp).clip(RoundedCornerShape(16.dp)),
        )
        Column(Modifier.fillMaxWidth().padding(top = 266.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Label(stringResource(SampleCover.SUN.title), colors.text, 26.sp, FontWeight.Bold)
            Label(stringResource(MR.strings.ongoing), colors.mutedText, 14.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 340.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).height(44.dp).background(colors.selection, CircleShape),
                Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                Alignment.CenterVertically,
            ) {
                Symbol(R.drawable.ic_heart_24dp, colors.accent, 18.dp)
                Label(stringResource(MR.strings.in_library), colors.text, 14.sp, FontWeight.SemiBold)
            }
            listOf(R.drawable.ic_sync_24dp, R.drawable.ic_open_in_webview_24dp, R.drawable.ic_share_24dp, R.drawable.ic_history_24dp)
                .forEach { Glass(glass, 44.dp) { Symbol(it, colors.accent, 21.dp) } }
        }
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 410.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(
                    pluralStringResource(MR.plurals.chapters_plural, 53, "53"),
                    colors.text,
                    18.sp,
                    FontWeight.SemiBold,
                    Modifier.weight(1f),
                )
                Symbol(R.drawable.ic_filter_list_24dp, colors.accent, 20.dp)
            }
            repeat(8) { index ->
                Label(
                    text = stringResource(MR.strings.chapter_, "${53 - index}"),
                    color = colors.text,
                    size = 16.sp,
                    modifier = Modifier.padding(top = if (index == 0) 12.dp else 24.dp),
                )
            }
            Spacer(Modifier.height(90.dp))
        }
    }
    Glass(glass, 44.dp, Modifier.padding(16.dp, 14.dp)) { Symbol(R.drawable.ic_arrow_back_24dp, colors.text, 22.dp) }
    Glass(glass, 124.dp, Modifier.align(Alignment.TopEnd).padding(16.dp, 14.dp)) {
        listOf(R.drawable.ic_search_24dp, R.drawable.ic_arrow_downward_24dp, R.drawable.ic_more_vert_24dp)
            .forEach { Symbol(it, colors.text, 22.dp) }
    }
    // Gets out of the way of the chapters, as on the page
    val small by animateFloatAsState(if (demo.isGoingDown) 1f else 0f, moveSpec(), label = "button")
    Row(
        Modifier
            .align(Alignment.BottomEnd)
            .padding(16.dp)
            .width(lerp(PAGE_WIDTH - 32.dp, 54.dp, small))
            .height(54.dp)
            .background(colors.accent, CircleShape),
        Arrangement.Center,
        Alignment.CenterVertically,
    ) {
        Symbol(R.drawable.ic_play_arrow_24dp, colors.onAccent, 20.dp)
        if (small < 0.5f) {
            Label(
                text = stringResource(MR.strings.continue_reading),
                color = colors.onAccent,
                size = 16.sp,
                weight = FontWeight.Bold,
                modifier = Modifier.padding(start = 10.dp).graphicsLayer { alpha = 1f - small * 2f },
            )
        }
    }
}

@Composable
internal fun Bar(
    colors: PreviewColors,
    modifier: Modifier,
    arrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bars, CircleShape)
            .border(1.dp, colors.text.copy(alpha = 0.14f), CircleShape),
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun RowScope.Tab(text: StringResource, colors: PreviewColors, isSelected: Boolean) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(36.dp)
            .background(if (isSelected) colors.selection else Color.Transparent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Label(stringResource(text), if (isSelected) colors.onSelection else colors.mutedText, 14.sp, FontWeight.SemiBold)
    }
}

@Composable
private fun NavItem(@DrawableRes icon: Int, name: StringResource, colors: PreviewColors, modifier: Modifier) {
    val isSelected = name == MR.strings.recents
    val color = if (isSelected) colors.onSelection else colors.mutedText
    Column(
        modifier = modifier
            .height(56.dp)
            .background(if (isSelected) colors.selection else Color.Transparent, CircleShape),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Symbol(icon, color, 22.dp)
        Label(stringResource(name), color, 12.sp, FontWeight.SemiBold)
    }
}

@Composable
private fun Glass(color: Color, width: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier = modifier
            .size(width, 44.dp)
            .background(color, CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
internal fun Label(
    text: String,
    color: Color,
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = color,
        fontSize = size,
        lineHeight = size * 1.3f,
        letterSpacing = 0.sp,
        fontWeight = weight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
internal fun Symbol(@DrawableRes icon: Int, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Icon(painterResource(icon), contentDescription = null, tint = color, modifier = modifier.size(size))
}

@Composable
private fun timeAgo(hours: Int): String = remember(hours) {
    val now = System.currentTimeMillis()
    DateUtils.getRelativeTimeSpanString(now - hours * DateUtils.HOUR_IN_MILLIS, now, DateUtils.MINUTE_IN_MILLIS).toString()
}

@Composable
internal fun CoverPicture(cover: SampleCover, modifier: Modifier) {
    Box(
        modifier.drawBehind {
            drawRect(cover.dark)
            cover.draw(this, cover.light)
        },
    )
}

/** Made up, so that no real cover is needed */
internal enum class SampleCover(
    val title: StringResource,
    val dark: Color,
    val light: Color,
    val draw: DrawScope.(Color) -> Unit,
) {
    PEAK(MR.strings.preview_title_1, Color(0xFF5B2E3F), Color(0xFFF0A58F), { color ->
        drawPath(shape(0.5f to 0.16f, 0.84f to 0.56f, 0.16f to 0.56f), color)
        drawRect(color, Offset(0f, size.height * 0.69f), Size(size.width, size.height * 0.31f), alpha = 0.5f)
    }),
    SUN(MR.strings.preview_title_2, Color(0xFF6B4423), Color(0xFFF3D08A), { color ->
        drawCircle(color, size.minDimension * 0.24f, Offset(size.width * 0.66f, size.height * 0.28f))
        drawPath(shape(0f to 0.75f, 0.4f to 0.5f, 0.66f to 0.65f, 1f to 0.44f, 1f to 1f, 0f to 1f), color, alpha = 0.6f)
    }),
    STREET(MR.strings.preview_title_3, Color(0xFF2B4C66), Color(0xFF8FC7E8), { color ->
        drawPath(shape(0.5f to 0.2f, 0.85f to 0.6f, 0.15f to 0.6f), color)
        drawRect(color, Offset(0f, size.height * 0.72f), Size(size.width, size.height * 0.28f), alpha = 0.5f)
    }),
}

/** Closed path through [points], given as parts of the size */
private fun DrawScope.shape(vararg points: Pair<Float, Float>) = Path().apply {
    points.forEachIndexed { i, (x, y) ->
        if (i == 0) moveTo(x * size.width, y * size.height) else lineTo(x * size.width, y * size.height)
    }
    close()
}

private val PreviewColors.mutedText get() = text.copy(alpha = 0.66f)

private val NAV_ITEMS = listOf(
    R.drawable.ic_library_outline_24dp to MR.strings.library,
    R.drawable.ic_recents_filled_24dp to MR.strings.recents,
    R.drawable.ic_browse_outline_24dp to MR.strings.browse,
)

private val PAGE_WIDTH = 390.dp
private val PAGE_HEIGHT = 560.dp
private const val SCALE = 0.4f
