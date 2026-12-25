package yokai.presentation.settings.appearance

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.material.color.DynamicColors
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.util.system.Themes
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.util.system.isDarkMode
import eu.kanade.tachiyomi.widget.GlassLevel
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.domain.ui.UiPreferences
import yokai.i18n.MR
import yokai.presentation.theme.seedOfHue

/**
 * How the app looks, and what decides most of it.
 *
 * @param onThemeChanged called once another theme has to be put to use
 * @param onCustomColorClick leaves the theme with a colour of one's own out when null
 */
@Composable
fun ThemeSection(
    onThemeChanged: () -> Unit,
    onCustomColorClick: (() -> Unit)?,
    preferences: PreferencesHelper = Injekt.get(),
    uiPreferences: UiPreferences = Injekt.get(),
) {
    val context = LocalContext.current
    val isDark = remember { context.isDarkMode(preferences) }
    val nightMode by preferences.nightMode().collectAsState()
    val glassLevel by uiPreferences.glassLevel().collectAsState()
    Column(Modifier.padding(top = 4.dp, bottom = 4.dp)) {
        AppearancePreview(
            colors = remember { context.previewColors() },
            coverColor = preferences.coverColorAsState(),
            glassLevel = GlassLevel.fromPreference(glassLevel),
        )
        Spacer(Modifier.height(16.dp))
        SegmentedOptions(
            options = listOf(MR.strings.theme_mode_system, MR.strings.theme_mode_light, MR.strings.dark).map { stringResource(it) },
            selected = NIGHT_MODES.indexOf(nightMode).coerceAtLeast(0),
            onSelect = {
                preferences.nightMode().set(NIGHT_MODES[it])
                onThemeChanged()
            },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(16.dp))
        ThemeRow(
            isDark = isDark,
            preferences = preferences,
            onSelect = {
                (if (isDark) preferences.darkTheme() else preferences.lightTheme()).set(it)
                onThemeChanged()
            },
            onCustomColorClick = onCustomColorClick,
        )
    }
}

@Composable
private fun ThemeRow(
    isDark: Boolean,
    preferences: PreferencesHelper,
    onSelect: (Themes) -> Unit,
    onCustomColorClick: (() -> Unit)?,
) {
    val context = LocalContext.current
    val selected by (if (isDark) preferences.darkTheme() else preferences.lightTheme()).collectAsState()
    val isAmoled by preferences.themeDarkAmoled().collectAsState()
    val customColor by preferences.customThemeColor().collectAsState()
    val themes = remember {
        val isDynamicAvailable = DynamicColors.isDynamicColorAvailable()
        (listOf(Themes.CUSTOM) + (Themes.entries - Themes.CUSTOM))
            .filter { (it.isDarkTheme == isDark || it.followsSystem) && (!it.isDynamic || isDynamicAvailable) }
            .filter { it != Themes.CUSTOM || onCustomColorClick != null }
    }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (themes.indexOf(selected) - 2).coerceAtLeast(0))
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 10.dp),
        modifier = Modifier.fillMaxWidth().selectableGroup(),
    ) {
        items(themes) { theme ->
            val isSelected = theme == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(86.dp)
                    .clip(MaterialTheme.shapes.large)
                    .selectable(isSelected, role = Role.RadioButton) {
                        // It can still be changed once it's in use
                        when {
                            theme == Themes.CUSTOM -> onCustomColorClick?.invoke()
                            !isSelected -> onSelect(theme)
                        }
                    }
                    .padding(vertical = 4.dp),
            ) {
                val ring = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                Box(Modifier.size(62.dp).border(2.dp, ring, CircleShape).padding(5.dp)) {
                    if (theme == Themes.CUSTOM && !isSelected) {
                        AnyColorCircle()
                    } else {
                        ThemeCircle(
                            remember(theme, isAmoled, customColor) {
                                context.previewColorsOf(theme, isDark, isAmoled, customColor)
                            },
                        )
                    }
                }
                Text(
                    text = stringResource(
                        when {
                            theme == Themes.MONET -> MR.strings.dynamic_theme
                            isDark -> theme.darkNameRes
                            else -> theme.nameRes
                        },
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    letterSpacing = 0.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** Background of the theme, its bars across a corner, and its accent in the middle */
@Composable
private fun ThemeCircle(colors: PreviewColors) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(colors.background)
            .drawBehind {
                val corner = Path().apply {
                    moveTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(corner, colors.bars)
            }
            .border(1.dp, colors.text.copy(alpha = 0.18f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(24.dp).background(colors.accent, CircleShape)) }
}

@Composable
private fun AnyColorCircle() {
    val colors = remember { (0 until 360 step 5).map { Color(seedOfHue(it.toFloat())) } }
    Box(
        Modifier.size(52.dp).drawBehind {
            // Slices, because a sweep gradient leaves a line of another color where the circle closes
            colors.forEachIndexed { index, color -> drawArc(color, index * 5f, sweepAngle = 6f, useCenter = true) }
        },
        Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_drop_24dp), contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
    }
}

/** Same as the title of any other preference */
@Composable
fun SettingTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        color = Color(LocalContext.current.getResourceColor(android.R.attr.textColorPrimary)),
    )
}

/** A preference with few enough options to show all of them */
@Composable
fun OptionSection(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        SettingTitle(title)
        Spacer(Modifier.height(10.dp))
        SegmentedOptions(options, selected, onSelect)
    }
}

@Composable
fun SegmentedOptions(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = remember { context.previewColors() }
    val position by animateFloatAsState(selected.toFloat(), moveSpec(), label = "selection")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background, CircleShape)
            .border(1.dp, colors.text.copy(alpha = 0.12f), CircleShape)
            .padding(3.dp)
            .drawBehind {
                val width = size.width / options.size
                val start = if (layoutDirection == LayoutDirection.Rtl) size.width - width * (position + 1) else width * position
                drawRoundRect(colors.selection, Offset(start, 0f), Size(width, size.height), CornerRadius(size.height / 2))
            }
            .selectableGroup(),
    ) {
        options.forEachIndexed { i, option ->
            val isSelected = i == selected
            val textColor by animateColorAsState(
                targetValue = if (isSelected) colors.onSelection else colors.text.copy(alpha = 0.7f),
                animationSpec = tween(MOVE_DURATION),
                label = "text",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(CircleShape)
                    .selectable(isSelected, role = Role.RadioButton) { if (!isSelected) onSelect(i) }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option,
                    color = textColor,
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    // A single word gets smaller with big fonts, instead of breaking in the middle
                    maxLines = if (' ' in option) 2 else 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp),
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Two preferences shown as one, since the second one depends on the first */
@Composable
fun PreferencesHelper.coverColorAsState(): CoverColor {
    val onButtons by themeMangaDetails().collectAsState()
    val onPage by themeMangaDetailsBackground().collectAsState()
    return when {
        !onButtons -> CoverColor.OFF
        onPage -> CoverColor.PAGE
        else -> CoverColor.BUTTONS
    }
}

fun PreferencesHelper.setCoverColor(value: CoverColor) {
    themeMangaDetails().set(value != CoverColor.OFF)
    themeMangaDetailsBackground().set(value == CoverColor.PAGE)
}

private val NIGHT_MODES = listOf(
    AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
    AppCompatDelegate.MODE_NIGHT_NO,
    AppCompatDelegate.MODE_NIGHT_YES,
)
