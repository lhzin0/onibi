package eu.kanade.tachiyomi.ui.setting

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.preference.Preference
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceViewHolder
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.R
import yokai.presentation.theme.YokaiTheme
import yokai.util.lang.getString

/** Shows [content] in place of a row. The title is only used for searching, and pictures have none */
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

fun PreferenceGroup.composePreference(
    key: String,
    titleRes: StringResource? = null,
    isOnCard: Boolean = true,
    content: @Composable () -> Unit,
) = add(
    ComposePreference(context, isOnCard, content).also {
        it.key = key
        it.title = titleRes?.let(context::getString)
    },
)
