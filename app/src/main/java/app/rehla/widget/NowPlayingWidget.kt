package app.rehla.widget

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.rehla.R
import app.rehla.playback.PlaybackService
import kotlinx.coroutines.guava.await

/** Now playing: Surah in Quranic script, reciter, play/pause and next. Opens the player on tap. */
class NowPlayingWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = NowPlayingStore.read(context)
        provideContent { Content(snap) }
    }

    @Composable
    internal fun Content(snap: NowPlayingSnapshot?) {
        val context = LocalContext.current
        val size = LocalSize.current
        Box(
            GlanceModifier.fillMaxSize().cornerRadius(24.dp)
                .clickable(actionStartActivity(Widgets.openApp(context, if (snap != null) "player" else null))),
        ) {
            Image(ImageProvider(WidgetArt.background(context, size.width.value, size.height.value, snap?.surahId ?: 0)), null,
                GlanceModifier.fillMaxSize(), contentScale = androidx.glance.layout.ContentScale.Crop)
            Row(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                // Surah name artwork
                if (snap != null) {
                    Box(GlanceModifier.size(56.dp).cornerRadius(14.dp).background(ColorProvider(Color(0x33F48FB1))), contentAlignment = Alignment.Center) {
                        Image(ImageProvider(WidgetArt.text(context, snap.arabic, 52f, 16f, WidgetArt.BLUSH, maxLines = 1,
                            alignment = android.text.Layout.Alignment.ALIGN_CENTER)), snap.arabic)
                    }
                    Spacer(GlanceModifier.width(12.dp))
                }
                Column(GlanceModifier.defaultWeight()) {
                    Text(
                        if (snap != null) context.getString(if (snap.playing) R.string.widget_now_playing else R.string.widget_paused)
                        else context.getString(R.string.app_name),
                        style = TextStyle(color = ColorProvider(Color(WidgetArt.PINK)), fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    )
                    Text(snap?.title ?: context.getString(R.string.widget_nothing_playing), maxLines = 1,
                        style = TextStyle(color = ColorProvider(Color(WidgetArt.BLUSH)), fontSize = 17.sp, fontWeight = FontWeight.Bold))
                    if (snap != null) Text(snap.reciter, maxLines = 1, style = TextStyle(color = ColorProvider(Color(WidgetArt.MAUVE)), fontSize = 13.sp))
                }
                if (snap != null) {
                    Box(
                        GlanceModifier.size(44.dp).cornerRadius(22.dp).background(ColorProvider(Color(WidgetArt.BLUSH)))
                            .clickable(actionRunCallback<TogglePlayAction>()),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(ImageProvider(if (snap.playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play),
                            context.getString(if (snap.playing) R.string.cd_pause else R.string.cd_play), GlanceModifier.size(22.dp))
                    }
                    if (size.width >= 220.dp) {
                        Spacer(GlanceModifier.width(8.dp))
                        Box(GlanceModifier.size(40.dp).clickable(actionRunCallback<NextAction>()), contentAlignment = Alignment.Center) {
                            Image(ImageProvider(R.drawable.ic_widget_next), context.getString(R.string.cd_next), GlanceModifier.size(22.dp))
                        }
                    }
                }
            }
        }
    }
}

private suspend fun withController(context: Context, block: (MediaController) -> Unit) {
    val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
    val c = MediaController.Builder(context, token).buildAsync().await()
    try {
        if (c.mediaItemCount == 0) {
            // Nothing loaded (e.g. after a reboot): open the app instead of failing silently.
            context.startActivity(Widgets.openApp(context))
        } else block(c)
    } finally { c.release() }
}

class TogglePlayAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        withController(context) { if (it.isPlaying) it.pause() else { if (it.playbackState == androidx.media3.common.Player.STATE_IDLE) it.prepare(); it.play() } }
}

class NextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        withController(context) { it.seekToNextMediaItem() }
}

class NowPlayingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = NowPlayingWidget()
}
