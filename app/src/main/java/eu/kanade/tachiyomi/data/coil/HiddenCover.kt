package eu.kanade.tachiyomi.data.coil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.MotionEvent
import android.view.View
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.runtime.compositionLocalOf
import androidx.core.graphics.scale
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.extension.ExtensionManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.max

/** Whether covers of [sourceId] are blurred until held, as wanted for 18+ sources */
fun isCoverHidden(sourceId: Long): Boolean =
    Injekt.get<PreferencesHelper>().blurNsfwCovers().get() && Injekt.get<ExtensionManager>().isNsfwSource(sourceId)

fun ImageRequest.Builder.hideCover(context: Context) = transformations(HiddenCoverTransformation(context))

/** Whether a cover is being held, so that it's shown even if it's hidden otherwise */
val LocalCoverRevealed = compositionLocalOf { false }

/** Blurs a cover until nothing in it can be told, on any version of Android */
private class HiddenCoverTransformation(private val context: Context) : Transformation() {

    override val cacheKey = "hidden_cover"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        // Going back up in small steps keeps the few pixels left from showing as squares
        var result = input.scale(BLURRED_WIDTH, max(BLURRED_WIDTH * input.height / input.width, 1))
        repeat(STEPS) { result = result.scale(result.width * 2, result.height * 2) }
        val output = result.copy(Bitmap.Config.ARGB_8888, true)
        val icon = AppCompatResources.getDrawable(context, R.drawable.ic_eye_off_24dp)!!.mutate()
        val iconSize = output.width / 3
        val left = (output.width - iconSize) / 2
        val top = (output.height - iconSize) / 2
        icon.setBounds(left, top, left + iconSize, top + iconSize)
        icon.setTint(Color.WHITE)
        Canvas(output).apply {
            drawColor(SHADE)
            icon.draw(this)
        }
        return output
    }

    private companion object {
        const val BLURRED_WIDTH = 5
        const val STEPS = 5
        const val SHADE = 0x40000000
    }
}

/**
 * Calls [reveal] with true once this view is held, and with false as it's let go. A long press does
 * nothing else then. It takes the touch listener of the view, so anything else goes in [onTouch].
 * [onLongClick] is what it does when [isHidden] says that there's nothing to reveal.
 */
fun View.revealCoverOnHold(
    isHidden: () -> Boolean,
    onLongClick: ((View) -> Boolean)? = null,
    onTouch: (MotionEvent) -> Unit = {},
    reveal: (Boolean) -> Unit,
) {
    var isRevealed = false
    setOnLongClickListener {
        if (!isHidden()) return@setOnLongClickListener onLongClick?.invoke(it) ?: false
        isRevealed = true
        reveal(true)
        true
    }
    setOnTouchListener { _, event ->
        onTouch(event)
        val isOver = event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL
        if (isOver && isRevealed) {
            isRevealed = false
            reveal(false)
        }
        false
    }
}
