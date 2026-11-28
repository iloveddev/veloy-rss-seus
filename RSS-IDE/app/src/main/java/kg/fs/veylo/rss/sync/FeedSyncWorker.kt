package kg.fs.veylo.rss.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kg.fs.veylo.rss.RssIdeApplication
import kg.fs.veylo.rss.core.utils.AppError

class FeedSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? RssIdeApplication ?: return Result.failure()
        val summary = app.container.feedRepository.syncAllActiveSubscriptions(allowNotifications = true)

        return when (summary.lastError) {
            null -> Result.success()
            is AppError.RateLimited,
            is AppError.Timeout,
            is AppError.ServerError,
            AppError.NoInternet,
            AppError.DnsFailure -> {
                if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
            }
            else -> Result.success()
        }
    }

    companion object {
        const val MAX_RETRIES = 3
    }
}
