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
import app.rehla.quran.QuranRepository
import app.rehla.quran.TranslationLanguage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * A verse each day from a short, editorially chosen list of self-contained verses.
 * Arabic and translation come from the app's bundled editions; nothing is retyped.
 */
class VerseWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    data class Model(val surah: Int, val verse: Int, val surahName: String, val arabic: String,
                     val translation: String?, val urdu: Boolean)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = load(context)
        scheduleMidnight(context)
        provideContent { Content(model) }
    }

    @Composable
    internal fun Content(m: Model) {
        val context = LocalContext.current
        val size = LocalSize.current
        val inner = size.width.value - 32f
        Box(GlanceModifier.fillMaxSize().cornerRadius(24.dp)
            .clickable(actionStartActivity(Widgets.openApp(context, "reader:${m.surah}:${m.verse}")))) {
            Image(ImageProvider(WidgetArt.background(context, size.width.value, size.height.value, m.surah)), null, GlanceModifier.fillMaxSize(),
                contentScale = androidx.glance.layout.ContentScale.Crop)
            Column(GlanceModifier.fillMaxSize().padding(16.dp)) {
                androidx.glance.layout.Row(GlanceModifier.fillMaxWidth()) {
                    Text(context.getString(R.string.widget_verse_of_day).uppercase(), modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = ColorProvider(Color(WidgetArt.PINK)), fontSize = 11.sp, fontWeight = FontWeight.Medium))
                    Text("${m.surahName} · ${m.surah}:${m.verse}", maxLines = 1,
                        style = TextStyle(color = ColorProvider(Color(WidgetArt.MAUVE)), fontSize = 11.sp))
                }
                Spacer(GlanceModifier.height(6.dp))
                // Budget lines by height so the reference line always fits.
                val tall = size.height >= 240.dp
                val arabicLines = if (tall) 3 else 2
                // Bitmaps are drawn at up to 2x to save memory; give them their exact height and stretch to the width.
                val sc = WidgetArt.scale(context)
                val ar = WidgetArt.text(context, QuranRepository.forDisplay(m.arabic) + "\u00A0" + QuranRepository.ayahMarker(m.verse),
                    inner, 17f, WidgetArt.BLUSH, maxLines = arabicLines, lineSpacing = 1.0f)
                Image(ImageProvider(ar), m.arabic, GlanceModifier.fillMaxWidth().height((ar.height / sc).dp),
                    contentScale = androidx.glance.layout.ContentScale.FillBounds)
                if (m.translation != null && size.height >= 140.dp) {
                    Spacer(GlanceModifier.height(6.dp))
                    if (m.urdu) {
                        val ur = WidgetArt.text(context, m.translation, inner, 13f, WidgetArt.MAUVE, font = R.font.noto_nastaliq_urdu,
                            maxLines = if (tall) 2 else 1, lineSpacing = 1.0f)
                        Image(ImageProvider(ur), m.translation, GlanceModifier.fillMaxWidth().height((ur.height / sc).dp),
                            contentScale = androidx.glance.layout.ContentScale.FillBounds)
                    } else {
                        Text(m.translation, maxLines = if (tall) 4 else 2,
                            style = TextStyle(color = ColorProvider(Color(WidgetArt.MAUVE)), fontSize = 13.sp))
                    }
                }
            }
        }
    }

    private fun scheduleMidnight(context: Context) {
        val zone = ZoneId.systemDefault()
        val at = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + 60_000
        val pi = PendingIntent.getBroadcast(context, 8, Intent(context, VerseWidgetReceiver::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        context.getSystemService(AlarmManager::class.java).setWindow(AlarmManager.RTC, at, 30 * 60_000L, pi)
    }

    companion object {
        const val ACTION_REFRESH = "app.rehla.widget.VERSE_REFRESH"

        /** Short verses that read well on their own. */
        val VERSES = listOf(
            2 to 152, 2 to 153, 2 to 186, 2 to 201, 3 to 8, 3 to 139, 3 to 200, 6 to 162, 13 to 28, 14 to 7,
            20 to 114, 25 to 74, 29 to 69, 39 to 53, 40 to 60, 50 to 16, 55 to 13, 93 to 5, 94 to 5, 94 to 6,
        )

        fun forDate(date: LocalDate): Pair<Int, Int> = VERSES[Math.floorMod(date.toEpochDay(), VERSES.size.toLong()).toInt()]

        suspend fun load(context: Context): Model {
            val deps = context.widgetDeps()
            val (surah, verse) = forDate(LocalDate.now())
            val reader = deps.settings().settings.first().reader
            val quran = deps.quran()
            val arabic = quran.verse(surah, verse)?.arabic.orEmpty()
            val trId = reader.translations.firstOrNull { it in quran.available.value } ?: QuranRepository.SAHEEH
            val info = QuranRepository.CATALOG.firstOrNull { it.id == trId }
            val translation = quran.translation(trId, surah)?.getOrNull(verse - 1)
            val s = deps.surahs().get(surah)
            val arabicUi = context.resources.configuration.locales[0].language == "ar"
            return Model(surah, verse, (if (arabicUi) s?.nameArabic else s?.nameSimple).orEmpty(), arabic, translation,
                info?.language == TranslationLanguage.Urdu)
        }
    }
}

class VerseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = VerseWidget()
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == VerseWidget.ACTION_REFRESH) {
            val pending = goAsync()
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                try { Widgets.updateVerse(context) } finally { pending.finish() }
            }
            return
        }
        super.onReceive(context, intent)
    }
}
