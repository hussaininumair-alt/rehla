package app.rehla.widget

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import app.rehla.MainActivity
import app.rehla.data.prefs.SettingsRepository
import app.rehla.data.repo.CatalogRepository
import app.rehla.data.repo.SurahRepository
import app.rehla.quran.QuranRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun settings(): SettingsRepository
    fun quran(): QuranRepository
    fun surahs(): SurahRepository
    fun catalog(): CatalogRepository
}

fun Context.widgetDeps(): WidgetEntryPoint = EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

/** What the now-playing widget shows. Written by the playback service, read by the widget. */
data class NowPlayingSnapshot(
    val surahId: Int, val title: String, val arabic: String, val reciter: String, val playing: Boolean,
)

object NowPlayingStore {
    private const val PREFS = "widget_now_playing"
    fun write(context: Context, s: NowPlayingSnapshot?) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (s == null) p.clear() else p.putInt("surah", s.surahId).putString("title", s.title).putString("arabic", s.arabic)
            .putString("reciter", s.reciter).putBoolean("playing", s.playing)
        p.apply()
    }
    fun read(context: Context): NowPlayingSnapshot? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = p.getInt("surah", 0).takeIf { it > 0 } ?: return null
        return NowPlayingSnapshot(id, p.getString("title", "").orEmpty(), p.getString("arabic", "").orEmpty(),
            p.getString("reciter", "").orEmpty(), p.getBoolean("playing", false))
    }
}

object Widgets {
    suspend fun updateNowPlaying(context: Context) = runCatching { NowPlayingWidget().updateAll(context) }
    suspend fun updatePrayer(context: Context) = runCatching { PrayerWidget().updateAll(context) }
    suspend fun updateVerse(context: Context) = runCatching { VerseWidget().updateAll(context) }
    suspend fun updateAll(context: Context) { updateNowPlaying(context); updatePrayer(context); updateVerse(context) }

    fun openApp(context: Context, destination: String? = null): Intent =
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply { if (destination != null) putExtra(MainActivity.EXTRA_DESTINATION, destination) }
}
