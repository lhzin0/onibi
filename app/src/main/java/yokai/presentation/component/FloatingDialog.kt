package yokai.presentation.component

import android.graphics.drawable.Drawable
import androidx.annotation.DimenRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.widget.WindowBackdrop
import eu.kanade.tachiyomi.widget.WindowGlassDrawable
import kotlin.math.roundToInt
import androidx.compose.material3.AlertDialog as MaterialAlertDialog

/** Same as the one from Material, looking like those that aren't made in Compose */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    PrepareWindowGlass()
    MaterialAlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.windowGlass(R.dimen.floating_dialog_corner),
        dismissButton = dismissButton,
        title = title,
        text = text,
        shape = RoundedCornerShape(dimensionResource(R.dimen.floating_dialog_corner)),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        properties = properties,
    )
}

/** Has what's behind ready by the time the window opens. To be used from outside of it. */
@Composable
fun PrepareWindowGlass() {
    val context = LocalContext.current
    remember(context) { WindowBackdrop.of(context)?.also(WindowBackdrop::prepare) }
}

/** The background of something that covers a window of its own */
fun Modifier.windowGlass(@DimenRes corner: Int): Modifier = composed {
    val view = LocalView.current
    var changes by remember { mutableIntStateOf(0) }
    var position by remember { mutableStateOf(Offset.Zero) }
    // The drawable only holds a weak reference to its callback
    val callback = remember {
        object : Drawable.Callback {
            override fun invalidateDrawable(who: Drawable) {
                changes++
            }
            override fun scheduleDrawable(who: Drawable, what: Runnable, time: Long) = Unit
            override fun unscheduleDrawable(who: Drawable, what: Runnable) = Unit
        }
    }
    val glass = remember(view) { WindowGlassDrawable(view, view.resources.getDimension(corner)) }
    glass.callback = callback
    this
        .onPlaced { position = it.positionInRoot() }
        .drawBehind {
            changes
            val left = position.x.roundToInt()
            val top = position.y.roundToInt()
            glass.setBounds(left, top, left + size.width.roundToInt(), top + size.height.roundToInt())
            translate(-left.toFloat(), -top.toFloat()) {
                drawIntoCanvas { glass.draw(it.nativeCanvas) }
            }
        }
}
