package eu.kanade.tachiyomi.ui.setting

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import eu.kanade.tachiyomi.R
import yokai.presentation.theme.YokaiTheme

/** Shows [content] in place of a row. The title is only used for searching */
class ComposePreference(
    context: Context,
    /** Whether it's a part of the card that it's next to */
    val isOnCard: Boolean,
    private val content: @Composable () -> Unit,
) : Preference(context) {

    init {
        layoutResource = R.layout.compose_preference
        isSelectable = false
        isPersistent = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        (holder.itemView as ComposeView).setContent { YokaiTheme(content) }
    }
}
