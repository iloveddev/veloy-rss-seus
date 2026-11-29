package kg.fs.veylo.rss.core.utils

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.browser.customtabs.CustomTabsIntent
import kg.fs.veylo.rss.core.network.NetworkConfig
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
            if (context !is Activity) {
                customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            customTabs.launchUrl(context, uri)
            true
        }.getOrElse {
            try {
                val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                    if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
            if (context !is Activity) {
                customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            customTabs.launchUrl(context, authUri)
            true
        }.getOrElse {
            runCatching {
                val fallback = Intent(Intent.ACTION_VIEW, authUri).apply {
                    if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }

    fun isAppLinkEnabledForHost(
        context: Context,
        host: String = NetworkConfig.OAUTH_REDIRECT_HOST
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return runCatching {
            val manager = context.getSystemService(DomainVerificationManager::class.java)
            val state = manager?.getDomainVerificationUserState(context.packageName)
            val hostState = state?.hostToStateMap?.get(host)
            hostState == DomainVerificationUserState.DOMAIN_STATE_VERIFIED ||
                hostState == DomainVerificationUserState.DOMAIN_STATE_SELECTED
        }.getOrDefault(false)
    }

    fun openAppByDefaultSettings(context: Context): Boolean {
        val packageUri = Uri.fromParts("package", context.packageName, null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val openByDefault = Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, packageUri).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(openByDefault) }.isSuccess) {
                return true
            }
        }
        return runCatching {
            val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(appDetails)
            true
        }.getOrDefault(false)
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
