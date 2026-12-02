package app.rehla.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.rehla.R
import app.rehla.data.prefs.PrayerName
import app.rehla.prayer.PrayerCalculator
import app.rehla.prayer.PrayerNotificationScheduler
import app.rehla.ui.prayer.formatTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Next prayer, large, with the rest of today's times. Refreshes itself when each prayer begins. */
class PrayerWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    internal data class Model(
        val city: String?, val next: Pair<PrayerName, Instant>?, val today: List<Pair<PrayerName, Instant>>, val use24h: Boolean,
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = loadModel(context)
        model.next?.let { scheduleRefresh(context, it.second) }
        provideContent { Content(model) }
    }

    internal suspend fun loadModel(context: Context): Model {
        val s = context.widgetDeps().settings().settings.first().prayer
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val next = PrayerCalculator.next(s, now, zone)
        val day = PrayerCalculator.day(s, LocalDate.ofInstant(now, zone), zone)
        return Model(s.location?.name, next, day?.times?.entries?.filter { it.key != PrayerName.Sunrise }?.map { it.key to it.value }.orEmpty(), s.use24h)
    }

    @Composable
    internal fun Content(m: Model) {
        val context = LocalContext.current
        val size = LocalSize.current
        val locale = context.resources.configuration.locales[0]
        Box(GlanceModifier.fillMaxSize().cornerRadius(24.dp).clickable(actionStartActivity(Widgets.openApp(context, "prayer")))) {
            Image(ImageProvider(WidgetArt.background(context, size.width.value, size.height.value, 3)), null, GlanceModifier.fillMaxSize(),
                contentScale = androidx.glance.layout.ContentScale.Crop)
            Column(GlanceModifier.fillMaxSize().padding(16.dp)) {
                if (m.next == null) {
                    Text(context.getString(R.string.widget_set_location), style = TextStyle(color = ColorProvider(Color(WidgetArt.BLUSH)), fontSize = 15.sp))
                    return@Column
                }
                Text(context.getString(R.string.next_prayer).uppercase(), style = TextStyle(color = ColorProvider(Color(WidgetArt.PINK)), fontSize = 11.sp, fontWeight = FontWeight.Medium))
                Text(context.getString(PrayerNotificationScheduler.prayerLabel(m.next.first)),
                    style = TextStyle(color = ColorProvider(Color(WidgetArt.BLUSH)), fontSize = 26.sp, fontWeight = FontWeight.Bold))
                Text(formatTime(m.next.second, m.use24h, locale), style = TextStyle(color = ColorProvider(Color(WidgetArt.MAUVE)), fontSize = 15.sp))
                if (m.city != null) Text(m.city, maxLines = 1, style = TextStyle(color = ColorProvider(Color(WidgetArt.MAUVE)), fontSize = 11.sp))
                // On wider widgets, list the five daily prayers.
                if (size.width >= 250.dp && m.today.isNotEmpty()) {
                    Spacer(GlanceModifier.defaultWeight())
                    Row(GlanceModifier.fillMaxWidth()) {
                        m.today.forEach { (p, t) ->
                            val isNext = p == m.next.first && t == m.next.second
                            Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(context.getString(PrayerNotificationScheduler.prayerLabel(p)), maxLines = 1,
                                    style = TextStyle(color = ColorProvider(Color(if (isNext) WidgetArt.PINK else WidgetArt.MAUVE)), fontSize = 11.sp))
                                Text(formatTime(t, true, locale), style = TextStyle(color = ColorProvider(Color(WidgetArt.BLUSH)), fontSize = 13.sp,
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal))
                            }
                        }
                    }
                }
            }
        }
    }

    /** Re-render shortly after [at] so "next prayer" moves on without the app running. */
    private fun scheduleRefresh(context: Context, at: Instant) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(context, 7, Intent(context, PrayerWidgetReceiver::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.setWindow(AlarmManager.RTC, at.toEpochMilli() + 30_000, 5 * 60_000L, pi)
    }

    companion object { const val ACTION_REFRESH = "app.rehla.widget.PRAYER_REFRESH" }
}

class PrayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = PrayerWidget()
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == PrayerWidget.ACTION_REFRESH) {
            val pending = goAsync()
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                try { Widgets.updatePrayer(context) } finally { pending.finish() }
            }
            return
        }
        super.onReceive(context, intent)
    }
}

