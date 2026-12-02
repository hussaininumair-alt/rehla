package app.rehla.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rehla.R
import app.rehla.core.designsystem.PlayPauseIcon
import app.rehla.core.designsystem.AmiriQuran
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.ui.LocalApp
import app.rehla.ui.common.isArabicUi

@Composable
fun MiniPlayer(onExpand: () -> Unit, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val state by app.playerState.collectAsState()
    val catalog by app.catalog.collectAsState()
    val track = state.current ?: return
    val surah = app.surahs.get(track.surahId) ?: return
    val rec = catalog?.recordings?.get(track.recordingId)
    val reciter = rec?.let { catalog?.byId?.get(it.reciterId) }
    val arabic = isArabicUi()
    val expandLabel = stringResource(R.string.cd_open_player)

    Surface(
        onClick = onExpand,
        shape = RoundedCornerShape(14.dp),
        color = Rehla.colors.playerSurface,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Space.xs)
            .height(62.dp)
            .semantics { contentDescription = expandLabel }
            .pointerInput(Unit) {
                var drag = 0f
                detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag < -40f) onExpand() }) { _, dy -> drag += dy }
            },
    ) {
        Box {
            Row(Modifier.fillMaxHeight().padding(start = Space.xs, end = Space.xxs), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(surah.nameArabic, fontFamily = AmiriQuran, fontSize = 15.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.width(Space.s))
                Column(Modifier.weight(1f)) {
                    Text(if (arabic) surah.nameArabic else surah.nameSimple, style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(reciter?.name(arabic).orEmpty(), style = MaterialTheme.typography.bodySmall,
                        color = Rehla.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { app.controller.togglePlay() }) {
                    if (state.isBuffering && !state.isPlaying) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onSurface)
                    } else {
                        PlayPauseIcon(state.isPlaying,
                            stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play), MaterialTheme.colorScheme.onSurface, 30.dp)
                    }
                }
                IconButton(onClick = { app.controller.next() }, enabled = state.hasNext) {
                    Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next))
                }
            }
            // Progress hairline along the bottom edge.
            Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp).fillMaxWidth().height(2.dp)
                .clip(RoundedCornerShape(1.dp)).background(Rehla.colors.hairline))
            MiniProgress(Modifier.align(Alignment.BottomStart))
        }
    }
}

/** Isolated so only this bar recomposes on position ticks. */
@Composable
private fun MiniProgress(modifier: Modifier) {
    val app = LocalApp.current
    val pos by app.playbackPosition.collectAsState()
    Box(modifier.padding(horizontal = 10.dp).fillMaxWidth(pos.progress).height(2.dp)
        .clip(RoundedCornerShape(1.dp)).background(MaterialTheme.colorScheme.onSurface))
}
