package yokai.presentation.settings.appearance

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.coil.getBestColor
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.util.system.isInNightMode
import eu.kanade.tachiyomi.widget.GlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.domain.manga.interactor.GetLibraryManga
import yokai.domain.manga.models.MangaCover
import yokai.domain.manga.models.cover
import yokai.i18n.MR
import yokai.presentation.AppBarType
import yokai.presentation.component.AlertDialog
import yokai.presentation.manga.components.MangaCoverRatio
import yokai.presentation.settings.SettingsScaffold
import yokai.presentation.theme.customColorScheme
import yokai.presentation.theme.hueOf
import yokai.presentation.theme.seedOfHue
import yokai.presentation.manga.components.MangaCover as MangaCoverImage

/** Lets the user choose one colour, and shows the theme that comes out of it */
@Composable
fun CustomColorScreen(onApply: (color: Int) -> Unit, preferences: PreferencesHelper = Injekt.get()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var seed by rememberSaveable { mutableIntStateOf(preferences.customThemeColor().get()) }
    var hue by rememberSaveable { mutableFloatStateOf(hueOf(seed)) }
    var isChoosingCover by remember { mutableStateOf(false) }
    val isDark = remember { context.isInNightMode() }
    val isAmoled = remember { isDark && preferences.themeDarkAmoled().get() }
    val scheme = remember(seed) {
        customColorScheme(seed, isDark).let { if (isAmoled) it.copy(surface = Color.Black, background = Color.Black) else it }
    }
    val colors = remember(scheme) { scheme.toPreviewColors(context, isAmoled) }

    MaterialTheme(colorScheme = scheme) {
        SettingsScaffold(title = stringResource(MR.strings.your_color), appBarType = AppBarType.SMALL) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(top = 4.dp, bottom = 24.dp),
            ) {
                AppearancePreview(colors, preferences.coverColorAsState(), GlassSurface.level)
                Column(
                    Modifier
                        .padding(16.dp)
                        .background(colors.bars, RoundedCornerShape(24.dp))
                        .padding(16.dp),
                ) {
                    Swatches(seed) {
                        seed = it
                        hue = hueOf(it)
                    }
                    Spacer(Modifier.height(16.dp))
                    HueSlider(hue, Color(seed)) {
                        hue = it
                        seed = seedOfHue(it)
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { isChoosingCover = true },
                        colors = ButtonDefaults.buttonColors(colors.selection, colors.onSelection),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_photo_24dp), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(MR.strings.color_from_cover), fontWeight = FontWeight.SemiBold)
                    }
                }
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text(stringResource(MR.strings.your_color_result), color = colors.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(MR.strings.your_color_result_summary),
                        color = colors.text.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Row(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
                    listOf(
                        MR.strings.color_accent to colors.accent,
                        MR.strings.color_bars to colors.bars,
                        MR.strings.color_selection to colors.selection,
                        MR.strings.color_background to colors.background,
                    ).forEach { (name, color) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            val shape = RoundedCornerShape(16.dp)
                            Box(
                                Modifier.fillMaxWidth().height(48.dp).background(color, shape)
                                    .border(1.dp, colors.text.copy(alpha = 0.14f), shape),
                            )
                            Text(stringResource(name), color = colors.text, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
                Button(
                    onClick = { onApply(seed) },
                    colors = ButtonDefaults.buttonColors(colors.accent, colors.onAccent),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 52.dp),
                ) { Text(stringResource(MR.strings.use_this_color), fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            }
        }
        if (isChoosingCover) {
            CoverDialog(
                onSelect = { cover ->
                    isChoosingCover = false
                    scope.launch {
                        val color = context.colorOf(cover) ?: return@launch
                        seed = color
                        hue = hueOf(color)
                    }
                },
                onDismiss = { isChoosingCover = false },
            )
        }
    }
}

@Composable
private fun Swatches(selected: Int, onSelect: (Int) -> Unit) {
    val name = stringResource(MR.strings.color_tone)
    Row(Modifier.fillMaxWidth().selectableGroup(), Arrangement.SpaceBetween) {
        HUES.forEachIndexed { i, hue ->
            val color = seedOfHue(hue)
            val isSelected = color == selected
            val ring = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent
            Box(
                Modifier
                    .weight(1f, fill = false)
                    .size(38.dp)
                    .clip(CircleShape)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(color) }
                    .semantics { contentDescription = "$name ${i + 1}" }
                    .border(2.dp, ring, CircleShape)
                    .padding(4.dp)
                    .background(Color(color), CircleShape),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HueSlider(hue: Float, color: Color, onChange: (Float) -> Unit) {
    val name = stringResource(MR.strings.color_tone)
    val track = remember { Brush.horizontalGradient((0..360 step 30).map { Color(seedOfHue(it.toFloat())) }) }
    val state = remember { SliderState(value = hue, trackRange = 0f..359f) }
    SideEffect { state.value = hue }
    Slider(
        state = state,
        onValueChange = onChange,
        thumb = { Box(Modifier.size(32.dp).background(color, CircleShape).border(4.dp, Color.White, CircleShape)) },
        track = { Box(Modifier.fillMaxWidth().height(26.dp).background(track, CircleShape)) },
        modifier = Modifier.semantics { contentDescription = name },
    )
}

@Composable
private fun CoverDialog(onSelect: (MangaCover) -> Unit, onDismiss: () -> Unit) {
    val covers by produceState(emptyList<MangaCover>()) {
        value = withContext(Dispatchers.IO) { Injekt.get<GetLibraryManga>().await().map { it.manga.cover() }.distinctBy { it.mangaId } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(MR.strings.color_from_cover)) },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(76.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 420.dp),
            ) {
                items(covers, key = { it.mangaId ?: it.url }) { cover ->
                    MangaCoverImage(data = cover, ratio = MangaCoverRatio.BOOK, onClick = { onSelect(cover) })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.cancel)) } },
    )
}

private suspend fun Context.colorOf(cover: MangaCover): Int? = withContext(Dispatchers.IO) {
    // The palette has to read its pixels
    val request = ImageRequest.Builder(this@colorOf).data(cover).allowHardware(false).size(256).build()
    val bitmap = imageLoader.execute(request).image?.toBitmap() ?: return@withContext null
    Palette.from(bitmap).generate().getBestColor()
}

private val HUES = listOf(25f, 55f, 85f, 145f, 205f, 265f, 305f, 350f)
