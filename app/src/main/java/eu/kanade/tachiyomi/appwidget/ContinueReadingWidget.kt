package eu.kanade.tachiyomi.appwidget

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.core.graphics.drawable.toBitmap
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Scale
import coil3.transform.RoundedCornersTransformation
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.appwidget.components.ContinueReadingContent
import eu.kanade.tachiyomi.appwidget.components.ContinueReadingCoverHeight
import eu.kanade.tachiyomi.appwidget.components.ContinueReadingCoverWidth
import eu.kanade.tachiyomi.appwidget.components.LockedWidget
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.recents.RecentsPresenter
import eu.kanade.tachiyomi.ui.security.CategoryLock
import eu.kanade.tachiyomi.util.chapter.ChapterUtil.Companion.preferredChapterName
import eu.kanade.tachiyomi.util.system.dpToPx
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy
import yokai.domain.manga.models.cover
import yokai.domain.recents.interactor.GetRecents

/** The series that were read last, each opening the reader right where it was left */
class ContinueReadingWidget : GlanceAppWidget() {

    private val app: Application by injectLazy()
    private val securityPreferences: SecurityPreferences by injectLazy()

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val loadedRefresh = refreshes.value
        val loadedItems = loadItems()
        provideContent {
            // This keeps running for a while, during which updating the widget doesn't start it over
            val refresh by refreshes.collectAsState()
            val items by produceState(loadedItems, refresh) {
                if (refresh != loadedRefresh) value = loadItems()
            }
            if (securityPreferences.useBiometrics().get()) LockedWidget() else ContinueReadingContent(items)
        }
    }

    private suspend fun loadItems(
        getRecents: GetRecents = Injekt.get(),
        preferences: PreferencesHelper = Injekt.get(),
    ): List<ContinueReadingItem> {
        // Don't show anything when lock is active
        if (securityPreferences.useBiometrics().get()) return emptyList()
        val items = mutableListOf<ContinueReadingItem>()
        val hiddenTitles = CategoryLock.hiddenTitles(isOutsideApp = true)
        for ((manga, lastRead) in getRecents.awaitBySeries(filterScanlators = true, isResuming = false)) {
            if (items.size == MAX_ITEMS) break
            if (manga.id in hiddenTitles) continue
            // Series without anything left to read are skipped
            val chapter = (if (lastRead.read) RecentsPresenter.getNextChapter(manga) else lastRead) ?: continue
            items += ContinueReadingItem(
                mangaId = manga.id ?: continue,
                chapterId = chapter.id ?: continue,
                title = manga.title,
                chapter = chapter.preferredChapterName(app, manga, preferences),
                page = chapter.last_page_read,
                pageCount = if (chapter.pages_left > 0) chapter.last_page_read + chapter.pages_left else 0,
                cover = loadCover(manga),
            )
        }
        return items
    }

    private suspend fun loadCover(manga: Manga): Bitmap? {
        val request = ImageRequest.Builder(app)
            .data(manga.cover())
            .memoryCachePolicy(CachePolicy.DISABLED)
            .precision(Precision.EXACT)
            .size(ContinueReadingCoverWidth.value.toInt().dpToPx, ContinueReadingCoverHeight.value.toInt().dpToPx)
            .scale(Scale.FILL)
            .apply {
                // Handled by the system after this
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    transformations(RoundedCornersTransformation(app.resources.getDimension(R.dimen.appwidget_inner_radius)))
                }
            }
            .build()
        return app.imageLoader.execute(request).image?.asDrawable(app.resources)?.toBitmap()
    }

    companion object {
        const val MAX_ITEMS = 5

        private val refreshes = MutableStateFlow(0)

        suspend fun refresh(context: Context) {
            refreshes.update { it + 1 }
            ContinueReadingWidget().updateAll(context)
        }
    }
}

class ContinueReadingReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContinueReadingWidget()
}

data class ContinueReadingItem(
    val mangaId: Long,
    val chapterId: Long,
    val title: String,
    val chapter: String,
    /** Index of the page it was left at */
    val page: Int,
    /** Zero when it isn't known */
    val pageCount: Int,
    val cover: Bitmap?,
) {
    /** Null for chapters that weren't started yet */
    val progress: Float?
        get() = if (page > 0 && pageCount > 0) ((page + 1f) / pageCount).coerceIn(0f, 1f) else null

    // Not ReaderActivity.newIntent, which also changes what the app does as a reader that's open is left
    fun intent(context: Context): Intent = Intent(context, ReaderActivity::class.java)
        .putExtra("manga", mangaId)
        .putExtra("chapter", chapterId)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        // https://issuetracker.google.com/issues/238793260
        .addCategory(chapterId.toString())
}
