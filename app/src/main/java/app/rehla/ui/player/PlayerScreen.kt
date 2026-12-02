package app.rehla.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BedtimeOff
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rehla.R
import app.rehla.core.artwork.SurahArt
import app.rehla.core.designsystem.RehlaPalette
import app.rehla.core.designsystem.Radius
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.TextButton
import app.rehla.core.designsystem.reducedMotion
import app.rehla.core.designsystem.rememberHaptics
import app.rehla.core.designsystem.PlayPauseIcon
import app.rehla.core.designsystem.FavoriteButton
import app.rehla.core.designsystem.AmiriQuran
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.model.Revelation
import app.rehla.playback.RepeatMode
import app.rehla.ui.LocalApp
import app.rehla.ui.common.DownloadButton
import app.rehla.ui.common.TrackActionsSheet
import app.rehla.ui.common.formatDuration
import app.rehla.ui.common.isArabicUi
import app.rehla.ui.common.recordingLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(onCollapse: () -> Unit, onOpenReciter: (String) -> Unit, onReadAlong: (Int) -> Unit = {}) {
    val app = LocalApp.current
    val state by app.playerState.collectAsState()
    val catalog by app.catalog.collectAsState()
    val favs by app.favoriteTracks.collectAsState()
    val downloads by app.downloads.collectAsState()
    val track = state.current
    val arabic = isArabicUi()
    var showQueue by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }

    if (track == null) { onCollapse(); return }
    val surah = app.surahs.get(track.surahId) ?: return
    val rec = catalog?.recordings?.get(track.recordingId)
    val reciter = rec?.let { catalog?.byId?.get(it.reciterId) }
    val c = app.controller
    val haptic = rememberHaptics()

    val makki = surah.revelation == Revelation.Makkah
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {
                var drag = 0f
                detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag > 120f) onCollapse() }) { _, dy -> drag += dy }
            },
    ) {
        // Backdrop: the Surah's own artwork, fading into the page.
        SurahArt(surah.id, makki, Modifier.fillMaxWidth().fillMaxHeight(0.62f))
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.62f).background(Brush.verticalGradient(
            0f to MaterialTheme.colorScheme.background.copy(alpha = if (light) 0.82f else 0.55f),
            0.5f to MaterialTheme.colorScheme.background.copy(alpha = if (light) 0.94f else 0.85f),
            1f to MaterialTheme.colorScheme.background)))

        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val compact = maxHeight < 680.dp
            // Artwork takes what the controls leave, never more than the width allows.
            val art = minOf(maxWidth - 48.dp, maxHeight * if (compact) 0.36f else 0.44f)
            Column(
                Modifier.fillMaxSize().padding(horizontal = 24.dp).widthIn(max = 560.dp).align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top bar
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCollapse) { Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.cd_close_player), Modifier.size(28.dp)) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.playing_from).uppercase(), style = MaterialTheme.typography.labelSmall, color = Rehla.colors.textSecondary)
                        Text(rec?.let { recordingLabel(it) }.orEmpty(), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { showMore = true }) { Icon(Icons.Rounded.MoreHoriz, stringResource(R.string.cd_more)) }
                }

                Spacer(Modifier.weight(0.6f))
                AnimatedContent(
                    surah.id,
                    transitionSpec = { (fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.97f)) togetherWith fadeOut(tween(140)) },
                    label = "art",
                ) { id ->
                    val s = app.surahs.get(id) ?: surah
                    SurahArt(s.id, s.revelation == Revelation.Makkah, Modifier.size(art).shadow(24.dp, RoundedCornerShape(20.dp), clip = false),
                        name = s.nameArabic, nameSize = (art.value * 0.17f).toInt().coerceIn(28, 60), shape = RoundedCornerShape(20.dp)) {
                        Text(s.id.toString(), style = MaterialTheme.typography.labelLarge, color = RehlaPalette.Pink,
                            modifier = Modifier.align(Alignment.TopStart).padding(Space.m))
                    }
                }
                Spacer(Modifier.weight(0.5f))

                // Title, reciter, quick actions
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (arabic) surah.nameArabic else surah.nameSimple, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                        Text(
                            reciter?.name(arabic).orEmpty(), style = MaterialTheme.typography.titleSmall, color = Rehla.colors.accent,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp).clickable(enabled = reciter != null) { reciter?.let { onCollapse(); onOpenReciter(it.id) } },
                        )
                    }
                    val fav = track in favs
                    FavoriteButton(fav, { app.toggleFavoriteTrack(track) }, stringResource(if (fav) R.string.action_unfavourite else R.string.action_favourite))
                    if (rec != null) DownloadButton(
                        state = downloads[track.key], allowed = app.canDownload(rec.id),
                        onDownload = { app.download(listOf(track)) }, onPause = { app.pauseDownload(track) },
                        onResume = { app.resumeDownload(track) }, onRemove = { showMore = true },
                    )
                }

                Spacer(Modifier.height(Space.s))
                LiveTimeline(onSeek = { c.seekTo(it) })

                // Transport: seek and skip flank a single primary action.
                Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { c.seekBack() }) { Icon(Icons.Rounded.Replay10, stringResource(R.string.cd_back_10), Modifier.size(26.dp)) }
                    IconButton(onClick = { c.previous() }, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), Modifier.size(34.dp)) }
                    Surface(onClick = { haptic(HapticFeedbackType.ContextClick); c.togglePlay() }, shape = CircleShape, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(68.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isBuffering && !state.isPlaying) CircularProgressIndicator(Modifier.size(28.dp), color = MaterialTheme.colorScheme.surface, strokeWidth = 2.5.dp)
                            else PlayPauseIcon(state.isPlaying, stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
                                MaterialTheme.colorScheme.surface, 36.dp)
                        }
                    }
                    IconButton(onClick = { c.next() }, enabled = state.hasNext, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), Modifier.size(34.dp)) }
                    IconButton(onClick = { c.seekForward() }) { Icon(Icons.Rounded.Forward10, stringResource(R.string.cd_forward_10), Modifier.size(26.dp)) }
                }

                // Utilities grouped in one bar: how it plays, when it stops, and where it goes next.
                val speedDesc = stringResource(R.string.playback_speed) + " " + speedLabel(state.speed)
                val repeatDesc = stringResource(when (state.repeat) { RepeatMode.Off -> R.string.repeat_off; RepeatMode.All -> R.string.repeat_all; RepeatMode.One -> R.string.repeat_one })
                val sleeping = state.sleepAt != null || state.sleepAtEndOfSurah
                Surface(shape = Radius.pill, color = Rehla.colors.card,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Rehla.colors.border),
                    modifier = Modifier.fillMaxWidth().padding(top = Space.xs, bottom = if (compact) Space.s else Space.l)) {
                    Row(Modifier.padding(horizontal = Space.xs, vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { showSpeed = true }, modifier = Modifier.semantics { contentDescription = speedDesc }) {
                            Text(speedLabel(state.speed), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = { c.cycleRepeat() }, modifier = Modifier.semantics { stateDescription = repeatDesc }) {
                            Icon(if (state.repeat == RepeatMode.One) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, stringResource(R.string.cd_repeat),
                                tint = if (state.repeat == RepeatMode.Off) Rehla.colors.textSecondary else Rehla.colors.playing)
                        }
                        IconButton(onClick = { c.setShuffle(!state.shuffle) }, enabled = state.queue.size > 1) {
                            Icon(Icons.Rounded.Shuffle, stringResource(R.string.cd_shuffle),
                                tint = when { state.queue.size <= 1 -> Rehla.colors.textTertiary.copy(alpha = 0.5f); state.shuffle -> Rehla.colors.playing; else -> Rehla.colors.textSecondary })
                        }
                        IconButton(onClick = { showSleep = true }) {
                            Icon(if (sleeping) Icons.Rounded.Bedtime else Icons.Rounded.BedtimeOff, stringResource(R.string.sleep_timer),
                                tint = if (sleeping) Rehla.colors.playing else Rehla.colors.textSecondary)
                        }
                        IconButton(onClick = { onReadAlong(surah.id) }) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, stringResource(R.string.read_along), tint = Rehla.colors.textSecondary)
                        }
                        IconButton(onClick = { showQueue = true }) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.queue), tint = Rehla.colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
    if (showQueue) QueueSheet(onDismiss = { showQueue = false })
    if (showSpeed) SpeedSheet(state.speed, onDismiss = { showSpeed = false })
    if (showSleep) SleepSheet(state.sleepAt, state.sleepAtEndOfSurah, onDismiss = { showSleep = false })
    if (showMore) TrackActionsSheet(track, onDismiss = { showMore = false }, onOpenReciter = { onCollapse(); onOpenReciter(it) })
}

fun speedLabel(s: Float): String = (if (s == s.toInt().toFloat()) "%.1f" else "%.2f").format(java.util.Locale.US, s).trimEnd('0').let {
    if (it.endsWith('.')) it + "0" else it
} + "×"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Timeline(positionMs: Long, durationMs: Long, bufferedMs: Long, onSeek: (Long) -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val fraction = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f
    val shown = if (dragging) dragValue else fraction
    Column(Modifier.fillMaxWidth()) {
        Slider(
            value = shown.coerceIn(0f, 1f),
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = { onSeek((dragValue * durationMs).toLong()); dragging = false },
            enabled = durationMs > 0,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.onSurface,
                activeTrackColor = MaterialTheme.colorScheme.onSurface,
                inactiveTrackColor = Rehla.colors.hairline,
            ),
            thumb = {
                val k by animateFloatAsState(if (dragging) 1f else 0f, label = "thumb")
                Box(Modifier.size(12.dp + 6.dp * k).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface))
            },
            track = { st ->
                SliderDefaults.Track(
                    sliderState = st, modifier = Modifier.height(3.dp), thumbTrackGapSize = 0.dp, drawStopIndicator = null,
                    colors = SliderDefaults.colors(activeTrackColor = MaterialTheme.colorScheme.onSurface, inactiveTrackColor = Rehla.colors.hairline),
                )
            },
        )
        Row(Modifier.fillMaxWidth()) {
            Text(formatDuration((shown * durationMs).toLong()), style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textSecondary)
            Spacer(Modifier.weight(1f))
            Text(if (durationMs > 0) "-" + formatDuration(durationMs - (shown * durationMs).toLong()) else "--:--",
                style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textSecondary)
        }
    }
}

/** Reads the position flow itself, so the rest of the player doesn't recompose four times a second. */
@Composable
private fun LiveTimeline(onSeek: (Long) -> Unit) {
    val app = LocalApp.current
    val pos by app.playbackPosition.collectAsState()
    Timeline(pos.positionMs, pos.durationMs, pos.bufferedMs, onSeek)
}
