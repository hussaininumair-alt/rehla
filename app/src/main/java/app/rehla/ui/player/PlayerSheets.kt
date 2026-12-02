package app.rehla.ui.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.ui.LocalApp
import app.rehla.ui.common.Hairline
import app.rehla.ui.common.isArabicUi
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

private val RowHeight = 64.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(onDismiss: () -> Unit) {
    val app = LocalApp.current
    val state by app.playerState.collectAsState()
    val catalog by app.catalog.collectAsState()
    val arabic = isArabicUi()
    val c = app.controller
    val listState = rememberLazyListState()
    val rowPx = with(LocalDensity.current) { RowHeight.toPx() }
    var dragIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) { if (state.currentIndex > 0) listState.scrollToItem(state.currentIndex) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.navigationBarsPadding()) {
            Row(Modifier.padding(start = Space.gutter, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.queue), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (state.currentIndex < state.queue.lastIndex) {
                    TextButton(onClick = { c.clearUpcoming() }) { Text(stringResource(R.string.clear_upcoming)) }
                }
            }
            Text(stringResource(R.string.queue_hint), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textTertiary,
                modifier = Modifier.padding(horizontal = Space.gutter))
            Spacer(Modifier.height(Space.xs))
            Hairline()
            LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                itemsIndexed(state.queue, key = { _, e -> e.key }) { index, entry ->
                    val surah = app.surahs.get(entry.track.surahId)
                    val rec = catalog?.recordings?.get(entry.track.recordingId)
                    val reciter = rec?.let { catalog?.byId?.get(it.reciterId) }
                    val current = index == state.currentIndex
                    val dragging = index == dragIndex
                    val lift by animateDpAsState(if (dragging) 8.dp else 0.dp, label = "lift")
                    Row(
                        Modifier.fillMaxWidth().height(RowHeight)
                            .zIndex(if (dragging) 1f else 0f)
                            .graphicsLayer { translationY = if (dragging) dragOffset else 0f }
                            .shadow(lift, RoundedCornerShape(8.dp))
                            .background(if (dragging) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable { c.skipTo(index) }
                            .padding(start = Space.gutter, end = Space.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (current) {
                            Icon(Icons.Rounded.GraphicEq, stringResource(R.string.now_playing), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(Space.s))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                (if (arabic) surah?.nameArabic else surah?.nameSimple).orEmpty(),
                                style = MaterialTheme.typography.titleSmall, maxLines = 1,
                                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(reciter?.name(arabic).orEmpty(), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!current) {
                            IconButton(onClick = { c.removeAt(index) }) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.cd_remove_from_queue), tint = Rehla.colors.textSecondary)
                            }
                        }
                        Box(
                            Modifier.size(48.dp).pointerInput(entry.key, index, state.queue.size) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { dragIndex = index; dragOffset = 0f },
                                    onDragCancel = { dragIndex = -1; dragOffset = 0f },
                                    onDragEnd = {
                                        val target = (dragIndex + (dragOffset / rowPx).roundToInt()).coerceIn(0, state.queue.lastIndex)
                                        if (dragIndex >= 0 && target != dragIndex) c.move(dragIndex, target)
                                        dragIndex = -1; dragOffset = 0f
                                    },
                                ) { change, amount -> change.consume(); dragOffset += amount.y }
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.DragHandle, stringResource(R.string.cd_reorder), tint = Rehla.colors.textTertiary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(Space.m))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedSheet(current: Float, onDismiss: () -> Unit) {
    val app = LocalApp.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.navigationBarsPadding().padding(bottom = Space.m)) {
            Text(stringResource(R.string.playback_speed), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.xs))
            listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                OptionRow(speedLabel(s) + if (s == 1f) "  " + stringResource(R.string.speed_normal) else "", selected = current == s) {
                    app.controller.setSpeed(s); onDismiss()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepSheet(sleepAt: Long?, endOfSurah: Boolean, onDismiss: () -> Unit) {
    val app = LocalApp.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.navigationBarsPadding().padding(bottom = Space.m)) {
            Text(stringResource(R.string.sleep_timer), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.xs))
            if (sleepAt != null) {
                Text(stringResource(R.string.sleep_until, DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(sleepAt))),
                    style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = Space.gutter))
            }
            listOf(15, 30, 45, 60).forEach { m ->
                OptionRow(stringResource(R.string.sleep_minutes, m), selected = false) { app.controller.setSleepTimer(m); onDismiss() }
            }
            OptionRow(stringResource(R.string.sleep_end_of_surah), selected = endOfSurah) { app.controller.setSleepTimer(0); onDismiss() }
            if (sleepAt != null || endOfSurah) {
                OptionRow(stringResource(R.string.sleep_off), selected = false) { app.controller.setSleepTimer(null); onDismiss() }
            }
        }
    }
}

@Composable
fun OptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Space.gutter, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        if (selected) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
    }
}
