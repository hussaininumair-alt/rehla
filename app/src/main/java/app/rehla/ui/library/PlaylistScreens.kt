package app.rehla.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.model.Track
import app.rehla.ui.LocalApp
import app.rehla.ui.common.BackTopBar
import app.rehla.ui.common.EmptyState
import app.rehla.ui.common.NameDialog
import app.rehla.ui.common.PrimaryButton
import app.rehla.ui.common.SecondaryButton
import app.rehla.ui.common.SheetAction
import app.rehla.ui.common.TrackActionsSheet
import app.rehla.ui.explore.ReciterListRow
import app.rehla.ui.common.SurahRow
import java.text.DateFormat
import java.util.Date

@Composable
fun PlaylistScreen(contentPadding: PaddingValues, onBack: () -> Unit, onOpenReciter: (String) -> Unit, vm: PlaylistViewModel = hiltViewModel()) {
    val app = LocalApp.current
    val playlist by vm.playlist.collectAsState()
    val items by vm.items.collectAsState()
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<Pair<Long, Track>?>(null) }
    val tracks = items.map { Track(it.recordingId, it.surahId) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(onBack = onBack) {
            IconButton(onClick = { renaming = true }) { Icon(Icons.Rounded.Edit, stringResource(R.string.rename)) }
            IconButton(onClick = { deleting = true }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete_playlist)) }
        }
        LazyColumn(contentPadding = contentPadding) {
            item {
                Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.xs)) {
                    Text(playlist?.name.orEmpty(), style = MaterialTheme.typography.headlineMedium)
                    Text(pluralStringResource(R.plurals.recitations, items.size, items.size), style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary)
                    if (tracks.isNotEmpty()) {
                        Row(Modifier.padding(top = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            PrimaryButton(stringResource(R.string.action_play), { app.play(tracks) }, icon = Icons.Rounded.PlayArrow)
                            SecondaryButton(stringResource(R.string.shuffle), { app.play(tracks.shuffled()) }, icon = Icons.Rounded.Shuffle)
                            TextButton(onClick = { editing = !editing }) { Text(stringResource(if (editing) R.string.done else R.string.reorder)) }
                        }
                    }
                }
            }
            if (items.isEmpty()) item { EmptyState(stringResource(R.string.playlist_empty_title), stringResource(R.string.playlist_empty_body)) }
            itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
                val t = Track(item.recordingId, item.surahId)
                TrackRow(t, onClick = { app.play(tracks, index) }, onLongClick = { sheet = item.id to t }) {
                    if (editing) {
                        IconButton(onClick = { vm.move(index, index - 1) }, enabled = index > 0) { Icon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.move_up)) }
                        IconButton(onClick = { vm.move(index, index + 1) }, enabled = index < items.lastIndex) { Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.move_down)) }
                    }
                }
            }
        }
    }
    if (renaming) NameDialog(stringResource(R.string.rename), playlist?.name.orEmpty(), { renaming = false }) { vm.rename(it); renaming = false }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text(stringResource(R.string.delete_playlist)) },
        text = { Text(stringResource(R.string.delete_playlist_body, playlist?.name.orEmpty())) },
        confirmButton = { TextButton({ vm.delete(); deleting = false; onBack() }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton({ deleting = false }) { Text(stringResource(R.string.cancel)) } },
    )
    sheet?.let { (itemId, t) ->
        TrackActionsSheet(t, onDismiss = { sheet = null }, onOpenReciter = onOpenReciter) { dismiss ->
            SheetAction(Icons.Rounded.RemoveCircleOutline, stringResource(R.string.remove_from_playlist)) { vm.remove(itemId); dismiss() }
        }
    }
}

@Composable
fun FavoritesScreen(kind: String, contentPadding: PaddingValues, onBack: () -> Unit, onOpenReciter: (String) -> Unit, onOpenSurah: (Int) -> Unit) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val reciters by app.favoriteReciters.collectAsState()
    val surahs by app.favoriteSurahs.collectAsState()
    val tracks by app.favoriteTracks.collectAsState()
    var sheet by remember { mutableStateOf<Track?>(null) }
    val title = stringResource(when (kind) { "reciters" -> R.string.favourite_reciters; "surahs" -> R.string.favourite_surahs; else -> R.string.favourite_recitations })
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = title, onBack = onBack)
        LazyColumn(contentPadding = contentPadding) {
            when (kind) {
                "reciters" -> {
                    val list = reciters.mapNotNull { catalog?.byId?.get(it) }
                    if (list.isEmpty()) item { EmptyState(stringResource(R.string.empty_fav_reciters), stringResource(R.string.empty_fav_hint)) }
                    items(list, key = { it.id }) { r -> ReciterListRow(r) { onOpenReciter(r.id) } }
                }
                "surahs" -> {
                    val list = surahs.mapNotNull { app.surahs.get(it) }
                    if (list.isEmpty()) item { EmptyState(stringResource(R.string.empty_fav_surahs), stringResource(R.string.empty_fav_hint)) }
                    items(list, key = { it.id }) { s -> SurahRow(s, onClick = { onOpenSurah(s.id) }) }
                }
                else -> {
                    val list = tracks.toList()
                    if (list.isEmpty()) item { EmptyState(stringResource(R.string.empty_fav_recitations), stringResource(R.string.empty_fav_hint)) }
                    else item {
                        Row(Modifier.padding(horizontal = Space.gutter, vertical = Space.xs)) {
                            PrimaryButton(stringResource(R.string.action_play_all), { app.play(list) }, icon = Icons.Rounded.PlayArrow)
                        }
                    }
                    itemsIndexed(list, key = { _, t -> t.key }) { i, t -> TrackRow(t, onClick = { app.play(list, i) }, onLongClick = { sheet = t }) }
                }
            }
        }
    }
    sheet?.let { TrackActionsSheet(it, onDismiss = { sheet = null }, onOpenReciter = onOpenReciter) }
}

@Composable
fun HistoryScreen(contentPadding: PaddingValues, onBack: () -> Unit, onOpenReciter: (String) -> Unit, vm: LibraryViewModel = hiltViewModel()) {
    val app = LocalApp.current
    val history by vm.history.collectAsState()
    var sheet by remember { mutableStateOf<Track?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val dayFmt = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = stringResource(R.string.listening_history), onBack = onBack) {
            if (history.isNotEmpty()) TextButton(onClick = { confirm = true }) { Text(stringResource(R.string.clear)) }
        }
        LazyColumn(contentPadding = contentPadding) {
            if (history.isEmpty()) item { EmptyState(stringResource(R.string.history_empty)) }
            val grouped = history.groupBy { dayFmt.format(Date(it.playedAt)) }
            grouped.forEach { (day, entries) ->
                item(key = "h$day") {
                    Text(day, style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textTertiary,
                        modifier = Modifier.padding(start = Space.gutter, top = Space.m, bottom = Space.xxs))
                }
                items(entries, key = { it.id }) { e ->
                    val t = Track(e.recordingId, e.surahId)
                    TrackRow(t, onClick = { app.play(listOf(t), resume = true) }, onLongClick = { sheet = t })
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.clear_history_title)) },
        confirmButton = { TextButton({ vm.clearHistory(); confirm = false }) { Text(stringResource(R.string.clear)) } },
        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(R.string.cancel)) } },
    )
    sheet?.let { TrackActionsSheet(it, onDismiss = { sheet = null }, onOpenReciter = onOpenReciter) }
}
