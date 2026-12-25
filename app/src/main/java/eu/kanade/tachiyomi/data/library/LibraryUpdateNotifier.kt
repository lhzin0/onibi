package eu.kanade.tachiyomi.data.library

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import co.touchlab.kermit.Logger
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.LibraryManga
import eu.kanade.tachiyomi.data.notification.NotificationHandler
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.helpUrl
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.security.CategoryLock
import eu.kanade.tachiyomi.util.chapter.ChapterUtil.Companion.preferredChapterName
import eu.kanade.tachiyomi.util.lang.chop
import eu.kanade.tachiyomi.util.system.e
import eu.kanade.tachiyomi.util.system.notification
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notificationManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import uy.kohesive.injekt.injectLazy
import yokai.domain.manga.models.cover
import yokai.i18n.MR
import yokai.util.lang.getString
import android.R as AR

class LibraryUpdateNotifier(private val context: Context) {

    private val preferences: PreferencesHelper by injectLazy()

    /**
     * Pending intent of action that cancels the library update
     */
    private val cancelIntent by lazy {
        NotificationReceiver.cancelLibraryUpdatePendingBroadcast(context)
    }

    /**
     * Bitmap of the app for notifications.
     */
    private val notificationBitmap by lazy {
        BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
    }

    private var lastProgressUpdate = 0L

    /**
     * Cached progress notification to avoid creating a lot.
     */
    val progressNotificationBuilder by lazy {
        context.notificationBuilder(Notifications.CHANNEL_LIBRARY_PROGRESS) {
            setContentTitle(context.getString(MR.strings.updating_library))
            setSmallIcon(R.drawable.ic_refresh_24dp)
            setLargeIcon(notificationBitmap)
            setOngoing(true)
            setOnlyAlertOnce(true)
            setProgress(0, 0, true)
            setRequestPromotedOngoing(true)
            color = ContextCompat.getColor(context, R.color.secondaryTachiyomi)
            addAction(R.drawable.ic_close_24dp, context.getString(AR.string.cancel), cancelIntent)
        }
    }

    /**
     * Shows the notification containing the currently updating manga and the progress.
     *
     * @param manga the manga that's being updated.
     * @param current the current progress.
     * @param total the total progress.
     */
    @Synchronized
    fun showProgressNotification(manga: Manga, current: Int, total: Int) {
        // Posting a promoted ongoing notification for every entry makes the notification shade stutter.
        val now = SystemClock.elapsedRealtime()
        if (now - lastProgressUpdate < PROGRESS_UPDATE_INTERVAL_MS) return
        lastProgressUpdate = now
        context.notificationManager.notify(
            Notifications.ID_LIBRARY_PROGRESS,
            progressNotificationBuilder
                .setContentTitle("${context.getString(MR.strings.updating_library)} (${current + 1}/$total)")
                .setContentText(if (preferences.hideNotificationContent().get()) null else manga.title)
                .setProgress(total, current, false)
                .build(),
        )
    }

    /**
     * Shows notification containing update entries that failed with action to open full log.
     *
     * @param errors List of entry titles that failed to update.
     * @param uri Uri for error log file containing all titles that failed.
     */
    fun showUpdateErrorNotification(errors: List<String>, uri: Uri) {
        if (errors.isEmpty()) {
            return
        }
        val pendingIntent = NotificationReceiver.openErrorOrSkippedLogPendingActivity(context, uri)
        context.notificationManager.notify(
            Notifications.ID_LIBRARY_ERROR,
            context.notificationBuilder(Notifications.CHANNEL_LIBRARY_ERROR) {
                setContentTitle(context.getString(MR.strings.notification_update_error, errors.size))
                setContentText(context.getString(MR.strings.tap_to_see_details))
                setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        errors.joinToString("\n") {
                            it.chop(TITLE_MAX_LEN)
                        },
                    ),
                )
                setContentIntent(pendingIntent)
                setSmallIcon(R.drawable.ic_onibi)
                addAction(
                    R.drawable.ic_file_open_24dp,
                    context.getString(MR.strings.open_log),
                    pendingIntent,
                )
                addAction(
                    R.drawable.ic_file_open_24dp,
                    context.getString(MR.strings.view_errors),
                    NotificationReceiver.openLibraryUpdateErrorsPendingActivity(context),
                )
            }
                .build(),
        )
    }

    /**
     * Shows notification containing update entries that were skipped with actions to open full log and learn more.
     *
     * @param skips List of entry titles that were skipped.
     * @param uri Uri for error log file containing all titles that were skipped.
     */
    fun showUpdateSkippedNotification(skips: List<String>, uri: Uri) {
        if (skips.isEmpty()) {
            return
        }

        val pendingIntent = NotificationReceiver.openErrorOrSkippedLogPendingActivity(context, uri)
        context.notificationManager.notify(
            Notifications.ID_LIBRARY_SKIPPED,
            context.notificationBuilder(Notifications.CHANNEL_LIBRARY_SKIPPED) {
                setContentTitle(context.getString(MR.strings.notification_update_skipped, skips.size))
                setContentText(context.getString(MR.strings.tap_to_see_details))
                setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        skips.joinToString("\n") {
                            it.chop(TITLE_MAX_LEN)
                        },
                    ),
                )
                // Tapping the body opens the log directly, same as the error notification -
                // the help page is reached via the explicit "Learn why" action instead.
                setContentIntent(pendingIntent)
                setSmallIcon(R.drawable.ic_onibi)
                addAction(
                    R.drawable.ic_file_open_24dp,
                    context.getString(MR.strings.open_log),
                    pendingIntent,
                )
                addAction(
                    R.drawable.ic_help_outline_24dp,
                    context.getString(MR.strings.learn_why),
                    NotificationHandler.openUrl(context, HELP_SKIPPED_URL),
                )
            }
                .build(),
        )
    }

    /**
     * Shows what an update found: all of the titles in one notification, and then one for each of them.
     * The update has to wait for it, as the system may stop the app as soon as it's over.
     *
     * @param updates the titles with new chapters.
     */
    suspend fun showResultNotification(updates: Map<LibraryManga, Array<Chapter>>) {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val hideContent = preferences.hideNotificationContent().get()
        val hiddenTitles = CategoryLock.hiddenTitles(isOutsideApp = true)
        val hideTitles = hideContent || updates.keys.any { it.manga.id in hiddenTitles }
        context.notificationManager.notify(Notifications.ID_NEW_CHAPTERS, newChaptersSummary(updates.keys, hideTitles))
        if (hideContent) return

        val shown = updates.entries.filter { it.key.manga.id !in hiddenTitles }.take(MAX_TITLES)
        makeRoomFor(shown.map { it.key.manga.id.hashCode() })
        shown.forEach { (manga, chapters) ->
            try {
                context.notificationManager.notify(manga.manga.id.hashCode(), newChaptersNotification(manga.manga, chapters))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e(e) { "Failed to show the new chapters of a title" }
            }
        }
    }

    /**
     * The system drops the notifications of an app that has too many of them, the ones that aren't about
     * chapters too. So the oldest titles give their place to the ones that are about to be shown.
     */
    private fun makeRoomFor(ids: List<Int>) {
        context.notificationManager.activeNotifications
            .filter {
                it.notification.group == Notifications.GROUP_NEW_CHAPTERS && it.id != Notifications.ID_NEW_CHAPTERS && it.id !in ids
            }
            .sortedByDescending { it.postTime }
            .drop(MAX_TITLES - ids.size)
            .forEach { context.notificationManager.cancel(it.id) }
    }

    private fun newChaptersSummary(titles: Set<LibraryManga>, hideTitles: Boolean): Notification =
        context.notification(Notifications.CHANNEL_NEW_CHAPTERS) {
            setSmallIcon(R.drawable.ic_onibi)
            setLargeIcon(notificationBitmap)
            setContentTitle(context.getString(MR.strings.new_chapters_found))
            color = ContextCompat.getColor(context, R.color.secondaryTachiyomi)
            // Content text must always be set, even when "hide notification content"
            // is on and there's a single update: falling through with no content text
            // at all left the summary notification visibly empty in that case.
            setContentText(
                if (hideTitles || titles.size > 1) {
                    context.getString(MR.plurals.for_n_titles, titles.size, titles.size)
                } else {
                    titles.first().manga.title.chop(45)
                },
            )
            if (!hideTitles && titles.size > 1) {
                setStyle(NotificationCompat.BigTextStyle().bigText(titles.joinToString("\n") { it.manga.title.chop(45) }))
            }
            priority = NotificationCompat.PRIORITY_HIGH
            setGroup(Notifications.GROUP_NEW_CHAPTERS)
            setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            setGroupSummary(true)
            setContentIntent(getNotificationIntent())
            setAutoCancel(true)
        }

    private suspend fun newChaptersNotification(manga: Manga, chapters: Array<Chapter>): Notification {
        val cover = loadCover(manga)
        val chapterNames = chapters.map { it.preferredChapterName(context, manga, preferences) }
        return context.notification(Notifications.CHANNEL_NEW_CHAPTERS) {
            setSmallIcon(R.drawable.ic_onibi)
            setLargeIcon(cover)
            setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            setContentTitle(manga.title)
            color = ContextCompat.getColor(context, R.color.secondaryTachiyomi)
            val chaptersNames = if (chapterNames.size > MAX_CHAPTERS) {
                "${chapterNames.take(MAX_CHAPTERS - 1).joinToString(", ")}, " +
                    context.getString(
                        MR.plurals.notification_and_n_more,
                        (chapterNames.size - (MAX_CHAPTERS - 1)),
                        (chapterNames.size - (MAX_CHAPTERS - 1)),
                    )
            } else {
                chapterNames.joinToString(", ")
            }
            setContentText(chaptersNames)
            setStyle(NotificationCompat.BigTextStyle().bigText(chaptersNames))
            priority = NotificationCompat.PRIORITY_HIGH
            setGroup(Notifications.GROUP_NEW_CHAPTERS)
            setContentIntent(NotificationReceiver.openChapterPendingActivity(context, manga, chapters.first()))
            addAction(
                R.drawable.ic_eye_24dp,
                context.getString(MR.strings.mark_as_read),
                NotificationReceiver.markAsReadPendingBroadcast(context, manga, chapters, Notifications.ID_NEW_CHAPTERS),
            )
            addAction(
                R.drawable.ic_book_24dp,
                context.getString(MR.strings.view_chapters),
                NotificationReceiver.openChapterPendingActivity(context, manga, Notifications.ID_NEW_CHAPTERS),
            )
            setAutoCancel(true)
        }
    }

    /** Goes without it when it takes long, as one that isn't saved waits behind the downloads of the source */
    private suspend fun loadCover(manga: Manga): Bitmap? = withTimeoutOrNull(COVER_TIMEOUT_MS) {
        val request = ImageRequest.Builder(context).data(manga.cover())
            .networkCachePolicy(CachePolicy.DISABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .transformations(CircleCropTransformation())
            .size(width = ICON_SIZE, height = ICON_SIZE).build()
        (context.imageLoader.execute(request).image?.asDrawable(context.resources) as? BitmapDrawable)?.bitmap
    }

    fun showQueueSizeWarningNotification() {
        val notification = context.notificationBuilder(Notifications.CHANNEL_LIBRARY_PROGRESS) {
            setContentTitle(context.getString(MR.strings.warning))
            setSmallIcon(R.drawable.ic_warning_white_24dp)
            setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(MR.strings.notification_size_warning)))
            setContentIntent(NotificationHandler.openUrl(context, HELP_WARNING_URL))
            setTimeoutAfter(30000)
        }
            .build()

        context.notificationManager.notify(
            Notifications.ID_LIBRARY_SIZE_WARNING,
            notification,
        )
    }

    /**
     * Cancels the progress notification.
     */
    @Synchronized
    fun cancelProgressNotification() {
        lastProgressUpdate = 0L
        context.notificationManager.cancel(Notifications.ID_LIBRARY_PROGRESS)
    }

    /**
     * Returns an intent to open the main activity.
     */
    private fun getNotificationIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).setPackage(context.packageName).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            action = MainActivity.SHORTCUT_RECENTLY_UPDATED
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val MAX_CHAPTERS = 5

        // The system allows 25 for the whole app in its latest versions
        @VisibleForTesting
        const val MAX_TITLES = 15
        private const val COVER_TIMEOUT_MS = 500L
        private const val TITLE_MAX_LEN = 45
        private const val ICON_SIZE = 192
        private const val PROGRESS_UPDATE_INTERVAL_MS = 1000L
        val HELP_SKIPPED_URL get() = helpUrl("skipped")
        val HELP_WARNING_URL get() = helpUrl("bulk")
    }
}
