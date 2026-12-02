package app.rehla.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.local.DownloadStatus
import app.rehla.data.model.Track
import app.rehla.ui.LocalApp

/** Long-press / overflow actions for a single recitation of a Surah. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsSheet(
    track: Track,
    onDismiss: () -> Unit,
    onOpenReciter: ((String) -> Unit)? = null,
    extra: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val favs by app.favoriteTracks.collectAsState()
    val downloads by app.downloads.collectAsState()
    val surah = app.surahs.get(track.surahId) ?: return
    val rec = catalog?.recordings?.get(track.recordingId)
    val reciter = rec?.let { catalog?.byId?.get(it.reciterId) }
    val arabic = isArabicUi()
    var showPlaylists by remember { mutableStateOf(false) }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.navigationBarsPadding().padding(bottom = Space.m)) {
            Row(Modifier.padding(horizontal = Space.gutter, vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                SurahNumber(surah.id)
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f)) {
                    Text(if (arabic) surah.nameArabic else surah.nameSimple, style = MaterialTheme.typography.titleMedium)
                    Text(
                        listOfNotNull(reciter?.name(arabic), rec?.let { recordingLabel(it) }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(Space.xs))
            Hairline()
            SheetAction(Icons.Rounded.SkipNext, stringResource(R.string.action_play_next)) { app.playNext(listOf(track)); onDismiss() }
            SheetAction(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.action_add_to_queue)) { app.addToQueue(listOf(track)); onDismiss() }
            SheetAction(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.action_add_to_playlist)) { showPlaylists = true }
            val fav = track in favs
            SheetAction(
                if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                stringResource(if (fav) R.string.action_unfavourite else R.string.action_favourite),
            ) { app.toggleFavoriteTrack(track); onDismiss() }
            if (rec != null && app.canDownload(rec.id)) {
                val dl = downloads[track.key]
                if (dl?.status == DownloadStatus.Completed || dl != null) {
                    SheetAction(Icons.Rounded.Delete, stringResource(if (dl.status == DownloadStatus.Completed) R.string.action_remove_download else R.string.action_cancel_download)) {
                        app.removeDownloads(listOf(track)); onDismiss()
                    }
                } else {
                    SheetAction(Icons.Rounded.Download, stringResource(R.string.action_download)) { app.download(listOf(track)); onDismiss() }
                }
            }
            if (reciter != null && onOpenReciter != null) {
                SheetAction(Icons.Rounded.Person, stringResource(R.string.action_go_to_reciter)) { onDismiss(); onOpenReciter(reciter.id) }
            }
            extra?.invoke(onDismiss)
        }
    }
    if (showPlaylists) {
        AddToPlaylistSheet(listOf(track), onDismiss = { showPlaylists = false; onDismiss() })
    }
}

@Composable
fun SheetAction(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Space.gutter, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Rehla.colors.textSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(Space.m))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(tracks: List<Track>, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val playlists by app.playlists.collectAsState()
    var creating by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.navigationBarsPadding().padding(bottom = Space.m)) {
            Text(stringResource(R.string.action_add_to_playlist), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.xs))
            SheetAction(Icons.Rounded.Add, stringResource(R.string.playlist_new)) { creating = true }
            LazyColumn {
                items(playlists, key = { it.id }) { p ->
                    SheetAction(Icons.AutoMirrored.Rounded.QueueMusic, p.name) { app.addToPlaylist(p.id, tracks); onDismiss() }
                }
            }
        }
    }
    if (creating) {
        NameDialog(
            title = stringResource(R.string.playlist_new), initial = "",
            onDismiss = { creating = false },
            onConfirm = { name -> app.createPlaylist(name, tracks); creating = false; onDismiss() },
        )
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(60) }, singleLine = true,
                placeholder = { Text(stringResource(R.string.playlist_name_hint)) },
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun recordingLabel(rec: app.rehla.data.model.Recording): String {
    val arabic = isArabicUi()
    val riwayah = if (arabic) rec.riwayahAr else rec.riwayahEn
    val style = if (arabic) rec.labelAr else rec.labelEn
    return listOf(style, riwayah).filter { it.isNotBlank() }.distinct().joinToString(" · ")
}
