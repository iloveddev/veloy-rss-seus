package kg.fs.veylo.rss.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kg.fs.veylo.rss.domain.SyncInterval
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

class SyncScheduler(private val context: Context) {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    fun applySchedule(interval: SyncInterval) {
        if (interval == SyncInterval.MANUAL_ONLY) {
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<FeedSyncWorker>(
            repeatInterval = interval.minutes.coerceAtLeast(15L),
            repeatIntervalTimeUnit = TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<FeedSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(
            UNIQUE_ONE_TIME_WORK,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun cancelAllSyncWork() {
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
        workManager.cancelUniqueWork(UNIQUE_ONE_TIME_WORK)
    }

    fun observeWorkStatus(): Flow<String> {
        return workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_PERIODIC_WORK).map { infos ->
            val info = infos.firstOrNull()
            when (info?.state) {
                WorkInfo.State.ENQUEUED -> "Scheduled (ENQUEUED)"
                WorkInfo.State.RUNNING -> "Running"
                WorkInfo.State.SUCCEEDED -> "Succeeded"
                WorkInfo.State.BLOCKED -> "Waiting for network"
                WorkInfo.State.CANCELLED -> "Manual only"
                WorkInfo.State.FAILED -> "Failed"
                null -> "Not scheduled"
            }
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK = "rss_ide_periodic_feed_sync"
        const val UNIQUE_ONE_TIME_WORK = "rss_ide_one_time_feed_sync"
    }
}
