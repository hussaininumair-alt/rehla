package app.rehla.ui.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.rehla.R
import app.rehla.core.artwork.PlaylistArt
import app.rehla.data.model.Revelation
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.local.DownloadStatus
import app.rehla.data.model.Track
import app.rehla.ui.LocalApp
import app.rehla.ui.common.NameDialog
import app.rehla.ui.common.SurahNumber
import app.rehla.ui.common.SectionHeader
import app.rehla.ui.common.TrackActionsSheet
import app.rehla.ui.common.formatBytes
import app.rehla.ui.common.isArabicUi

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    contentPadding: PaddingValues,
    onOpenDownloads: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenFavorites: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenReciter: (String) -> Unit,
    vm: LibraryViewModel = hiltViewModel(),
) {
    val app = LocalApp.current
    val playlists by app.playlists.collectAsState()
    val counts by vm.playlistCounts.collectAsState()
    val favReciters by app.favoriteReciters.collectAsState()
    val favSurahs by app.favoriteSurahs.collectAsState()
    val favTracks by app.favoriteTracks.collectAsState()
    val downloads by app.downloads.collectAsState()
    val recent by vm.recent.collectAsState()
    val catalog by app.catalog.collectAsState()
    val arabic = isArabicUi()
    var creating by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<Track?>(null) }

    val done = downloads.values.filter { it.status == DownloadStatus.Completed }
    val active = downloads.values.count { it.status != DownloadStatus.Completed }

    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        item {
            Text(stringResource(R.string.nav_library), style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.statusBarsPadding().padding(start = Space.gutter, end = Space.gutter, top = Space.m, bottom = Space.xs))
        }
        item {
            LibraryEntry(
                Icons.Rounded.DownloadDone, stringResource(R.string.downloads_title),
                buildList {
                    add(pluralStringResource(R.plurals.surahs, done.size, done.size))
                    if (done.isNotEmpty()) add(formatBytes(done.sumOf { it.totalBytes }))
                    if (active > 0) add(stringResource(R.string.n_in_progress, active))
                }.joinToString(" · "),
                onOpenDownloads,
            )
        }
        item { LibraryEntry(Icons.Rounded.Person, stringResource(R.string.favourite_reciters), pluralStringResource(R.plurals.reciters, favReciters.size, favReciters.size)) { onOpenFavorites("reciters") } }
        item { LibraryEntry(Icons.Rounded.LibraryMusic, stringResource(R.string.favourite_surahs), pluralStringResource(R.plurals.surahs, favSurahs.size, favSurahs.size)) { onOpenFavorites("surahs") } }
        item { LibraryEntry(Icons.Rounded.Favorite, stringResource(R.string.favourite_recitations), pluralStringResource(R.plurals.recitations, favTracks.size, favTracks.size)) { onOpenFavorites("tracks") } }
        item { LibraryEntry(Icons.Rounded.History, stringResource(R.string.listening_history), stringResource(R.string.listening_history_sub), onOpenHistory) }

        item {
            SectionHeader(stringResource(R.string.playlists), action = stringResource(R.string.playlist_new), onAction = { creating = true })
        }
        if (playlists.isEmpty()) {
            item {
                Text(stringResource(R.string.playlists_empty), style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = Space.gutter))
            }
        }
        items(playlists, key = { it.id }) { p ->
            val n = counts[p.id] ?: 0
            val surahs by app.playlistSurahs(p.id).collectAsState(initial = emptyList())
            Row(
                Modifier.fillMaxWidth().clickable { onOpenPlaylist(p.id) }.padding(horizontal = Space.gutter, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlaylistArt(surahs.map { it to (app.surahs.get(it)?.revelation == Revelation.Makkah) }, p.id.toInt(), Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)))
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(pluralStringResource(R.plurals.recitations, n, n), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary)
                }
            }
        }

        if (recent.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.home_recently_played), action = stringResource(R.string.see_all), onAction = onOpenHistory) }
            items(recent, key = { "r" + it.key }) { t -> TrackRow(t, onClick = { app.play(listOf(t), resume = true) }, onLongClick = { sheet = t }) }
        }
    }
    if (creating) NameDialog(stringResource(R.string.playlist_new), "", onDismiss = { creating = false }) { app.createPlaylist(it, emptyList()); creating = false }
    sheet?.let { TrackActionsSheet(it, onDismiss = { sheet = null }, onOpenReciter = onOpenReciter) }
}

@Composable
fun LibraryEntry(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Space.gutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Rehla.colors.textTertiary)
    }
}

/** A Surah from a specific recording, used in library lists. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(t: Track, onClick: () -> Unit, onLongClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val player by app.playerState.collectAsState()
    val surah = app.surahs.get(t.surahId) ?: return
    val rec = catalog?.recordings?.get(t.recordingId)
    val reciter = rec?.let { catalog?.byId?.get(it.reciterId) }
    val arabic = isArabicUi()
    val current = player.current == t
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = Space.gutter, end = Space.xxs, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SurahNumber(surah.id, highlighted = current)
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(if (arabic) surah.nameArabic else surah.nameSimple, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            Text(reciter?.name(arabic) ?: stringResource(R.string.recording_unavailable), style = MaterialTheme.typography.bodySmall,
                color = Rehla.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
        IconButton(onClick = onLongClick) {
            Icon(Icons.Rounded.MoreVert, stringResource(R.string.cd_more), tint = Rehla.colors.textSecondary)
        }
    }
}
