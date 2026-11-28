package kg.fs.veylo.rss

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kg.fs.veylo.rss.navigation.RssIdeRoot
import kg.fs.veylo.rss.notifications.RssNotificationManager
import kg.fs.veylo.rss.ui.MainViewModel
import kg.fs.veylo.rss.ui.theme.RssIdeTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private var pendingPublicationId by mutableStateOf<String?>(null)
    private var pendingOpenNotifications by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        processIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { /* Operating normally regardless of grant/deny */ }
            )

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
