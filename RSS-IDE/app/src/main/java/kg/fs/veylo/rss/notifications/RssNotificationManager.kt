package kg.fs.veylo.rss.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kg.fs.veylo.rss.MainActivity
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.network.UrlValidator
import kg.fs.veylo.rss.core.utils.LocaleHelper

data class PendingPostNotification(
    val publicationId: String,
    val sourceUsername: String,
    val authorDisplayName: String,
    val title: String,
    val summary: String,
    val canonicalUrl: String
)

data class NotificationDispatchResult(
    val attempted: Int,
    val delivered: Int,
    val blockedReason: String? = null
)

class RssNotificationManager(private val context: Context) {

    private fun localizedContext(): Context = LocaleHelper.localizedApplicationContext(context)

    fun ensureChannelsCreated() {
        val locCtx = localizedContext()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val postsChannel = NotificationChannel(
            CHANNEL_NEW_PUBLICATIONS,
            locCtx.getString(R.string.notifications_channel_posts_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = locCtx.getString(R.string.notifications_channel_posts_desc)
            enableLights(true)
            enableVibration(true)
        }

        val syncChannel = NotificationChannel(
            CHANNEL_SYNC_ALERTS,
            locCtx.getString(R.string.notifications_channel_sync_name),
            NotificationManager.IMPORTANCE_NONE
        ).apply {
            description = locCtx.getString(R.string.notifications_channel_sync_desc)
        }

        manager.createNotificationChannels(listOf(postsChannel, syncChannel))
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun areAppNotificationsEnabled(): Boolean {
        return runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(false)
    }

    fun isPostsChannelEnabled(): Boolean {
        ensureChannelsCreated()
        return runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = manager.getNotificationChannel(CHANNEL_NEW_PUBLICATIONS)
            ch != null && ch.importance != NotificationManager.IMPORTANCE_NONE
        }.getOrDefault(false)
    }

    fun checkDeliveryReadinessError(): String? {
        if (!hasNotificationPermission()) return BLOCK_PERMISSION_DENIED
        if (!areAppNotificationsEnabled()) return BLOCK_APP_DISABLED
        if (!isPostsChannelEnabled()) return BLOCK_CHANNEL_MUTED
        return null
    }

    @SuppressLint("MissingPermission")
    fun notifyNewPublications(
        items: List<PendingPostNotification>,
        includePreviews: Boolean,
        enableGrouping: Boolean
    ): NotificationDispatchResult {
        if (items.isEmpty()) return NotificationDispatchResult(0, 0, null)

        val readinessError = checkDeliveryReadinessError()
        if (readinessError != null) {
            return NotificationDispatchResult(
                attempted = items.size,
                delivered = 0,
                blockedReason = readinessError
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return NotificationDispatchResult(items.size, 0, BLOCK_PERMISSION_DENIED)
        }

        val locCtx = localizedContext()
        val manager = NotificationManagerCompat.from(context)
        val shouldGroup = enableGrouping && items.size > 1
        var deliveredCount = 0

        items.take(MAX_INDIVIDUAL_NOTIFICATIONS).forEach { post ->
            val notifId = stablePublicationNotificationId(post.publicationId)
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_PUBLICATION_ID, post.publicationId)
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                notifId,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val authorLabel = post.authorDisplayName.takeIf { it.isNotBlank() } ?: "@${post.sourceUsername}"
            val titleLine = locCtx.getString(
                R.string.notifications_new_post_title,
                authorLabel
            )
            val bodyText = if (includePreviews && post.summary.isNotBlank()) {
                "${post.title}\n${post.summary}"
            } else {
                post.title
            }

            val builder = NotificationCompat.Builder(context, CHANNEL_NEW_PUBLICATIONS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(titleLine)
                .setContentText(post.title)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
                .setContentIntent(openAppPending)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setVisibility(
                    if (includePreviews) NotificationCompat.VISIBILITY_PUBLIC else NotificationCompat.VISIBILITY_PRIVATE
                )
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .apply {
                    if (shouldGroup) {
                        setGroup(GROUP_KEY_PUBLICATIONS)
                    }
                    if (UrlValidator.isSafeExternalHttpUrl(post.canonicalUrl)) {
                        val openExternalIntent = Intent(Intent.ACTION_VIEW, Uri.parse(post.canonicalUrl))
                        val openExternalPending = PendingIntent.getActivity(
                            context,
                            ((post.canonicalUrl + "_ext").hashCode() and 0x7FFFFFFF).coerceAtLeast(20000),
                            openExternalIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        addAction(
                            0,
                            locCtx.getString(R.string.action_open_original),
                            openExternalPending
                        )
                    }
                }

            val posted = runCatching {
                manager.notify(notifId, builder.build())
                true
            }.getOrDefault(false)
            if (posted) deliveredCount++
        }

        if (shouldGroup && deliveredCount > 0) {
            val inboxStyle = NotificationCompat.InboxStyle()
            items.take(5).forEach { post ->
                inboxStyle.addLine("@${post.sourceUsername}: ${post.title}")
            }
            val summaryIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
            }
            val summaryPending = PendingIntent.getActivity(
                context,
                SUMMARY_NOTIFICATION_ID,
                summaryIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val summaryNotification = NotificationCompat.Builder(context, CHANNEL_NEW_PUBLICATIONS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(
                    locCtx.getString(R.string.notifications_group_summary_title, items.size)
                )
                .setContentText(items.first().title)
                .setStyle(inboxStyle)
                .setGroup(GROUP_KEY_PUBLICATIONS)
                .setGroupSummary(true)
                .setContentIntent(summaryPending)
                .setAutoCancel(true)
                .build()

            runCatching {
                manager.notify(SUMMARY_NOTIFICATION_ID, summaryNotification)
            }
        }

        return NotificationDispatchResult(
            attempted = items.size,
            delivered = deliveredCount,
            blockedReason = if (deliveredCount == 0) BLOCK_DISPATCH_FAILED else null
        )
    }

    /**
     * Dispatches an unmistakable local diagnostic test notification without polluting
     * notification_history or simulating S.EUS publications.
     * Returns null when delivered cleanly, or a non-sensitive diagnostic block code.
     */
    @SuppressLint("MissingPermission")
    fun sendTestNotification(): String? {
        val readinessError = checkDeliveryReadinessError()
        if (readinessError != null) return readinessError

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return BLOCK_PERMISSION_DENIED
        }

        val locCtx = localizedContext()
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            TEST_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_NEW_PUBLICATIONS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(locCtx.getString(R.string.notifications_test_title))
            .setContentText(locCtx.getString(R.string.notifications_test_body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(locCtx.getString(R.string.notifications_test_body)))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
            null
        }.getOrElse { BLOCK_DISPATCH_FAILED }
    }

    private fun stablePublicationNotificationId(publicationId: String): Int {
        val positive = (publicationId.hashCode() and 0x7FFFFFFF)
        return when (positive) {
            0, SUMMARY_NOTIFICATION_ID, TEST_NOTIFICATION_ID -> positive + 10_000
            else -> positive
        }
    }

    companion object {
        const val CHANNEL_NEW_PUBLICATIONS = "new_publications"
        const val CHANNEL_SYNC_ALERTS = "sync_alerts"
        const val GROUP_KEY_PUBLICATIONS = "kg.fs.veylo.rss.NEW_PUBLICATIONS"
        const val SUMMARY_NOTIFICATION_ID = 9001
        const val TEST_NOTIFICATION_ID = 9002
        const val MAX_INDIVIDUAL_NOTIFICATIONS = 6
        const val EXTRA_PUBLICATION_ID = "extra_publication_id"
        const val EXTRA_OPEN_NOTIFICATIONS = "extra_open_notifications"

        const val BLOCK_PERMISSION_DENIED = "PERMISSION_DENIED"
        const val BLOCK_APP_DISABLED = "APP_DISABLED"
        const val BLOCK_CHANNEL_MUTED = "CHANNEL_MUTED"
        const val BLOCK_DISPATCH_FAILED = "DISPATCH_FAILED"
    }
}
