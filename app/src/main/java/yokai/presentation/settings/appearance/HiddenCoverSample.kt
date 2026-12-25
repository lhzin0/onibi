package yokai.presentation.settings.appearance

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.storage.preference.collectAsState
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.util.system.animatorDurationScale
import kotlinx.coroutines.delay
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.i18n.MR

/** Covers of a list, with the one that would be hidden in the middle. It shows by itself how to see it, and can be held */
@Composable
fun HiddenCoverSample(preferences: PreferencesHelper = Injekt.get()) {
    val canAnimate = LocalContext.current.animatorDurationScale > 0f
    val haptic = LocalHapticFeedback.current
    val isHidden by preferences.blurNsfwCovers().collectAsState()
    var isHeld by remember { mutableStateOf(false) }
    var isHeldByItself by remember { mutableStateOf(false) }
    var isTouched by remember { mutableStateOf(false) }

    LaunchedEffect(isHidden, isTouched) {
        isHeldByItself = false
        if (!isHidden || isTouched || !canAnimate) return@LaunchedEffect
        repeat(2) {
            delay(1400)
            isHeldByItself = true
            delay(1400)
            isHeldByItself = false
        }
    }

    val isShown = isHeld || isHeldByItself
    val cover by animateFloatAsState(if (isHidden && !isShown) 1f else 0f, moveSpec(), label = "cover")
    val scale by animateFloatAsState(if (isHidden && isShown) 1.06f else 1f, moveSpec(), label = "scale")
    // The switch above says it in words
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp).clearAndSetSemantics {}) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
            CoverPicture(SampleCover.PEAK, COVER)
            Box(
                modifier = Modifier
                    .pointerInput(isHidden) {
                        detectTapGestures(
                            onPress = {
                                isTouched = true
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    isHeld = false
                                }
                            },
                            onLongPress = {
                                if (isHidden) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isHeld = true
                            },
                        )
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .then(COVER),
                contentAlignment = Alignment.Center,
            ) {
                CoverPicture(SampleCover.SUN, Modifier.matchParentSize().blur(24.dp * cover))
                Box(
                    Modifier.matchParentSize().graphicsLayer { alpha = cover }
                        .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier else Modifier.background(BLURRED_SUN))
                        .background(Color.Black.copy(alpha = 0.25f)),
                    Alignment.Center,
                ) { Symbol(R.drawable.ic_eye_off_24dp, Color.White, 26.dp) }
                // Where a finger would be
                androidx.compose.animation.AnimatedVisibility(
                    visible = isHeldByItself,
                    enter = fadeIn(tween(120)) + scaleIn(moveSpec(), initialScale = 1.6f),
                    exit = fadeOut(tween(120)),
                ) {
                    Box(
                        Modifier.size(36.dp).background(Color.White.copy(alpha = 0.35f), CircleShape)
                            .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                    )
                }
            }
            CoverPicture(SampleCover.STREET, COVER)
        }
        val hint = when {
            !isHidden -> MR.strings.hidden_cover_off
            isShown -> MR.strings.hidden_cover_held
            else -> MR.strings.hidden_cover_on_list
        }
        Box(Modifier.padding(top = 12.dp)) {
            // The room of the longest one, or what's below would move with each change
            HINTS.forEach { PreviewHint(stringResource(it), Modifier.alpha(0f)) }
            Crossfade(hint, animationSpec = tween(MOVE_DURATION), label = "hint") { PreviewHint(stringResource(it)) }
        }
    }
}

private val HINTS = listOf(MR.strings.hidden_cover_off, MR.strings.hidden_cover_held, MR.strings.hidden_cover_on_list)

private val COVER = Modifier.size(76.dp, 108.dp).clip(RoundedCornerShape(12.dp))

/** In place of blurring it, which needs Android 12 */
private val BLURRED_SUN = Brush.radialGradient(listOf(Color(0xFFAF8A57), SampleCover.SUN.dark))
