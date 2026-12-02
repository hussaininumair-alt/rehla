package app.rehla.ui.downloads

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.local.DownloadEntity
import app.rehla.data.local.DownloadStatus
import app.rehla.data.model.Track
import app.rehla.download.DownloadRepository
import app.rehla.ui.LocalApp
import app.rehla.ui.common.BackTopBar
import app.rehla.ui.common.EmptyState
import app.rehla.ui.common.ReciterAvatar
import app.rehla.ui.common.SectionHeader
import app.rehla.ui.common.SurahNumber
import app.rehla.ui.common.formatBytes
import app.rehla.ui.common.isArabicUi
import app.rehla.ui.common.recordingLabel

private val DownloadEntity.track get() = Track(recordingId, surahId)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(contentPadding: PaddingValues, onBack: () -> Unit, onOpenReciter: (String) -> Unit) {
    val app = LocalApp.current
    val downloads by app.downloads.collectAsState()
    val catalog by app.catalog.collectAsState()
    val arabic = isArabicUi()
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf<List<Track>?>(null) }
    val selecting = selected.isNotEmpty()

    val all = downloads.values.toList()
    val active = all.filter { it.status != DownloadStatus.Completed }.sortedBy { it.createdAt }
    val done = all.filter { it.status == DownloadStatus.Completed }
    val used = done.sumOf { it.totalBytes }
    // Free space is read once per composition of this screen; cheap StatFs call.
    val free = remember(done.size) { app.freeBytes() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        if (selecting) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Space.xxs), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Rounded.Close, stringResource(R.string.cancel)) }
                Text(stringResource(R.string.n_selected, selected.size), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { confirmDelete = selected.mapNotNull { Track.fromKey(it) } }) {
                    Icon(Icons.Rounded.Delete, stringResource(R.string.delete))
                }
            }
        } else BackTopBar(title = stringResource(R.string.downloads_title), onBack = onBack)

        LazyColumn(contentPadding = contentPadding) {
            item {
                Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.xs)) {
                    Text(stringResource(R.string.storage_used, formatBytes(used)), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(Space.xs))
                    val frac = if (used + free > 0) used.toFloat() / (used + free) else 0f
                    LinearProgressIndicator(progress = { frac.coerceIn(0.01f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary, trackColor = Rehla.colors.hairline, drawStopIndicator = {})
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.storage_free, formatBytes(free)), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary)
                    if (free < DownloadRepository.LOW_STORAGE_BYTES) {
                        Text(stringResource(R.string.low_storage_warning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (all.isEmpty()) {
                item { EmptyState(stringResource(R.string.downloads_empty_title), stringResource(R.string.downloads_empty_body)) }
            }
            if (active.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.downloading)) }
                items(active, key = { "a" + it.track.key }) { e -> ActiveRow(e) }
            }
            if (done.isNotEmpty()) {
                // Reciter → recording → Surahs
                val byRecording = done.groupBy { it.recordingId }
                val byReciter = byRecording.keys.groupBy { catalog?.recordings?.get(it)?.reciterId ?: it }
                byReciter.forEach { (reciterId, recIds) ->
                    val reciter = catalog?.byId?.get(reciterId)
                    item(key = "r$reciterId") {
                        Row(Modifier.fillMaxWidth().clickable(enabled = reciter != null) { onOpenReciter(reciterId) }
                            .padding(start = Space.gutter, end = Space.xxs, top = Space.l, bottom = Space.xs),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (reciter != null) { ReciterAvatar(reciter, 36.dp); Spacer(Modifier.width(Space.s)) }
                            Text(reciter?.name(arabic) ?: stringResource(R.string.recording_unavailable), style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val group = recIds.flatMap { byRecording[it].orEmpty() }.map { it.track }
                            IconButton(onClick = { confirmDelete = group }) {
                                Icon(Icons.Rounded.Delete, stringResource(R.string.delete_all_for_reciter), tint = Rehla.colors.textSecondary)
                            }
                        }
                    }
                    recIds.forEach { recId ->
                        val rec = catalog?.recordings?.get(recId)
                        val entries = byRecording[recId].orEmpty().sortedBy { it.surahId }
                        item(key = "rec$recId") {
                            Row(Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.xxs), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    (rec?.let { recordingLabel(it) } ?: "") + "  ·  " + pluralStringResource(R.plurals.surahs, entries.size, entries.size) +
                                        "  ·  " + formatBytes(entries.sumOf { it.totalBytes }),
                                    style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textTertiary, modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { app.play(entries.map { it.track }) }) {
                                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp)); Text(stringResource(R.string.action_play))
                                }
                            }
                        }
                        items(entries, key = { "d" + it.track.key }) { e ->
                            val s = app.surahs.get(e.surahId) ?: return@items
                            val key = e.track.key
                            Row(
                                Modifier.fillMaxWidth()
                                    .combinedClickable(
                                        onClick = { if (selecting) selected = selected.toggle(key) else app.play(entries.map { it.track }, entries.indexOf(e)) },
                                        onLongClick = { selected = selected.toggle(key) },
                                    )
                                    .padding(start = Space.gutter, end = Space.xxs, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (selecting) Checkbox(key in selected, onCheckedChange = { selected = selected.toggle(key) })
                                else SurahNumber(s.id)
                                Spacer(Modifier.width(Space.m))
                                Column(Modifier.weight(1f)) {
                                    Text(if (arabic) s.nameArabic else s.nameSimple, style = MaterialTheme.typography.titleMedium)
                                    Text(formatBytes(e.totalBytes), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary)
                                }
                                if (!selecting) IconButton(onClick = { confirmDelete = listOf(e.track) }) {
                                    Icon(Icons.Rounded.Delete, stringResource(R.string.action_remove_download), tint = Rehla.colors.textTertiary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    confirmDelete?.let { list ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.remove_downloads_title)) },
            text = { Text(pluralStringResource(R.plurals.remove_downloads_body, list.size, list.size)) },
            confirmButton = { TextButton({ app.removeDownloads(list); selected = emptySet(); confirmDelete = null }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton({ confirmDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private fun Set<String>.toggle(k: String) = if (k in this) this - k else this + k

@Composable
private fun ActiveRow(e: DownloadEntity) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val s = app.surahs.get(e.surahId) ?: return
    val rec = catalog?.recordings?.get(e.recordingId)
    val reciter = rec?.let { catalog?.byId?.get(it.reciterId) }
    val arabic = isArabicUi()
    val t = e.track
    val pct = if (e.totalBytes > 0) (e.downloadedBytes * 100 / e.totalBytes).toInt() else 0
    Column(Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.xxs, top = 8.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (arabic) s.nameArabic else s.nameSimple, style = MaterialTheme.typography.titleMedium)
                val status = when (e.status) {
                    DownloadStatus.Queued -> stringResource(R.string.dl_waiting)
                    DownloadStatus.Running -> if (e.totalBytes > 0) "$pct% · ${formatBytes(e.downloadedBytes)} / ${formatBytes(e.totalBytes)}" else stringResource(R.string.dl_starting)
                    DownloadStatus.Paused -> stringResource(R.string.dl_paused, pct)
                    DownloadStatus.Failed -> stringResource(R.string.dl_failed)
                    DownloadStatus.Completed -> ""
                }
                Text(listOfNotNull(reciter?.name(arabic), status).joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                    color = if (e.status == DownloadStatus.Failed) MaterialTheme.colorScheme.error else Rehla.colors.textSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            when (e.status) {
                DownloadStatus.Running, DownloadStatus.Queued ->
                    IconButton(onClick = { app.pauseDownload(t) }) { Icon(Icons.Rounded.Pause, stringResource(R.string.cd_pause_download)) }
                DownloadStatus.Paused ->
                    IconButton(onClick = { app.resumeDownload(t) }) { Icon(Icons.Rounded.PlayArrow, stringResource(R.string.cd_resume_download)) }
                DownloadStatus.Failed ->
                    IconButton(onClick = { app.resumeDownload(t) }) { Icon(Icons.Rounded.Refresh, stringResource(R.string.cd_retry_download)) }
                else -> Unit
            }
            IconButton(onClick = { app.removeDownloads(listOf(t)) }) { Icon(Icons.Rounded.Close, stringResource(R.string.action_cancel_download)) }
        }
        if (e.status == DownloadStatus.Running || e.status == DownloadStatus.Paused) {
            LinearProgressIndicator(
                progress = { if (e.totalBytes > 0) e.downloadedBytes.toFloat() / e.totalBytes else 0f },
                modifier = Modifier.fillMaxWidth().padding(end = Space.m, top = 4.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                color = if (e.status == DownloadStatus.Paused) Rehla.colors.textTertiary else MaterialTheme.colorScheme.primary,
                trackColor = Rehla.colors.hairline, drawStopIndicator = {},
            )
        } else if (e.status == DownloadStatus.Queued) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(end = Space.m, top = 4.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), trackColor = Rehla.colors.hairline)
        }
    }
}
