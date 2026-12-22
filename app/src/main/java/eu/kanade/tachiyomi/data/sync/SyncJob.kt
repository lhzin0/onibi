package eu.kanade.tachiyomi.data.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import co.touchlab.kermit.Logger
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.data.backup.create.BackupCreatorJob
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreJob
import eu.kanade.tachiyomi.util.system.logBackgroundJob
import eu.kanade.tachiyomi.util.system.withIOContext
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.domain.backup.SyncPreferences
import yokai.domain.history.HistoryRepository
import yokai.i18n.MR
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

enum class SyncError(val message: StringResource) {
    NoAccess(MR.strings.sync_error_no_access),
    NotASyncFile(MR.strings.sync_error_not_a_sync_file),
    Busy(MR.strings.sync_error_busy),
    Unknown(MR.strings.sync_error_unknown),
}

class SyncJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = logBackgroundJob("Library sync") {
        // Both go through the whole library as well
        if (BackupRestoreJob.isRunning(context) || BackupCreatorJob.isManualJobRunning(context)) return Result.retry()
        mutex.withLock { withIOContext { sync() } }
    }

    private suspend fun sync(): Result {
        val preferences = Injekt.get<SyncPreferences>()
        val uri = preferences.file().get().ifEmpty { return Result.success() }.toUri()
        val error = try {
            SyncSession(DocumentFile(context, uri), DeviceLibrary(context), directory(context)).sync()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(e) { "Unable to sync the library" }
            when (e) {
                is NotASyncFileException -> SyncError.NotASyncFile
                is SyncFileBusyException -> SyncError.Busy
                is SecurityException, is IOException -> SyncError.NoAccess
                else -> SyncError.Unknown
            }
        }
        // It may have been turned off meanwhile
        if (preferences.file().get() != uri.toString()) return Result.success()
        preferences.lastError().set(error?.name.orEmpty())
        if (error != null) return Result.failure()
        preferences.lastSync().set(System.currentTimeMillis())
        return Result.success()
    }

    private class DocumentFile(private val context: Context, private val uri: Uri) : SyncFile {
        override fun read(): ByteArray =
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("Couldn't open the file")

        override fun write(bytes: ByteArray) {
            // The mode also cuts what's left of a longer file
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: throw IOException("Couldn't open the file")
        }
    }

    companion object {
        private const val TAG = "LibrarySync"
        private const val TAG_NOW = "$TAG:now"
        private const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        private const val OPENING_INTERVAL = 10 * 60 * 1000L

        const val FILE_NAME = "rokku_sync.tachibk"

        private val mutex = Mutex()

        /** Never part of the system's own backups: the library it's about might not come along */
        private fun directory(context: Context) = File(context.noBackupFilesDir, "sync")

        /** @throws SecurityException if the file can't be used from now on */
        suspend fun turnOn(context: Context, uri: Uri) {
            context.contentResolver.takePersistableUriPermission(uri, ACCESS)
            forget(context)
            val preferences = Injekt.get<SyncPreferences>()
            preferences.lastSync().set(0L)
            preferences.lastError().set("")
            preferences.file().set(uri.toString())
            setupTask(context)
            startNow(context)
        }

        /** Leaves the file as it is, for the other devices */
        suspend fun turnOff(context: Context) {
            val preferences = Injekt.get<SyncPreferences>()
            val uri = preferences.file().get()
            preferences.file().set("")
            setupTask(context)
            context.workManager.cancelUniqueWork(TAG_NOW)
            try {
                context.contentResolver.releasePersistableUriPermission(uri.toUri(), ACCESS)
            } catch (e: SecurityException) {
                Logger.w(e) { "The sync file was already out of reach" }
            }
            forget(context)
        }

        /** What's known about one file says nothing about another */
        private suspend fun forget(context: Context) = mutex.withLock {
            withIOContext { directory(context).deleteRecursively() }
        }

        fun setupTask(context: Context, newInterval: Int? = null) {
            val preferences = Injekt.get<SyncPreferences>()
            val interval = newInterval ?: preferences.interval().get()
            if (interval <= 0 || preferences.file().get().isEmpty()) {
                context.workManager.cancelUniqueWork(TAG)
                return
            }
            val request = PeriodicWorkRequestBuilder<SyncJob>(interval.toLong(), TimeUnit.HOURS)
                .setInitialDelay(interval.toLong(), TimeUnit.HOURS)
                .setConstraints(Constraints(requiresBatteryNotLow = true))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                .addTag(TAG)
                .build()
            context.workManager.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        fun startNow(context: Context, delaySeconds: Long = 0L) {
            val request = OneTimeWorkRequestBuilder<SyncJob>()
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .addTag(TAG_NOW)
                .build()
            context.workManager.enqueueUniqueWork(TAG_NOW, ExistingWorkPolicy.REPLACE, request)
        }

        /** As the app is opened, to get what was read elsewhere, and as it's left, to pass on what was read here */
        suspend fun onAppVisibilityChanged(context: Context, isVisible: Boolean) {
            val preferences = Injekt.get<SyncPreferences>()
            if (preferences.file().get().isEmpty() || !preferences.whenOpening().get()) return
            val lastSync = preferences.lastSync().get()
            if (isVisible) {
                if (System.currentTimeMillis() - lastSync < OPENING_INTERVAL) return
            } else if (Injekt.get<HistoryRepository>().getReadTimes(from = lastSync).isEmpty()) {
                return
            }
            // Lets the app open, or save what was being read, first
            startNow(context, delaySeconds = if (isVisible) 3L else 5L)
        }

        fun isRunningFlow(context: Context): Flow<Boolean> {
            val workManager = WorkManager.getInstance(context)
            return combine(
                workManager.getWorkInfosByTagFlow(TAG),
                workManager.getWorkInfosByTagFlow(TAG_NOW),
            ) { periodic, now -> (periodic + now).any { it.state == WorkInfo.State.RUNNING } }
        }
    }
}
