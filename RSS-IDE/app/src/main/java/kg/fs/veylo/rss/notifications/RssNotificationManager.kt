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

data class PendingPostNotification(
    val publicationId: String,
    val sourceUsername: String,
    val authorDisplayName: String,
    val title: String,
    val summary: String,
    val canonicalUrl: String
)

class RssNotificationManager(private val context: Context) {

    fun ensureChannelsCreated() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val postsChannel = NotificationChannel(
            CHANNEL_NEW_PUBLICATIONS,
            context.getString(R.string.notifications_channel_posts_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notifications_channel_posts_desc)
        }

        val syncChannel = NotificationChannel(
            CHANNEL_SYNC_ALERTS,
            context.getString(R.string.notifications_channel_sync_name),
            NotificationManager.IMPORTANCE_NONE
        ).apply {
            description = context.getString(R.string.notifications_channel_sync_desc)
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

    @SuppressLint("MissingPermission")
    fun notifyNewPublications(
        items: List<PendingPostNotification>,
        includePreviews: Boolean,
        enableGrouping: Boolean
    ) {
        if (items.isEmpty() || !hasNotificationPermission()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannelsCreated()

        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        val shouldGroup = enableGrouping && items.size > 1

        items.take(MAX_INDIVIDUAL_NOTIFICATIONS).forEach { post ->
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_PUBLICATION_ID, post.publicationId)
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                post.publicationId.hashCode(),
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val titleLine = context.getString(
                R.string.notifications_new_post_title,
                post.sourceUsername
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
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .apply {
                    if (shouldGroup) {
                        setGroup(GROUP_KEY_PUBLICATIONS)
                    }
                    if (UrlValidator.isSafeExternalHttpUrl(post.canonicalUrl)) {
                        val openExternalIntent = Intent(Intent.ACTION_VIEW, Uri.parse(post.canonicalUrl))
                        val openExternalPending = PendingIntent.getActivity(
                            context,
                            (post.canonicalUrl + "_ext").hashCode(),
                            openExternalIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        addAction(
                            0,
                            context.getString(R.string.action_open_original),
                            openExternalPending
                        )
                    }
                }

            runCatching {
                manager.notify(post.publicationId.hashCode(), builder.build())
            }
        }

        if (shouldGroup) {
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
                    context.getString(R.string.notifications_group_summary_title, items.size)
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
    }

    companion object {
        const val CHANNEL_NEW_PUBLICATIONS = "new_publications"
        const val CHANNEL_SYNC_ALERTS = "sync_alerts"
        const val GROUP_KEY_PUBLICATIONS = "kg.fs.veylo.rss.NEW_PUBLICATIONS"
        const val SUMMARY_NOTIFICATION_ID = 9001
        const val MAX_INDIVIDUAL_NOTIFICATIONS = 6
        const val EXTRA_PUBLICATION_ID = "extra_publication_id"
        const val EXTRA_OPEN_NOTIFICATIONS = "extra_open_notifications"
    }
}
