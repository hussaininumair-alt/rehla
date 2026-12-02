package app.rehla.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.test.core.app.ApplicationProvider
import app.rehla.widget.NowPlayingSnapshot
import app.rehla.widget.NowPlayingStore
import app.rehla.widget.NowPlayingWidget
import app.rehla.widget.PrayerWidget
import app.rehla.widget.VerseWidget
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.io.File

/** Renders each widget's real RemoteViews at launcher sizes, for review and for the widget-picker previews. */
class WidgetRenderTest : ScreenshotBase() {
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()

    @OptIn(androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi::class)
    private fun render(name: String, size: DpSize, content: @androidx.compose.runtime.Composable () -> Unit) = runBlocking {
        val rv = androidx.glance.appwidget.GlanceRemoteViews().compose(ctx, size) { content() }.remoteViews
        val d = ctx.resources.displayMetrics.density
        val parent = FrameLayout(ctx)
        val v = rv.apply(ctx, parent)
        val wp = (size.width.value * d).toInt(); val hp = (size.height.value * d).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(wp, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hp, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, wp, hp)
        val bmp = Bitmap.createBitmap(wp, hp, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("../screenshots").mkdirs()
        File("../screenshots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun widgets() {
        NowPlayingStore.write(ctx, NowPlayingSnapshot(18, "Al-Kahf", "الكهف", "Mishary Alafasi", true))
        val np = NowPlayingWidget(); val snap = NowPlayingStore.read(ctx)
        render("50_widget_now_playing", DpSize(320.dp, 100.dp)) { np.Content(snap) }
        val pw = PrayerWidget(); val pm = runBlocking { pw.loadModel(ctx) }
        render("51_widget_prayer_small", DpSize(170.dp, 170.dp)) { pw.Content(pm) }
        render("52_widget_prayer_wide", DpSize(320.dp, 170.dp)) { pw.Content(pm) }
        val vw = VerseWidget(); val vm1 = runBlocking { VerseWidget.load(ctx) }
        render("53_widget_verse", DpSize(320.dp, 200.dp)) { vw.Content(vm1) }
        runBlocking { settings.setTranslations(listOf(234)) }
        val vm2 = runBlocking { VerseWidget.load(ctx) }
        render("54_widget_verse_urdu", DpSize(320.dp, 200.dp)) { vw.Content(vm2) }
    }
}
