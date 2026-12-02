package app.rehla.ui.reciters

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.rehla.R
import app.rehla.core.artwork.ReciterArt
import app.rehla.core.designsystem.Radius
import androidx.compose.ui.draw.clip
import app.rehla.core.designsystem.FavoriteButton
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.local.DownloadStatus
import app.rehla.data.model.Track
import app.rehla.ui.LocalApp
import app.rehla.ui.common.BackTopBar
import app.rehla.ui.common.DownloadButton
import app.rehla.ui.common.EmptyState
import app.rehla.ui.common.FilterPill
import app.rehla.ui.common.PlaceholderList
import app.rehla.ui.common.PrimaryButton
import app.rehla.ui.common.ReciterAvatar
import app.rehla.ui.common.SecondaryButton
import app.rehla.ui.common.SurahRow
import app.rehla.ui.common.TrackActionsSheet
import app.rehla.ui.common.isArabicUi
import app.rehla.ui.common.recordingLabel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReciterScreen(
    id: String, initialRecordingId: String?, contentPadding: PaddingValues, onBack: () -> Unit,
) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val favs by app.favoriteReciters.collectAsState()
    val downloads by app.downloads.collectAsState()
    val player by app.playerState.collectAsState()
    val settings by app.settings.collectAsState()
    val arabic = isArabicUi()
    val reciter = catalog?.byId?.get(id)
    var selectedId by rememberSaveable { mutableStateOf(initialRecordingId) }
    var sheet by remember { mutableStateOf<Track?>(null) }
    var confirmAll by remember { mutableStateOf(false) }

    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val scrolled by remember { androidx.compose.runtime.derivedStateOf { list.firstVisibleItemIndex > 0 } }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = reciter?.name(arabic).orEmpty(), onBack = onBack, scrolled = scrolled) {
            if (reciter != null) {
                val fav = reciter.id in favs
                FavoriteButton(fav, { app.toggleFavoriteReciter(reciter.id) }, stringResource(if (fav) R.string.action_unfavourite else R.string.action_favourite))
            }
        }
        if (reciter == null) {
            if (catalog == null) PlaceholderList() else EmptyState(stringResource(R.string.reciter_not_found))
            return@Column
        }
        val recording = reciter.recordings.firstOrNull { it.id == selectedId } ?: reciter.recordings.first()
        val tracks = recording.surahs.map { Track(recording.id, it) }
        val canDownload = app.canDownload(recording.id)
        val downloadedCount = tracks.count { downloads[it.key]?.status == DownloadStatus.Completed }

        LazyColumn(state = list, contentPadding = contentPadding) {
            item(key = "hero") {
                Column(Modifier.fillMaxWidth()) {
                    // Banner: mihrab artwork with the name set over it.
                    val initial = reciter.nameAr.split(' ').lastOrNull()?.removePrefix("ال")?.take(1).orEmpty()
                    ReciterArt(reciter.id.hashCode(), initial, Modifier.fillMaxWidth().height(200.dp).padding(horizontal = Space.gutter).clip(Radius.l), 64)
                    Column(Modifier.fillMaxWidth().padding(horizontal = Space.gutter).padding(top = Space.m), horizontalAlignment = Alignment.Start) {
                    Text(reciter.name(arabic), style = MaterialTheme.typography.headlineMedium)
                    val other = if (arabic) reciter.nameEn else reciter.nameAr
                    if (other.isNotBlank()) Text(other, style = MaterialTheme.typography.titleMedium, color = Rehla.colors.textSecondary)
                    Spacer(Modifier.height(Space.xxs))
                    Text(
                        pluralStringResource(R.plurals.recordings, reciter.recordings.size, reciter.recordings.size) + "  ·  " +
                            pluralStringResource(R.plurals.surahs, reciter.surahCount, reciter.surahCount),
                        style = MaterialTheme.typography.labelLarge, color = Rehla.colors.textTertiary,
                    )
                    Spacer(Modifier.height(Space.m))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        PrimaryButton(stringResource(R.string.action_play_all), { app.play(tracks) }, icon = Icons.Rounded.PlayArrow)
                        if (canDownload) {
                            SecondaryButton(
                                if (downloadedCount == tracks.size) stringResource(R.string.downloaded) else stringResource(R.string.action_download_all),
                                { confirmAll = true }, icon = Icons.Rounded.Download, enabled = downloadedCount < tracks.size,
                            )
                        }
                    }
                }
            }
            }
            if (reciter.recordings.size > 1) {
                item(key = "recs") {
                    Column(Modifier.padding(top = Space.l)) {
                        Text(stringResource(R.string.recordings), style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textTertiary,
                            modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.xs))
                        LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                            items(reciter.recordings, key = { it.id }) { r ->
                                FilterPill(recordingLabel(r), r.id == recording.id, { selectedId = r.id })
                            }
                        }
                    }
                }
            }
            item(key = "info") {
                Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.m)) {
                    Text(recordingLabel(recording), style = MaterialTheme.typography.titleMedium)
                    val defaultHere = settings?.defaultRecordingId == recording.id
                    Text(
                        buildList {
                            add(pluralStringResource(R.plurals.surahs, recording.surahs.size, recording.surahs.size))
                            if (canDownload && downloadedCount > 0) add(stringResource(R.string.n_downloaded, downloadedCount))
                            add(stringResource(R.string.source_named, recording.provider.displayName))
                        }.joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
                    )
                    TextButton(onClick = { app.setDefault(if (defaultHere) null else recording.id) }, contentPadding = PaddingValues(0.dp)) {
                        Text(stringResource(if (defaultHere) R.string.default_reciter_set else R.string.make_default_reciter),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (defaultHere) MaterialTheme.colorScheme.primary else Rehla.colors.textSecondary)
                    }
                }
            }
            items(tracks, key = { it.key }) { t ->
                val s = app.surahs.get(t.surahId) ?: return@items
                SurahRow(
                    s, onClick = { app.play(tracks, tracks.indexOf(t)) },
                    highlighted = player.current == t,
                    onLongClick = { sheet = t },
                ) {
                    DownloadButton(
                        state = downloads[t.key], allowed = canDownload,
                        onDownload = { app.download(listOf(t)) }, onPause = { app.pauseDownload(t) },
                        onResume = { app.resumeDownload(t) }, onRemove = { sheet = t },
                    )
                    IconButton(onClick = { sheet = t }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.cd_more), tint = Rehla.colors.textSecondary) }
                }
            }
        }
        if (confirmAll) {
            AlertDialog(
                onDismissRequest = { confirmAll = false },
                title = { Text(stringResource(R.string.download_all_title)) },
                text = {
                    Text(stringResource(R.string.download_all_body, tracks.size - downloadedCount, reciter.name(arabic)) +
                        if (settings?.wifiOnlyDownloads == true) "\n\n" + stringResource(R.string.download_all_wifi_note) else "")
                },
                confirmButton = { TextButton({ app.download(tracks); confirmAll = false }) { Text(stringResource(R.string.action_download)) } },
                dismissButton = { TextButton({ confirmAll = false }) { Text(stringResource(R.string.cancel)) } },
            )
        }
    }
    sheet?.let { TrackActionsSheet(it, onDismiss = { sheet = null }) }
}
