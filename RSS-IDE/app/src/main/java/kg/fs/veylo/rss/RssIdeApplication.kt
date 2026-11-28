package kg.fs.veylo.rss

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RssIdeApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationManager.ensureChannelsCreated()

        appScope.launch {
            container.authRepository.ensureGuestAccountExists()
            val settings = container.settingsDataStore.settingsFlow.first()
            container.syncScheduler.applySchedule(settings.syncInterval)
        }
    }

    override fun newImageLoader(): ImageLoader = container.imageLoader
}
