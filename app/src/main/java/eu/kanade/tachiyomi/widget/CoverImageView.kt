package eu.kanade.tachiyomi.widget

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import androidx.appcompat.widget.AppCompatImageView

/**
 * Shows a cover without laying the whole screen out again, unless its own size comes from the image. Otherwise each cover
 * that arrives while a list is scrolled makes it place all of its rows once more.
 */
class CoverImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatImageView(context, attrs) {

    private var isChangingImage = false

    override fun setImageDrawable(drawable: Drawable?) {
        isChangingImage = true
        super.setImageDrawable(drawable)
        isChangingImage = false
    }

    override fun requestLayout() {
        val params = layoutParams
        if (isChangingImage && params != null && hasOwnSize(params.width, params.height, adjustViewBounds)) return
        super.requestLayout()
    }

    companion object {
        /** Whether an image has the same size no matter what is shown in it */
        internal fun hasOwnSize(width: Int, height: Int, adjustsToImage: Boolean) = when {
            width == WRAP_CONTENT || height == WRAP_CONTENT -> false
            adjustsToImage -> width > 0 && height > 0
            else -> true
        }
    }
}
