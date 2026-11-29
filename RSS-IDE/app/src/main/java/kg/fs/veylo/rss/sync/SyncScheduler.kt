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

enum class WorkStateCode {
    SCHEDULED,
    RUNNING,
    SUCCEEDED,
    WAITING_NETWORK,
    MANUAL_ONLY,
    FAILED,
    NOT_SCHEDULED
}

class SyncScheduler(private val context: Context) {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    fun applySchedule(interval: SyncInterval, forceUpdate: Boolean = false) {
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

        val policy = if (forceUpdate) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK,
            policy,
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
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelAllSyncWork() {
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
        workManager.cancelUniqueWork(UNIQUE_ONE_TIME_WORK)
    }

    fun observeWorkStateCode(): Flow<WorkStateCode> {
        return workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_PERIODIC_WORK).map { infos ->
            val info = infos.firstOrNull()
            when (info?.state) {
                WorkInfo.State.ENQUEUED -> WorkStateCode.SCHEDULED
                WorkInfo.State.RUNNING -> WorkStateCode.RUNNING
                WorkInfo.State.SUCCEEDED -> WorkStateCode.SUCCEEDED
                WorkInfo.State.BLOCKED -> WorkStateCode.WAITING_NETWORK
                WorkInfo.State.CANCELLED -> WorkStateCode.MANUAL_ONLY
                WorkInfo.State.FAILED -> WorkStateCode.FAILED
                null -> WorkStateCode.NOT_SCHEDULED
            }
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK = "rss_ide_periodic_feed_sync"
        const val UNIQUE_ONE_TIME_WORK = "rss_ide_one_time_feed_sync"
    }
}
