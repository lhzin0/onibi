package eu.kanade.tachiyomi.data.download

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.extension.ExtensionUpdateJob
import eu.kanade.tachiyomi.util.system.isConnectedToWifi
import eu.kanade.tachiyomi.util.system.isOnline
import eu.kanade.tachiyomi.util.system.logBackgroundJob
import eu.kanade.tachiyomi.util.system.tryToSetForeground
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.i18n.MR
import yokai.util.lang.getString
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * This worker is used to manage the downloader. The system can decide to stop the worker, in
 * which case the downloader is also stopped. It's also stopped while there's no network available.
 */
class DownloadJob(val context: Context, workerParams: WorkerParameters) : CoroutineWorker(context, workerParams) {

    private val downloadManager: DownloadManager = Injekt.get()
    private val preferences: PreferencesHelper = Injekt.get()

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val firstDL = downloadManager.queueState.value.firstOrNull()
        val notification = DownloadNotifier(context).setPlaceholder(firstDL).build()
        val id = Notifications.ID_DOWNLOAD_CHAPTER
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    override suspend fun doWork(): Result = logBackgroundJob("Download job") { runDownloads() }

    private suspend fun runDownloads(): Result {
        val runExtJobAfter = inputData.getBoolean(START_EXT_JOB_AFTER, false)

        // Keep the worker running when needed
        return try {
            tryToSetForeground()
            downloadManager.awaitQueue()
            val problem = networkProblem()
            if (problem == null) downloadManager.startDownloads() else stopDownloads(problem)
            var checks = 0
            while (!isStopped && downloadManager.isRunning) {
                delay(100)
                // It has to be asked to the system, unlike the rest
                if (++checks % CHECKS_PER_SECOND != 0 || !downloadManager.isRunning) continue
                val newProblem = networkProblem() ?: continue
                if (!waitForNetwork()) stopDownloads(newProblem)
            }
            Result.success()
        } catch (_: CancellationException) {
            Result.success()
        } finally {
            if (runExtJobAfter) {
                ExtensionUpdateJob.runJobAgain(applicationContext, NetworkType.CONNECTED)
            }
        }
    }

    private fun networkProblem(): StringResource? = when {
        !applicationContext.isOnline() -> MR.strings.no_network_connection
        preferences.downloadOnlyOverWifi().get() && !applicationContext.isConnectedToWifi() -> MR.strings.no_wifi_connection
        else -> null
    }

    private fun stopDownloads(problem: StringResource) =
        downloadManager.stopDownloads(applicationContext.getString(problem))

    /** Going from one network to another takes a moment, which isn't worth leaving the whole queue for the user to resume */
    private suspend fun waitForNetwork(): Boolean {
        downloadManager.holdDownloads()
        val isBack = withTimeoutOrNull(LONGEST_WITHOUT_NETWORK) {
            while (networkProblem() != null) delay(1.seconds)
            true
        } ?: false
        if (isBack) downloadManager.startDownloads()
        return isBack
    }

    companion object {
        private const val TAG = "Downloader"
        private const val START_EXT_JOB_AFTER = "StartExtJobAfter"
        private const val CHECKS_PER_SECOND = 10
        private val LONGEST_WITHOUT_NETWORK = 3.minutes

        fun start(context: Context, alsoStartExtJob: Boolean = false) {
            val request = OneTimeWorkRequestBuilder<DownloadJob>()
                .addTag(TAG)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST).apply {
                    if (alsoStartExtJob) {
                        setInputData(workDataOf(START_EXT_JOB_AFTER to true))
                    }
                }
                .build()
            context.workManager.enqueueUniqueWork(TAG, ExistingWorkPolicy.REPLACE, request)
        }

        fun stop(context: Context) {
            context.workManager.cancelUniqueWork(TAG)
        }

        fun isRunning(context: Context): Boolean {
            return context.workManager
                .getWorkInfosForUniqueWork(TAG)
                .get()
                .let { list -> list.count { it.state == WorkInfo.State.RUNNING } == 1 }
        }

        fun isRunningFlow(context: Context): Flow<Boolean> {
            return context.workManager
                .getWorkInfosForUniqueWorkFlow(TAG)
                .map { list -> list.count { it.state == WorkInfo.State.RUNNING } == 1 }
        }
    }
}
