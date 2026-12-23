package yokai.presentation.settings.appearance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.util.system.setAppIcon
import eu.kanade.tachiyomi.util.system.syncAppIconWithTheme
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.domain.base.BasePreferences
import yokai.domain.base.BasePreferences.AppIcons
import yokai.i18n.MR
import yokai.presentation.AppBarType
import yokai.presentation.settings.SettingsScaffold

/** A few of the icons, with the one in use among them */
@Composable
fun AppIconSection(onShowAll: () -> Unit, basePreferences: BasePreferences = Injekt.get()) {
    val context = LocalContext.current
    val selected by basePreferences.appIcon().collectAsState()
    // Kept while choosing, so that they don't move under the finger
    val icons = remember { (SHOWN_ICONS - basePreferences.appIcon().get()).take(4).let { listOf(basePreferences.appIcon().get()) + it } }
    Column(Modifier.padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(
                stringResource(MR.strings.app_icon),
                style = MaterialTheme.typography.bodyLarge,
                letterSpacing = 0.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = onShowAll)
                    .heightIn(min = 40.dp)
                    .padding(start = 8.dp),
            ) {
                Text(stringResource(MR.strings.see_all), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                Icon(
                    painterResource(R.drawable.ic_chevron_right_24dp),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).selectableGroup(), Arrangement.SpaceBetween) {
            icons.forEach { icon ->
                AppIconImage(icon, 50.dp, icon == selected) { context.chooseAppIcon(basePreferences, icon) }
            }
        }
    }
}

@Composable
fun AppIconScreen(basePreferences: BasePreferences = Injekt.get(), preferences: PreferencesHelper = Injekt.get()) {
    val context = LocalContext.current
    val selected by basePreferences.appIcon().collectAsState()
    val followsTheme by basePreferences.appIconFollowsTheme().collectAsState()
    SettingsScaffold(title = stringResource(MR.strings.app_icon), appBarType = AppBarType.SMALL) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(88.dp),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).selectableGroup(),
        ) {
            items(AppIcons.entries) { icon ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AppIconImage(icon, 66.dp, icon == selected) { context.chooseAppIcon(basePreferences, icon) }
                    Text(
                        text = stringResource(icon.nameRes),
                        color = if (icon == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                        fontSize = 13.sp,
                        fontWeight = if (icon == selected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.large)
                        .toggleable(followsTheme, role = Role.Switch) {
                            basePreferences.appIconFollowsTheme().set(it)
                            context.syncAppIconWithTheme(preferences, basePreferences)
                        }
                        .padding(vertical = 12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(MR.strings.app_icon_match_theme),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            stringResource(MR.strings.app_icon_match_theme_summary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = followsTheme, onCheckedChange = null)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(MR.strings.app_icon_experimental_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 24.dp),
                )
            }
        }
    }
}

/** An icon chosen by hand is meant to stay, whatever the theme is */
private fun Context.chooseAppIcon(basePreferences: BasePreferences, icon: AppIcons) {
    basePreferences.appIconFollowsTheme().set(false)
    if (icon != basePreferences.appIcon().get()) setAppIcon(basePreferences, icon)
}

@Composable
private fun AppIconImage(icon: AppIcons, size: Dp, isSelected: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val bitmap = remember(icon) {
        (ResourcesCompat.getDrawable(context.resources, icon.icon, context.theme) as? AdaptiveIconDrawable)
            ?.render(ICON_SIZE_PX)
            ?.asImageBitmap()
    } ?: return
    val name = stringResource(icon.nameRes)
    val ring = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
    Image(
        bitmap = bitmap,
        contentDescription = null,
        modifier = Modifier
            .size(size + 10.dp)
            .border(2.dp, ring, RoundedCornerShape(size * 0.34f))
            .padding(5.dp)
            .clip(RoundedCornerShape(size * 0.28f))
            // Some of them are as black as the page
            .border(1.dp, Color.Gray.copy(alpha = 0.3f), RoundedCornerShape(size * 0.28f))
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
    )
}

// Drawing the AdaptiveIconDrawable itself can pick its monochrome layer on newer Android versions,
// so the layers are composed by hand
private fun AdaptiveIconDrawable.render(sizePx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    // Layers are 108dp and only the central 72dp is visible
    val inset = sizePx / 4
    listOfNotNull(background, foreground).forEach {
        it.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
        it.draw(canvas)
    }
    return bitmap
}

private const val ICON_SIZE_PX = 264
private val SHOWN_ICONS = listOf(AppIcons.DEFAULT, AppIcons.HORNS, AppIcons.RED, AppIcons.PURPLE, AppIcons.PINK)
