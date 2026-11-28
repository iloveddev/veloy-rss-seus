package kg.fs.veylo.rss.core.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.browser.customtabs.CustomTabsIntent
import kg.fs.veylo.rss.core.network.UrlValidator

object BrowserHelper {

    fun openUrl(context: Context, rawUrl: String): Boolean {
        if (!UrlValidator.isSafeExternalHttpUrl(rawUrl)) return false
        val uri = Uri.parse(rawUrl)
        return runCatching {
            val customTabs = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setShareState(CustomTabsIntent.SHARE_STATE_ON)
                .build()
            customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            customTabs.launchUrl(context, uri)
            true
        }.getOrElse {
            try {
                val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }

    fun openOAuthAuthorization(context: Context, authUri: Uri): Boolean {
        if (!authUri.scheme.equals("https", ignoreCase = true)) return false
        return runCatching {
            val customTabs = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
                .build()
            customTabs.launchUrl(context, authUri)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, authUri))
                true
            }.getOrDefault(false)
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
