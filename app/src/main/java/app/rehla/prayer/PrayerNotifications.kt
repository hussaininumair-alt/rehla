package app.rehla.prayer

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.rehla.MainActivity
import app.rehla.R
import app.rehla.data.prefs.PrayerName
import app.rehla.data.prefs.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * Schedules one alarm at a time: the next prayer the user asked to be notified for.
 * When it fires, [PrayerAlarmReceiver] posts the notification and schedules the following one.
 */
@Singleton
class PrayerNotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    suspend fun reschedule() {
        val s = settings.current().prayer
        val pi = pendingIntent(null, 0L)
        alarms.cancel(pi)
        if (s.notify.isEmpty() || s.location == null) return
        val zone = ZoneId.systemDefault()
        var from = Instant.now()
        // Find the next prayer that has notifications enabled (look at most 2 days ahead).
        repeat(12) {
            val (prayer, at) = PrayerCalculator.next(s, from, zone) ?: return
            if (prayer in s.notify) {
                val intent = pendingIntent(prayer, at.toEpochMilli())
                if (canScheduleExact()) {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), intent)
                } else {
                    // Without exact-alarm access the system may deliver this a few minutes late.
                    alarms.setWindow(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), 60_000, intent)
                }
                return
            }
            from = at.plusSeconds(1)
        }
    }

    private fun pendingIntent(prayer: PrayerName?, at: Long): PendingIntent {
        val i = Intent(context, PrayerAlarmReceiver::class.java).setAction(ACTION_PRAYER)
        if (prayer != null) i.putExtra(EXTRA_PRAYER, prayer.name).putExtra(EXTRA_AT, at)
        return PendingIntent.getBroadcast(context, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun show(prayer: PrayerName) {
        if (!canPostNotifications()) return
        val name = context.getString(prayerLabel(prayer))
        val open = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_DESTINATION, "prayer"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_PRAYER)
            .setSmallIcon(R.drawable.ic_stat_rehla)
            .setColor(0xFF4A1D3F.toInt())
            .setContentTitle(context.getString(R.string.notif_prayer_title, name))
            .setContentText(settingsLocationName())
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_PRAYER + prayer.ordinal, n) }
    }

    private var lastLocationName: String = ""
    private fun settingsLocationName() = lastLocationName
    suspend fun refreshLocationName() { lastLocationName = settings.current().prayer.location?.name.orEmpty() }

    companion object {
        const val CHANNEL_PRAYER = "prayer_times"
        const val ACTION_PRAYER = "app.rehla.PRAYER_ALARM"
        const val EXTRA_PRAYER = "prayer"
        const val EXTRA_AT = "at"
        const val NOTIF_PRAYER = 2000

        fun createChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_PRAYER, context.getString(R.string.channel_prayer), NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = context.getString(R.string.channel_prayer_desc) }
            )
        }

        fun prayerLabel(p: PrayerName) = when (p) {
            PrayerName.Fajr -> R.string.prayer_fajr
            PrayerName.Sunrise -> R.string.prayer_sunrise
            PrayerName.Dhuhr -> R.string.prayer_dhuhr
            PrayerName.Asr -> R.string.prayer_asr
            PrayerName.Maghrib -> R.string.prayer_maghrib
            PrayerName.Isha -> R.string.prayer_isha
        }
    }
}

@AndroidEntryPoint
class PrayerAlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: PrayerNotificationScheduler
    @Inject @Named("app") lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    PrayerNotificationScheduler.ACTION_PRAYER -> {
                        val prayer = intent.getStringExtra(PrayerNotificationScheduler.EXTRA_PRAYER)
                            ?.let { n -> PrayerName.entries.firstOrNull { it.name == n } }
                        val at = intent.getLongExtra(PrayerNotificationScheduler.EXTRA_AT, 0L)
                        // Skip stale alarms (e.g. delivered long after the device was off).
                        if (prayer != null && System.currentTimeMillis() - at < 30 * 60_000L) {
                            scheduler.refreshLocationName()
                            scheduler.show(prayer)
                        }
                    }
                }
                scheduler.reschedule()
            } finally {
                pending.finish()
            }
        }
    }
}
