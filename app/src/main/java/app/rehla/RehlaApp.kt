package app.rehla

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.rehla.prayer.PrayerNotificationScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Named

@HiltAndroidApp
class RehlaApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var prayerScheduler: PrayerNotificationScheduler
    @Inject @Named("app") lateinit var appScope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        PrayerNotificationScheduler.createChannel(this)
        // Alarms do not survive app updates or force-stops; re-arm on every start.
        appScope.launch { runCatching { prayerScheduler.reschedule() } }
        appScope.launch { app.rehla.widget.Widgets.updateAll(this@RehlaApp) }
    }
}
