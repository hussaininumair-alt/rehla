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
    val calm = reducedMotion()

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(0f to Rehla.colors.playerSurface, 0.75f to MaterialTheme.colorScheme.background))
            .pointerInput(Unit) {
                var drag = 0f
                detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag > 120f) onCollapse() }) { _, dy -> drag += dy }
            },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val compact = maxHeight < 640.dp
            Column(
                Modifier.fillMaxSize().padding(horizontal = Space.gutter).widthIn(max = 560.dp).align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top bar
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCollapse) { Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.cd_close_player), Modifier.size(30.dp)) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.now_playing), style = MaterialTheme.typography.labelSmall, color = Rehla.colors.textTertiary)
                        Text(rec?.let { recordingLabel(it) }.orEmpty(), style = MaterialTheme.typography.labelMedium,
                            color = Rehla.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { onReadAlong(surah.id) }) { Icon(Icons.AutoMirrored.Rounded.MenuBook, stringResource(R.string.read_along)) }
                    IconButton(onClick = { showMore = true }) { Icon(Icons.Rounded.MoreHoriz, stringResource(R.string.cd_more)) }
                }

                Spacer(Modifier.weight(if (compact) 0.2f else 0.5f))

                // Artwork: the Surah name set in Quranic script.
                AnimatedContent(
                    surah.id,
                    transitionSpec = { (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.96f)) togetherWith fadeOut(tween(160)) },
                    label = "art",
                ) { id ->
                    val s = app.surahs.get(id) ?: surah
                    // A slow breath in the ring and glow while audio plays; still when paused or with reduced motion.
                    val breath = rememberInfiniteTransition(label = "breath")
                    val b by breath.animateFloat(0f, 1f, infiniteRepeatable(androidx.compose.animation.core.tween(4200), androidx.compose.animation.core.RepeatMode.Reverse), label = "b")
                    val live by animateFloatAsState(if (state.isPlaying && !calm) 1f else 0f, androidx.compose.animation.core.tween(600), label = "live")
                    val gold = Rehla.colors.accentGold
                    Box(contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth(if (compact) 0.72f else 1f).aspectRatio(1f).graphicsLayer { alpha = 0.55f * live }
                        .background(Brush.radialGradient(listOf(gold.copy(alpha = 0.16f + 0.06f * b), Color.Transparent))))
                    Box(
                        Modifier.fillMaxWidth(if (compact) 0.72f else 1f).aspectRatio(1f).clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.surfaceContainerHigh)))
                            .border(1.dp, Rehla.colors.hairline, RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.fillMaxWidth(0.62f).aspectRatio(1f)
                            .graphicsLayer { val k = 1f + 0.025f * b * live; scaleX = k; scaleY = k }
                            .border(1.dp, gold.copy(alpha = 0.35f + 0.25f * b * live), CircleShape))
                        Text(s.nameArabic, fontFamily = AmiriQuran, fontSize = if (compact) 44.sp else 58.sp, lineHeight = 100.sp,
                            color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                        Text(s.id.toString(), style = MaterialTheme.typography.labelLarge, color = Rehla.colors.accentGold,
                            modifier = Modifier.align(Alignment.TopStart).padding(Space.m))
                        Text(
                            stringResource(if (s.revelation == Revelation.Makkah) R.string.makki else R.string.madani) + " · " +
                                pluralStringResource(R.plurals.verses, s.versesCount, s.versesCount),
                            style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textSecondary,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(Space.m),
                        )
                    }
                    }
                }

                Spacer(Modifier.weight(if (compact) 0.2f else 0.5f))

                // Title
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (arabic) surah.nameArabic else surah.nameSimple, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                        Text(
                            reciter?.name(arabic).orEmpty(), style = MaterialTheme.typography.bodyLarge, color = Rehla.colors.textSecondary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    val fav = track in favs
                    FavoriteButton(fav, { app.toggleFavoriteTrack(track) },
                        stringResource(if (fav) R.string.action_unfavourite else R.string.action_favourite))
                    if (rec != null) DownloadButton(
                        state = downloads[track.key], allowed = app.canDownload(rec.id),
                        onDownload = { app.download(listOf(track)) }, onPause = { app.pauseDownload(track) },
                        onResume = { app.resumeDownload(track) }, onRemove = { showMore = true },
                    )
                }

                Spacer(Modifier.height(Space.m))
                Timeline(state.positionMs, state.durationMs, state.bufferedMs, onSeek = { c.seekTo(it) })

                // Transport
                Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { c.seekBack() }) { Icon(Icons.Rounded.Replay10, stringResource(R.string.cd_back_10), Modifier.size(28.dp)) }
                    IconButton(onClick = { c.previous() }, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), Modifier.size(36.dp)) }
                    Surface(onClick = { haptic(HapticFeedbackType.ContextClick); c.togglePlay() }, shape = CircleShape, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(76.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isBuffering && !state.isPlaying) CircularProgressIndicator(Modifier.size(30.dp), color = MaterialTheme.colorScheme.surface, strokeWidth = 2.5.dp)
                            else PlayPauseIcon(state.isPlaying,
                                stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
                                MaterialTheme.colorScheme.surface, 40.dp)
                        }
                    }
                    IconButton(onClick = { c.next() }, enabled = state.hasNext, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), Modifier.size(36.dp)) }
                    IconButton(onClick = { c.seekForward() }) { Icon(Icons.Rounded.Forward10, stringResource(R.string.cd_forward_10), Modifier.size(28.dp)) }
                }

                // Secondary controls
                val speedDesc = stringResource(R.string.playback_speed) + " " + speedLabel(state.speed)
                Row(Modifier.fillMaxWidth().padding(bottom = Space.m), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Surface(onClick = { showSpeed = true }, shape = RoundedCornerShape(50), color = Color.Transparent,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Rehla.colors.hairline),
                        modifier = Modifier.semantics { contentDescription = speedDesc }) {
                        Text(speedLabel(state.speed), style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    val repeatDesc = stringResource(when (state.repeat) { RepeatMode.Off -> R.string.repeat_off; RepeatMode.All -> R.string.repeat_all; RepeatMode.One -> R.string.repeat_one })
                    IconButton(onClick = { c.cycleRepeat() }, modifier = Modifier.semantics { stateDescription = repeatDesc }) {
                        Icon(if (state.repeat == RepeatMode.One) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, stringResource(R.string.cd_repeat),
                            tint = if (state.repeat == RepeatMode.Off) Rehla.colors.textSecondary else MaterialTheme.colorScheme.primary)
                    }
                    if (state.queue.size > 1) {
                        IconButton(onClick = { c.setShuffle(!state.shuffle) }) {
                            Icon(Icons.Rounded.Shuffle, stringResource(R.string.cd_shuffle),
                                tint = if (state.shuffle) MaterialTheme.colorScheme.primary else Rehla.colors.textSecondary)
                        }
                    }
                    val sleeping = state.sleepAt != null || state.sleepAtEndOfSurah
                    IconButton(onClick = { showSleep = true }) {
                        Icon(if (sleeping) Icons.Rounded.Bedtime else Icons.Rounded.BedtimeOff, stringResource(R.string.sleep_timer),
                            tint = if (sleeping) MaterialTheme.colorScheme.primary else Rehla.colors.textSecondary)
                    }
                    IconButton(onClick = { showQueue = true }) {
                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.queue), tint = Rehla.colors.textSecondary)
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
                Box(Modifier.size(if (dragging) 18.dp else 12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface))
            },
            track = { st ->
                SliderDefaults.Track(
                    sliderState = st, modifier = Modifier.height(4.dp), thumbTrackGapSize = 0.dp, drawStopIndicator = null,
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
