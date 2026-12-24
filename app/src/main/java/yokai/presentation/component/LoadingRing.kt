package yokai.presentation.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.widget.LoadingRing as LoadingRingView

/** Same as the [LoadingRingView] of the pages that aren't made in Compose */
@Composable
fun LoadingRing(
    modifier: Modifier = Modifier,
    size: Dp = LoadingRingView.DEFAULT_SIZE.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val turn by rememberInfiniteTransition(label = "loadingRing").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(LoadingRingView.TURN_DURATION.toInt(), easing = LinearEasing)),
        label = "turn",
    )
    Spacer(
        modifier
            .size(size)
            .graphicsLayer { rotationZ = turn }
            .drawWithCache {
                val brush = Brush.sweepGradient(
                    LoadingRingView.START_ANGLE / 360f to color.copy(alpha = 0f),
                    (LoadingRingView.START_ANGLE + LoadingRingView.SWEEP_ANGLE) / 360f to color,
                    1f to color,
                )
                onDrawBehind { drawRing(brush, LoadingRingView.START_ANGLE, LoadingRingView.SWEEP_ANGLE) }
            },
    )
}

fun DrawScope.drawRing(brush: Brush, startAngle: Float, sweepAngle: Float) {
    val width = LoadingRingView.strokeWidth(size.minDimension)
    drawArc(
        brush = brush,
        startAngle = startAngle,
        sweepAngle = sweepAngle,
        useCenter = false,
        topLeft = Offset(width / 2f, width / 2f),
        size = Size(size.width - width, size.height - width),
        style = Stroke(width, cap = StrokeCap.Round),
    )
}

@Preview
@Composable
private fun LoadingRingPreview() {
    LoadingRing()
}
