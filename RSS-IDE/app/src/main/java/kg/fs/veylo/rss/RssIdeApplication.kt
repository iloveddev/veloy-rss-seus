package kg.fs.veylo.rss

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

class RssIdeApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationManager.ensureChannelsCreated()

        appScope.launch {
            container.settingsDataStore.initializeDefaultLanguageIfNeeded(Locale.getDefault())
            container.authRepository.ensureGuestAccountExists()
            val settings = container.settingsDataStore.settingsFlow.first()
            val previousInterval = container.settingsDataStore.getLastScheduledInterval()
            val forceUpdate = previousInterval != null && previousInterval != settings.syncInterval
            container.syncScheduler.applySchedule(settings.syncInterval, forceUpdate = forceUpdate)
            container.settingsDataStore.setLastScheduledInterval(settings.syncInterval)
        }
    }

    override fun newImageLoader(): ImageLoader = container.imageLoader
}
