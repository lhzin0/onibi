package eu.kanade.tachiyomi.data.track

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import co.touchlab.kermit.Logger
import eu.kanade.tachiyomi.core.preference.getAndSet
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.util.chapter.sendChapterRead
import eu.kanade.tachiyomi.util.chapter.trackUpdateMutex
import eu.kanade.tachiyomi.util.system.withIOContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.withLock
import uy.kohesive.injekt.injectLazy
import yokai.domain.track.interactor.GetTrack
import yokai.domain.track.interactor.InsertTrack
import java.util.concurrent.TimeUnit

class DelayedTrackingUpdateJob(context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val getTrack: GetTrack by injectLazy()
    private val insertTrack: InsertTrack by injectLazy()

    private val preferences: PreferencesHelper by injectLazy()
    private val trackManager: TrackManager by injectLazy()

    override suspend fun doWork(): Result = withIOContext {
        var hasFailed = false
        preferences.trackingsToAddOnline().get().forEach { entry ->
            // Entries are only added and sent with it, so none is lost in between
            trackUpdateMutex.withLock {
                if (send(entry)) {
                    preferences.trackingsToAddOnline().getAndSet { it - entry }
                } else {
                    hasFailed = true
                }
            }
        }
        // What is left after the last try goes with the next chapter that is read without a connection
        if (hasFailed && runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
    }

    /** @return whether there's nothing left to do with it */
    private suspend fun send(entry: String): Boolean {
        val items = entry.split(":")
        val mangaId = items[0].toLongOrNull() ?: return true
        val serviceId = items.getOrNull(1)?.toLongOrNull() ?: return true
        val chapterRead = items.getOrNull(2)?.toFloatOrNull() ?: return true
        val service = trackManager.getService(serviceId) ?: return true
        val track = getTrack.awaitAllByMangaId(mangaId).find { it.sync_id == serviceId } ?: return true
        return try {
            sendChapterRead(service, track, chapterRead, insertTrack)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(e) { "Unable to update tracker [tracker id $serviceId]" }
            false
        }
    }

    companion object {
        private const val TAG = "DelayedTrackingUpdate"

        /** Each one waits twice as long as the one before it, so the last one is some 40 minutes after the first */
        private const val MAX_RETRIES = 7

        fun setupTask(context: Context) {
            val constraints =
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val request = OneTimeWorkRequestBuilder<DelayedTrackingUpdateJob>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 20, TimeUnit.SECONDS)
                .addTag(TAG)
                .build()

            WorkManager.getInstance(context)
                .enqueueUniqueWork(TAG, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
