package app.rehla.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rehla.R
import app.rehla.core.artwork.SurahArt
import app.rehla.core.designsystem.QuranTitle
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.RehlaPalette
import app.rehla.data.model.Revelation
import app.rehla.playback.RepeatMode
import app.rehla.ui.LocalApp
import app.rehla.ui.common.formatDuration
import app.rehla.ui.common.isArabicUi
import app.rehla.ui.common.recordingLabel

/** Full-screen Now Playing, sized for a TV across the room. */
@Composable
fun TvPlayerScreen(nav: TvNav) {
    val app = LocalApp.current
    val state by app.playerState.collectAsState()
    val pos by app.playbackPosition.collectAsState()
    val catalog by app.catalog.collectAsState()
    val favT by app.favoriteTracks.collectAsState()
    val c = app.controller
    val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val bg = MaterialTheme.colorScheme.background

    val t = state.current
    val surah = t?.let { app.surahs.get(it.surahId) }
    Box(Modifier.fillMaxSize().background(bg)) {
        if (t == null || surah == null) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.tv_nothing_playing), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(18.dp))
                TvButton(stringResource(R.string.nav_home), nav::back, Modifier.focusRequester(focus), primary = true)
            }
            return@Box
        }
        val rec = catalog?.recordings?.get(t.recordingId)
        val reciter = rec?.let { catalog?.byId?.get(it.reciterId) }
        val makki = surah.revelation == Revelation.Makkah

        // Faint artwork wash behind everything, like the phone player.
        SurahArt(surah.id, makki, Modifier.fillMaxSize().alpha(0.35f))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to bg.copy(alpha = 0.55f), 0.7f to bg.copy(alpha = 0.92f), 1f to bg)))

        Column(Modifier.fillMaxSize().padding(horizontal = TvH, vertical = TvV)) {
            Text(stringResource(R.string.playing_from).uppercase(), style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.5.sp),
                color = RehlaPalette.Pink)
            Text(reciter?.name(isArabicUi()) ?: "", style = MaterialTheme.typography.titleSmall, color = Rehla.colors.textSecondary)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                SurahArt(surah.id, makki, Modifier.size(250.dp), surah.nameArabic, nameSize = 46, shape = RoundedCornerShape(22.dp))
                Spacer(Modifier.width(40.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (isArabicUi()) surah.nameArabic else surah.nameSimple,
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1)
                    if (!isArabicUi()) Text(surah.nameArabic, style = QuranTitle, color = Rehla.colors.textSecondary)
                    Text(listOfNotNull(reciter?.name(isArabicUi()), rec?.let { recordingLabel(it) }).joinToString(" · "),
                        style = MaterialTheme.typography.titleMedium, color = Rehla.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(22.dp))
                    // Progress
                    val duration = pos.durationMs.takeIf { it > 0 } ?: state.durationMs
                    val progress = if (duration > 0) (pos.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
                    Box(Modifier.fillMaxWidth().height(6.dp).background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(3.dp))) {
                        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(RehlaPalette.Pink, RoundedCornerShape(3.dp)))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(formatDuration(pos.positionMs), style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textSecondary)
                        Spacer(Modifier.weight(1f))
                        Text(if (duration > 0) formatDuration(duration) else "", style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textSecondary)
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        TvIconButton(Icons.Rounded.SkipPrevious, stringResource(R.string.tv_previous), { c.previous() })
                        TvIconButton(Icons.Rounded.Replay10, stringResource(R.string.tv_back_10), { c.seekBack() })
                        TvIconButton(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(R.string.tv_play_pause),
                            { c.togglePlay() }, Modifier.focusRequester(focus), size = 76.dp, primary = true)
                        TvIconButton(Icons.Rounded.Forward10, stringResource(R.string.tv_forward_10), { c.seekForward() })
                        TvIconButton(Icons.Rounded.SkipNext, stringResource(R.string.tv_next), { c.next() })
                        Spacer(Modifier.width(18.dp))
                        TvIconButton(if (state.repeat == RepeatMode.One) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, stringResource(R.string.repeat),
                            { c.cycleRepeat() }, size = 46.dp, active = state.repeat != RepeatMode.Off)
                        TvIconButton(Icons.Rounded.Shuffle, stringResource(R.string.shuffle), { c.setShuffle(!state.shuffle) }, size = 46.dp, active = state.shuffle)
                        TvIconButton(if (t in favT) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(R.string.tv_favourite),
                            { app.toggleFavoriteTrack(t) }, size = 46.dp, active = t in favT)
                    }
                }
            }
            val upNext = state.queue.withIndex().drop(state.currentIndex + 1)
            if (upNext.isNotEmpty()) {
                Text(stringResource(R.string.tv_up_next), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                    itemsIndexed(upNext, key = { _, e -> e.value.key }) { _, e ->
                        UpNextItem(e.value.track.surahId) { c.skipTo(e.index) }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpNextItem(surahId: Int, onClick: () -> Unit) {
    val app = LocalApp.current
    val s = app.surahs.get(surahId) ?: return
    Row(
        Modifier.width(250.dp).tvFocus(RoundedCornerShape(14.dp), onClick, scale = 1.04f)
            .background(Rehla.colors.card.copy(alpha = 0.9f), RoundedCornerShape(14.dp)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SurahArt(s.id, s.revelation == Revelation.Makkah, Modifier.size(52.dp), s.nameArabic, nameSize = 13, shape = RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(if (isArabicUi()) s.nameArabic else s.nameSimple, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(s.nameTranslated, style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary, maxLines = 1)
        }
    }
}
