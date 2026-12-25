package eu.kanade.tachiyomi.ui.download

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.annotation.LayoutRes
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.vectordrawable.graphics.drawable.AnimatedVectorDrawableCompat
import com.google.android.material.progressindicator.CircularProgressIndicator
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.databinding.DownloadButtonBinding
import eu.kanade.tachiyomi.util.system.getResourceColor
import yokai.i18n.MR
import yokai.util.lang.getString

class DownloadButton @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    FrameLayout(context, attrs) {

    var accentColor = context.getResourceColor(R.attr.colorSecondary)
        set(value) {
            field = value
            activeColor = ColorUtils.blendARGB(value, bgColor, 0.05f)
            downloadedColor = ColorUtils.blendARGB(value, cOnBgColor, 0.3f)
        }
    private val bgColor = context.getResourceColor(R.attr.background)
    private val cOnBgColor = context.getResourceColor(R.attr.colorOnBackground)
    private var activeColor = ColorUtils.blendARGB(accentColor, bgColor, 0.05f)
    private var downloadedColor = ColorUtils.blendARGB(accentColor, cOnBgColor, 0.3f)
    private val progressBGColor by lazy { ContextCompat.getColor(context, R.color.divider) }
    private val disabledColor by lazy {
        ContextCompat.getColor(context, R.color.material_on_surface_disabled)
    }
    private val downloadedTextColor = context.getResourceColor(R.attr.background)
    private val errorColor by lazy { ContextCompat.getColor(context, R.color.md_red_500) }
    private val filledCircle by lazy {
        ContextCompat.getDrawable(context, R.drawable.filled_circle)?.mutate()
    }
    private val borderCircle by lazy {
        ContextCompat.getDrawable(context, R.drawable.border_circle)?.mutate()
    }
    private val downloadDrawable by lazy {
        ContextCompat.getDrawable(context, R.drawable.ic_arrow_downward_24dp)?.mutate()
    }
    private val notDownloadedDrawable by lazy {
        ContextCompat.getDrawable(context, R.drawable.ic_download_line_24dp)?.mutate()
    }
    private val checkDrawable by lazy {
        ContextCompat.getDrawable(context, R.drawable.ic_check_24dp)?.mutate()
    }
    private val filledAnim by lazy {
        AnimatedVectorDrawableCompat.create(context, R.drawable.anim_outline_to_filled)
    }
    private val checkAnim by lazy {
        AnimatedVectorDrawableCompat.create(context, R.drawable.anim_dl_to_check_to_dl)
    }
    private var iconAnimation: ObjectAnimator? = null
    private var isDownloading = false
    private var canBeSeen = false

    // Every row of a chapter has this button, but few of them ever show a download going on
    private var progressIndicator: CircularProgressIndicator? = null
    private var queueIndicator: CircularProgressIndicator? = null

    private lateinit var binding: DownloadButtonBinding

    override fun onFinishInflate() {
        super.onFinishInflate()
        binding = DownloadButtonBinding.bind(this)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        canBeSeen = isVisible
        updateIconAnimation()
    }

    /** The icon blinks while downloading, but not in the rows that left the screen, where nothing else would stop it */
    private fun updateIconAnimation() {
        if (!isDownloading || !canBeSeen) {
            iconAnimation?.cancel()
            iconAnimation = null
            if (::binding.isInitialized) binding.downloadIcon.alpha = 1f
        } else if (iconAnimation?.isRunning != true) {
            iconAnimation = ObjectAnimator.ofFloat(binding.downloadIcon, "alpha", 1f, 0f).apply {
                duration = 1000
                repeatCount = ObjectAnimator.INFINITE
                repeatMode = ObjectAnimator.REVERSE
                start()
            }
        }
    }

    private fun addIndicator(@LayoutRes layout: Int): CircularProgressIndicator {
        val indicator = LayoutInflater.from(context).inflate(layout, this, false) as CircularProgressIndicator
        addView(indicator, indexOfChild(binding.downloadIcon))
        return indicator
    }

    fun setDownloadStatus(state: Download.State, progress: Int = 0, animated: Boolean = false) {
        isDownloading = state == Download.State.DOWNLOADING
        updateIconAnimation()
        contentDescription = context.getString(
            when (state) {
                Download.State.CHECKED -> MR.strings.selected
                Download.State.NOT_DOWNLOADED -> MR.strings.download
                Download.State.QUEUE -> MR.strings.in_download_queue
                Download.State.DOWNLOADING -> MR.strings.downloading
                Download.State.DOWNLOADED -> MR.strings.downloaded
                Download.State.ERROR -> MR.strings.download_error
            },
        )
        binding.downloadIcon.setImageDrawable(
            if (state == Download.State.CHECKED) {
                checkDrawable
            } else {
                downloadDrawable
            },
        )
        if (state != Download.State.DOWNLOADING) progressIndicator?.isVisible = false
        if (state != Download.State.QUEUE) queueIndicator?.isVisible = false
        when (state) {
            Download.State.CHECKED -> {
                binding.downloadBorder.isVisible = true
                binding.downloadBorder.setImageDrawable(filledCircle)
                binding.downloadBorder.drawable.setTint(activeColor)
                binding.downloadIcon.drawable.setTint(downloadedTextColor)
            }

            Download.State.NOT_DOWNLOADED -> {
                binding.downloadBorder.isVisible = false
                binding.downloadIcon.setImageDrawable(notDownloadedDrawable)
                binding.downloadIcon.drawable.setTint(accentColor)
            }

            Download.State.QUEUE -> {
                binding.downloadBorder.isVisible = false
                val indicator = queueIndicator
                    ?: addIndicator(R.layout.download_button_queue).also { queueIndicator = it }
                indicator.setIndicatorColor(accentColor)
                indicator.isVisible = true
                progressIndicator?.isIndeterminate = true
                binding.downloadIcon.drawable.setTint(disabledColor)
            }

            Download.State.DOWNLOADING -> {
                binding.downloadBorder.isVisible = true
                val indicator = progressIndicator
                    ?: addIndicator(R.layout.download_button_progress).also { progressIndicator = it }
                indicator.isVisible = true
                binding.downloadBorder.setImageDrawable(borderCircle)
                indicator.isIndeterminate = false
                indicator.progress = progress
                binding.downloadBorder.drawable.setTint(progressBGColor)
                indicator.setIndicatorColor(downloadedColor)
                binding.downloadIcon.drawable.setTint(disabledColor)
            }

            Download.State.DOWNLOADED -> {
                binding.downloadBorder.isVisible = true
                binding.downloadBorder.drawable.setTint(downloadedColor)
                if (animated) {
                    binding.downloadBorder.setImageDrawable(filledAnim)
                    binding.downloadIcon.setImageDrawable(checkAnim)
                    filledAnim?.start()
                    val alphaAnimation = ValueAnimator.ofArgb(disabledColor, downloadedTextColor)
                    alphaAnimation.addUpdateListener { valueAnimator ->
                        binding.downloadIcon.drawable.setTint(valueAnimator.animatedValue as Int)
                    }
                    alphaAnimation.doOnEnd {
                        binding.downloadIcon.drawable.setTint(downloadedTextColor)
                        checkAnim?.start()
                    }
                    alphaAnimation.duration = 150
                    alphaAnimation.start()
                    binding.downloadBorder.drawable.setTint(downloadedColor)
                } else {
                    binding.downloadBorder.setImageDrawable(filledCircle)
                    binding.downloadBorder.drawable.setTint(downloadedColor)
                    binding.downloadIcon.drawable.setTint(downloadedTextColor)
                }
            }

            Download.State.ERROR -> {
                binding.downloadBorder.isVisible = true
                binding.downloadBorder.setImageDrawable(borderCircle)
                binding.downloadBorder.drawable.setTint(errorColor)
                binding.downloadIcon.drawable.setTint(errorColor)
            }
        }
    }
}
