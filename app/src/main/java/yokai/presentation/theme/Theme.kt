package yokai.presentation.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.google.accompanist.themeadapter.material3.createMdc3Theme
import java.lang.ref.WeakReference

// Text fields, menus, tooltips and snackbars
private val AppShapes = Shapes(extraSmall = RoundedCornerShape(16.dp))

@Composable
fun YokaiTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    MaterialTheme(
        colorScheme = remember(context, configuration) { colorSchemeOf(context, configuration) },
        shapes = AppShapes,
        content = content,
    )
}

private class KnownColors(context: Context, configuration: Configuration, val scheme: ColorScheme) {
    private val context = WeakReference(context)
    private val configuration = Configuration(configuration)

    fun areOf(context: Context, configuration: Configuration) =
        this.context.get() === context && this.configuration == configuration
}

/** The last colors that were read. Each cover in the page of a source has a theme of its own, and all of them are the same */
private var knownColors: KnownColors? = null

private fun colorSchemeOf(context: Context, configuration: Configuration): ColorScheme {
    knownColors?.takeIf { it.areOf(context, configuration) }?.let { return it.scheme }

    val (colorScheme) =
        @Suppress("DEPRECATION")
        createMdc3Theme(
            context = context,
            layoutDirection = LayoutDirection.Rtl,
            setTextColors = true,
            readTypography = false,
            readShapes = false,
        )
    return colorScheme!!.also { knownColors = KnownColors(context, configuration, it) }
}
