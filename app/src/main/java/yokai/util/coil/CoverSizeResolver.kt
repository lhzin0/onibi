package yokai.util.coil

import android.widget.ImageView
import coil3.size.Dimension
import coil3.size.Size
import coil3.size.SizeResolver
import coil3.size.ViewSizeResolver

/**
 * The width of [view] along with the lowest height that it may get. The one it has now is still that of the title shown
 * there before, and a cover in memory that isn't as tall as what's asked for is read from the disk again.
 */
class CoverSizeResolver(private val view: ImageView) : SizeResolver {
    private val viewSize = ViewSizeResolver(view)

    override suspend fun size() = Size(viewSize.size().width, Dimension(view.minimumHeight.coerceAtLeast(1)))
}
