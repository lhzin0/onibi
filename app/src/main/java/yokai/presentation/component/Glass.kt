package yokai.presentation.component

import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.getResourceColor
import eu.kanade.tachiyomi.widget.GlassEdge
import eu.kanade.tachiyomi.widget.GlassSurface

/** Keeps in [backdrop] what is drawn, for the [glass] over it */
fun Modifier.glassBackdrop(backdrop: GraphicsLayer): Modifier = drawWithContent {
    backdrop.record { this@drawWithContent.drawContent() }
    drawLayer(backdrop)
}

/**
 * The background of a floating surface, looking like the ones that aren't made in Compose. It has to have the same
 * parent as the content with the [glassBackdrop], which has to start where the parent does.
 */
fun Modifier.glass(backdrop: GraphicsLayer, shape: Shape): Modifier = composed {
    val context = LocalContext.current
    val surface = remember(context) { context.getResourceColor(R.attr.colorFloatingSurface) }
    val window = remember(context) { context.getResourceColor(R.attr.colorSurface) }
    val isBlurred = remember(context) { GlassSurface.isAvailable(context) }
    val tint = Color(surface).copy(alpha = if (isBlurred) GlassSurface.tintAlpha(surface) / 255f else 1f)
    val blurred = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    this
        .onPlaced { position = it.positionInParent() }
        .clip(shape)
        .drawBehind {
            if (isBlurred) {
                blurred.renderEffect = BlurEffect(20.dp.toPx(), 20.dp.toPx())
                blurred.record {
                    drawRect(Color(window))
                    translate(-position.x, -position.y) { drawLayer(backdrop) }
                }
                drawLayer(blurred)
            }
            drawRect(tint)
        }
        .border(
            GlassEdge.WIDTH.dp,
            Brush.verticalGradient(listOf(Color(GlassEdge.topColor(surface)), Color(GlassEdge.bottomColor(surface)))),
            shape,
        )
}
