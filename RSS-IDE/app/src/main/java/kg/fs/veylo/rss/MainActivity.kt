package kg.fs.veylo.rss

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kg.fs.veylo.rss.core.utils.LocaleHelper
import kg.fs.veylo.rss.domain.AppLanguage
import kg.fs.veylo.rss.navigation.RssIdeRoot
import kg.fs.veylo.rss.notifications.RssNotificationManager
import kg.fs.veylo.rss.ui.MainViewModel
import kg.fs.veylo.rss.ui.theme.RssIdeTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private var pendingPublicationId by mutableStateOf<String?>(null)
    private var pendingOpenNotifications by mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        val persisted = LocaleHelper.getPersistedLanguageSync(newBase)
        super.attachBaseContext(LocaleHelper.wrapContextWithLocale(newBase, persisted))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        processIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            val (localizedContext, localizedConfig) = remember(settings.appLanguage) {
                buildLocalizedContextAndConfig(settings.appLanguage)
            }

            LaunchedEffect(settings.appLanguage) {
                Locale.setDefault(settings.appLanguage.toJavaLocale())
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshNotificationSystemState()
                        viewModel.checkForUpdatesIfCacheExpired()
                        viewModel.retryPendingUpdateInstallIfPermitted(this@MainActivity)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { viewModel.refreshNotificationSystemState() }
            )

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig
            ) {
                RssIdeTheme(settings = settings) {
                    RssIdeRoot(
                        viewModel = viewModel,
                        pendingPublicationId = pendingPublicationId,
                        pendingOpenNotifications = pendingOpenNotifications,
                        onConsumeDeepLink = {
                            pendingPublicationId = null
                            pendingOpenNotifications = false
                        },
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
            }
        }
    }

    private fun buildLocalizedContextAndConfig(language: AppLanguage): Pair<Context, Configuration> {
        val configCtx = LocaleHelper.wrapContextWithLocale(this, language)
        val wrapper = object : ContextWrapper(this) {
            override fun getResources(): Resources = configCtx.resources
            override fun getAssets(): AssetManager = configCtx.assets
        }
        return wrapper to configCtx.resources.configuration
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processIncomingIntent(intent)
    }

    private fun processIncomingIntent(intent: Intent?) {
        if (intent == null) return

        // Handle OAuth App Link callback (https://veylo.fs.kg/oauth/callback)
        val data = intent.data
        if (intent.action == Intent.ACTION_VIEW && data != null) {
            intent.data = null
            viewModel.handleOAuthCallbackUri(data)
            return
        }

        // Handle native notification click arguments safely
        val pubId = intent.getStringExtra(RssNotificationManager.EXTRA_PUBLICATION_ID)
        if (!pubId.isNullOrBlank()) {
            intent.removeExtra(RssNotificationManager.EXTRA_PUBLICATION_ID)
            pendingPublicationId = pubId
        } else if (intent.getBooleanExtra(RssNotificationManager.EXTRA_OPEN_NOTIFICATIONS, false)) {
            intent.removeExtra(RssNotificationManager.EXTRA_OPEN_NOTIFICATIONS)
            pendingOpenNotifications = true
        }
    }
}
