package yokai.presentation.settings.appearance

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.widget.GlassLevel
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
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            // It's only a picture
            .clearAndSetSemantics {},
    ) {
        Phone(colors.background, colors) { RecentsPreview(colors) }
        val cover = coverAccent(colors)
        val page = if (coverColor == CoverColor.PAGE) lerp(colors.background, COVER, 0.14f) else colors.background
        Phone(page, colors) {
            MangaPreview(
                colors = if (coverColor == CoverColor.OFF) colors else colors.copy(accent = cover, onAccent = Color(0xFF2A1A05)),
                page = page,
                glassLevel = glassLevel,
            )
        }
    }
}

/** Bright enough to be seen over the page */
private fun coverAccent(colors: PreviewColors) = lerp(COVER, colors.text, 0.15f)

@Composable
private fun RowScope.Phone(background: Color, colors: PreviewColors, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .weight(1f, fill = false)
            .width(152.dp)
            .height(214.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, colors.text.copy(alpha = 0.18f), shape),
    ) { content() }
}

@Composable
private fun RecentsPreview(colors: PreviewColors) {
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp).padding(top = 10.dp, bottom = 8.dp)) {
        Label(stringResource(MR.strings.recents), colors.text, 12.dp, FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().height(17.dp).background(colors.bars, CircleShape).padding(2.dp)) {
            Tab(stringResource(MR.strings.recents_all), colors, isSelected = false)
            Tab(stringResource(MR.strings.history), colors, isSelected = false)
            Tab(stringResource(MR.strings.updates), colors, isSelected = true)
        }
        Spacer(Modifier.height(8.dp))
        COVERS.forEachIndexed { i, cover ->
            Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                CoverPicture(cover, Modifier.size(20.dp, 28.dp).clip(RoundedCornerShape(5.dp)))
                Column(Modifier.weight(1f).padding(start = 7.dp), Arrangement.spacedBy(5.dp)) {
                    Line(colors.text, if (i == 1) 46.dp else 60.dp)
                    Line(colors.text.copy(alpha = 0.45f), if (i == 1) 34.dp else 42.dp)
                }
                if (i == 0) {
                    Box(Modifier.size(20.dp, 13.dp).background(colors.selection, CircleShape), Alignment.Center) {
                        Label("3", colors.onSelection, 7.dp, FontWeight.Bold)
                    }
                } else {
                    Symbol(R.drawable.ic_arrow_downward_24dp, colors.text.copy(alpha = 0.7f), 10.dp)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().height(28.dp).background(colors.bars, CircleShape).padding(2.dp)) {
            listOf(R.drawable.ic_library_outline_24dp, R.drawable.ic_recent_read_32dp, R.drawable.ic_browse_outline_24dp)
                .forEachIndexed { i, icon ->
                    val isSelected = i == 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(if (isSelected) colors.selection else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Symbol(icon, if (isSelected) colors.onSelection else colors.text.copy(alpha = 0.6f), 13.dp)
                    }
                }
        }
    }
}

@Composable
private fun MangaPreview(colors: PreviewColors, page: Color, glassLevel: GlassLevel) {
    val button = colors.bars.copy(alpha = glassLevel.buttonTint / 255f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(130.dp)
            .background(Brush.verticalGradient(listOf(COVER, COVER_DARK.copy(alpha = 0.6f).compositeOver(page), page))),
    )
    Column(
        Modifier.fillMaxSize().padding(horizontal = 8.dp).padding(top = 8.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Glass(button, 17.dp) { Symbol(R.drawable.ic_arrow_back_24dp, colors.text, 9.dp) }
            Glass(button, 44.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Symbol(R.drawable.ic_search_24dp, colors.text, 9.dp)
                    Symbol(R.drawable.ic_arrow_downward_24dp, colors.text, 9.dp)
                    Symbol(R.drawable.ic_more_vert_24dp, colors.text, 9.dp)
                }
            }
        }
        CoverPicture(COVERS[1], Modifier.size(50.dp, 70.dp).clip(RoundedCornerShape(8.dp)))
        Spacer(Modifier.height(8.dp))
        Line(colors.text, 64.dp)
        Spacer(Modifier.height(5.dp))
        Line(colors.text.copy(alpha = 0.45f), 48.dp)
        Spacer(Modifier.height(9.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                Modifier.height(17.dp).width(58.dp)
                    .background(lerp(colors.accent, page, 0.7f), CircleShape),
                Alignment.Center,
            ) { Label(stringResource(MR.strings.in_library), colors.text, 6.5.dp, FontWeight.Medium) }
            listOf(R.drawable.ic_sync_24dp, R.drawable.ic_open_in_webview_24dp, R.drawable.ic_share_24dp).forEach {
                Glass(button, 17.dp) { Symbol(it, colors.text, 9.dp) }
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().height(21.dp).background(colors.accent, CircleShape), Alignment.Center) {
            Label(stringResource(MR.strings.continue_reading), colors.onAccent, 8.dp, FontWeight.Bold)
        }
    }
}

@Composable
private fun Glass(color: Color, width: Dp, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(width, 17.dp)
            .background(color, CircleShape)
            .border(0.5.dp, Color.White.copy(alpha = 0.2f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun RowScope.Tab(text: String, colors: PreviewColors, isSelected: Boolean) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .background(if (isSelected) colors.selection else Color.Transparent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Label(text, if (isSelected) colors.onSelection else colors.text.copy(alpha = 0.6f), 6.5.dp, FontWeight.Medium)
    }
}

/** Part of a picture, so it doesn't grow with the size of the text */
@Composable
private fun Label(text: String, color: Color, size: Dp, weight: FontWeight) {
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Text(text, color = color, fontSize = fontSize, lineHeight = fontSize * 1.2f, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Symbol(@DrawableRes icon: Int, color: Color, size: Dp) {
    Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(size))
}

/** Stands for a line of text */
@Composable
private fun Line(color: Color, width: Dp) {
    Box(Modifier.size(width, 4.dp).background(color, CircleShape))
}

@Composable
private fun CoverPicture(colors: List<Color>, modifier: Modifier) {
    Box(
        modifier.background(Brush.verticalGradient(colors)).drawBehind {
            drawCircle(Color.White.copy(alpha = 0.75f), size.width * 0.2f, Offset(size.width * 0.66f, size.height * 0.28f))
            val hills = Path().apply {
                moveTo(0f, size.height)
                lineTo(0f, size.height * 0.75f)
                lineTo(size.width * 0.35f, size.height * 0.5f)
                lineTo(size.width * 0.6f, size.height * 0.7f)
                lineTo(size.width, size.height * 0.55f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(hills, Color.Black.copy(alpha = 0.3f))
        },
    )
}

private val COVER = Color(0xFFD9A94E)
private val COVER_DARK = Color(0xFF6B4318)
private val COVERS = listOf(
    listOf(Color(0xFFB5506B), Color(0xFF5A2338)),
    listOf(Color(0xFFD9A94E), Color(0xFF6B4318)),
    listOf(Color(0xFF6FB1D6), Color(0xFF23415E)),
)
