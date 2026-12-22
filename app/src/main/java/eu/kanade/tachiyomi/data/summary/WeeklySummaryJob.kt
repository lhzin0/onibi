package eu.kanade.tachiyomi.data.summary

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import co.touchlab.kermit.Logger
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.ui.more.stats.StatsHelper.getReadDuration
import eu.kanade.tachiyomi.util.system.localeContext
import eu.kanade.tachiyomi.util.system.notification
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.domain.history.interactor.GetWeeklySummary
import yokai.domain.manga.interactor.GetManga
import yokai.i18n.MR
import yokai.util.lang.getString
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Tells what was read during the week that just ended, on the morning after it */
class WeeklySummaryJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val preferences = Injekt.get<PreferencesHelper>()
        if (!preferences.weeklySummaryNotification().get()) return Result.success()
        try {
            val summary = Injekt.get<GetWeeklySummary>().await(weeksAgo = 1)
            // Nobody needs to be reminded that they didn't read
            if (summary.chapters > 0) {
                val topTitle = summary.topMangaId
                    ?.takeUnless { preferences.hideNotificationContent().get() }
                    ?.let { Injekt.get<GetManga>().awaitById(it) }
                    ?.title
                notify(summary.chapters, summary.readDuration, topTitle)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(e) { "Failed to sum up the week" }
        }
        // Goes after this one, which has to succeed for it to run
        schedule(context, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    @SuppressLint("MissingPermission")
    private fun notify(chapters: Int, readDuration: Long, topTitle: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val localeContext = context.localeContext
        val counts = listOf(
            localeContext.getString(MR.plurals.chapters_plural, chapters, chapters.toString()),
            readDuration.getReadDuration(""),
        ).filter { it.isNotEmpty() }.joinToString(" • ")
        val text = listOfNotNull(counts, topTitle?.let { localeContext.getString(MR.strings.most_read_series_, it) })
            .joinToString("\n")
        NotificationManagerCompat.from(context).notify(
            Notifications.ID_WEEKLY_SUMMARY,
            context.notification(Notifications.CHANNEL_WEEKLY_SUMMARY) {
                setContentTitle(localeContext.getString(MR.strings.weekly_summary))
                setContentText(counts)
                setStyle(NotificationCompat.BigTextStyle().bigText(text))
                setSmallIcon(R.drawable.ic_tachij2k_notification)
                color = ContextCompat.getColor(context, R.color.secondaryTachiyomi)
                setContentIntent(NotificationReceiver.openWeeklySummaryPendingActivity(context))
                setAutoCancel(true)
            },
        )
    }

    companion object {
        private const val TAG = "WeeklySummary"
        private val TIME = LocalTime.of(10, 0)

        /** Keeps the one already scheduled, if any */
        fun setupTask(context: Context) {
            if (Injekt.get<PreferencesHelper>().weeklySummaryNotification().get()) {
                schedule(context, ExistingWorkPolicy.KEEP)
            } else {
                context.workManager.cancelUniqueWork(TAG)
            }
        }

        private fun schedule(context: Context, policy: ExistingWorkPolicy) {
            val request = OneTimeWorkRequestBuilder<WeeklySummaryJob>()
                .setInitialDelay(delayFrom(ZonedDateTime.now()).toMillis(), TimeUnit.MILLISECONDS)
                .addTag(TAG)
                .build()
            context.workManager.enqueueUniqueWork(TAG, policy, request)
        }

        /** Until the first morning of the next week, or of this one if it's still to come */
        fun delayFrom(now: ZonedDateTime): Duration {
            val thisWeek = GetWeeklySummary.startOfWeek(now.toLocalDate()).atTime(TIME).atZone(now.zone)
            val next = if (thisWeek.isAfter(now)) thisWeek else thisWeek.plusWeeks(1)
            return Duration.between(now, next)
        }
    }
}
