package app.rehla.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rehla.R
import app.rehla.core.designsystem.AmiriQuran
import app.rehla.core.designsystem.Radius
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Size
import app.rehla.core.designsystem.Space
import app.rehla.core.designsystem.pressable
import app.rehla.data.model.Track
import app.rehla.ui.LocalApp
import app.rehla.ui.common.isArabicUi

/** Muted plum-family tint chosen by a seed, so adjacent artwork never looks identical. */
@Composable
fun artTone(seed: Int): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val tones = if (dark) listOf(0xFF3A1632, 0xFF2E1428, 0xFF43203B, 0xFF351A2E, 0xFF4A1D3F)
    else listOf(0xFFF8E5EE, 0xFFF3E0EA, 0xFFFBEAF1, 0xFFF1DEE8, 0xFFF6DDE8)
    return Color(tones[((seed % tones.size) + tones.size) % tones.size])
}

/** Square artwork for a Surah: its name in Quranic script on a soft tinted field. */
@Composable
fun SurahArtwork(surahId: Int, modifier: Modifier = Modifier, nameSize: Int = 18, showNumber: Boolean = false) {
    val app = LocalApp.current
    val surah = app.surahs.get(surahId) ?: return
    Box(
        modifier.clip(Radius.s)
            .background(Brush.linearGradient(listOf(artTone(surahId), MaterialTheme.colorScheme.surfaceContainerLow))),
        contentAlignment = Alignment.Center,
    ) {
        Text(surah.nameArabic, fontFamily = AmiriQuran, fontSize = nameSize.sp, lineHeight = (nameSize * 1.6f).sp,
            color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        if (showNumber) Text(surah.id.toString(), style = MaterialTheme.typography.labelSmall, color = Rehla.colors.accent,
            modifier = Modifier.align(Alignment.TopStart).padding(Space.xs))
    }
}

/**
 * Compact row: artwork, title, subtitle, play affordance. Rows are arranged in columns of three
 * that scroll sideways, so a section shows many items in little height.
 */
@Composable
fun CompactTrackRow(t: Track, onPlay: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val player by app.playerState.collectAsState()
    val surah = app.surahs.get(t.surahId) ?: return
    val rec = catalog?.recordings?.get(t.recordingId)
    val reciter = rec?.let { catalog?.byId?.get(it.reciterId) }
    val arabic = isArabicUi()
    val current = player.current == t
    Row(
        modifier.clip(Radius.s).pressable(onLongClick = onLongClick, onClick = onPlay).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SurahArtwork(t.surahId, Modifier.size(Size.artworkRow), nameSize = 15)
        Spacer(Modifier.width(Space.s))
        Column(Modifier.weight(1f)) {
            Text(if (arabic) surah.nameArabic else surah.nameSimple, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                color = if (current) Rehla.colors.playing else MaterialTheme.colorScheme.onSurface)
            Text(reciter?.name(arabic).orEmpty(), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(if (current && player.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow, null,
            tint = if (current) Rehla.colors.playing else Rehla.colors.textTertiary, modifier = Modifier.padding(horizontal = Space.xs))
    }
}

/** Columns of three compact rows, scrolling horizontally. */
@Composable
fun CompactRowGrid(tracks: List<Track>, onPlay: (Int) -> Unit, onLongClick: (Track) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        items(tracks.chunked(3).withIndex().toList(), key = { it.index }) { (col, group) ->
            Column(Modifier.width(280.dp)) {
                group.forEachIndexed { i, t -> CompactTrackRow(t, { onPlay(col * 3 + i) }, { onLongClick(t) }) }
            }
        }
    }
}

/** Round play button used on featured and collection cards. */
@Composable
fun PlayFab(onClick: () -> Unit, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 48.dp) {
    Surface(onClick = onClick, shape = CircleShape, color = MaterialTheme.colorScheme.onSurface, modifier = modifier.size(size)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, stringResource(R.string.cd_play), tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(size * 0.55f))
        }
    }
}
