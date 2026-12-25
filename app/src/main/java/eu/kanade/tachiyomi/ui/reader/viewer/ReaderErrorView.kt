package eu.kanade.tachiyomi.ui.reader.viewer

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import androidx.core.view.isVisible
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.databinding.ReaderErrorBinding
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import eu.kanade.tachiyomi.util.system.ThemeUtil
import eu.kanade.tachiyomi.util.system.getResourceColor

class ReaderErrorView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    LinearLayout(context, attrs) {
    lateinit var binding: ReaderErrorBinding
        private set

    var viewer: PagerViewer? = null
        set(value) {
            field = value
            binding.actionRetry.viewer = viewer
            binding.actionOpenInWebView.viewer = viewer
        }

    override fun onFinishInflate() {
        super.onFinishInflate()
        binding = ReaderErrorBinding.bind(this)
    }

    /** @param readerTheme background that it's over, which may not go with the theme of the app */
    fun configureView(url: String?, readerTheme: Int): ReaderErrorBinding {
        binding.errorText.setTextColor(ThemeUtil.readerContentColor(readerTheme, context.getResourceColor(R.attr.colorOnBackground)))
        binding.errorIcon.setColorFilter(ThemeUtil.readerContentColor(readerTheme, context.getColor(R.color.panel_secondary_text)))
        if (url?.startsWith("http", true) == true) {
            binding.actionOpenInWebView.isVisible = true
            binding.actionOpenInWebView.setOnClickListener {
                context.startActivity(WebViewActivity.newIntent(context, url))
            }
        } else {
            binding.actionOpenInWebView.isVisible = false
        }
        binding.root.isVisible = true
        return binding
    }
}
