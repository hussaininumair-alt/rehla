package app.rehla.ui.explore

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rehla.R
import app.rehla.data.repo.Curation
import app.rehla.core.artwork.SurahArt
import app.rehla.core.designsystem.Radius
import app.rehla.core.designsystem.FavoriteButton
import app.rehla.core.designsystem.QuranLarge
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.model.Recording
import app.rehla.data.model.Reciter
import app.rehla.data.model.Revelation
import app.rehla.data.model.Track
import app.rehla.ui.LocalApp
import app.rehla.ui.common.BackTopBar
import app.rehla.ui.common.DownloadButton
import app.rehla.ui.common.EmptyState
import app.rehla.ui.common.PlaceholderList
import app.rehla.ui.common.PrimaryButton
import app.rehla.ui.common.SecondaryButton
import app.rehla.ui.common.ReciterAvatar
import app.rehla.ui.common.SectionHeader
import app.rehla.ui.common.TrackActionsSheet
import app.rehla.ui.common.isArabicUi
import app.rehla.ui.common.recordingLabel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SurahScreen(
    id: Int, contentPadding: PaddingValues, onBack: () -> Unit, onOpenReciter: (String) -> Unit,
    onRead: (Int) -> Unit = {},
) {
    val app = LocalApp.current
    val surah = app.surahs.get(id) ?: return
    val catalog by app.catalog.collectAsState()
    val favs by app.favoriteSurahs.collectAsState()
    val downloads by app.downloads.collectAsState()
    val player by app.playerState.collectAsState()
    val arabic = isArabicUi()
    var filter by rememberSaveable { mutableStateOf("") }
    var sheet by remember { mutableStateOf<Track?>(null) }

    val favReciters by app.favoriteReciters.collectAsState()
    // Your reciters first, then featured ones, then everyone else alphabetically.
    val available: List<Pair<Reciter, Recording>> = remember(catalog, id, favReciters) {
        val all = catalog?.reciters.orEmpty()
        val featured = Curation.match(all, Curation.featured).mapIndexed { i, r -> r.id to i }.toMap()
        all.flatMap { r -> r.recordings.filter { it.has(id) }.map { r to it } }
            .sortedWith(compareBy({ if (it.first.id in favReciters) 0 else if (it.first.id in featured) 1 else 2 }, { featured[it.first.id] ?: 0 }))
    }
    val shown = remember(available, filter) { available.filter { it.first.matches(filter) } }
    val preferred = remember(catalog, id) { app.preferredRecording(id) }

    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val scrolled by remember { androidx.compose.runtime.derivedStateOf { list.firstVisibleItemIndex > 0 } }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = if (isArabicUi()) surah.nameArabic else surah.nameSimple, onBack = onBack, scrolled = scrolled) {
            val fav = id in favs
            FavoriteButton(fav, { app.toggleFavoriteSurah(id) }, stringResource(if (fav) R.string.action_unfavourite else R.string.action_favourite))
        }
        LazyColumn(state = list, contentPadding = contentPadding) {
            item(key = "hero") {
                Column(Modifier.fillMaxWidth().padding(horizontal = Space.gutter), horizontalAlignment = Alignment.CenterHorizontally) {
                    SurahArt(surah.id, surah.revelation == Revelation.Makkah, Modifier.fillMaxWidth().height(200.dp),
                        name = surah.nameArabic, nameSize = 52, shape = Radius.l)
                    Spacer(Modifier.height(Space.m))
                    if (!arabic) {
                        Text(surah.nameSimple, style = MaterialTheme.typography.headlineMedium)
                        Text(surah.nameTranslated, style = MaterialTheme.typography.bodyLarge, color = Rehla.colors.textSecondary)
                    }
                    Spacer(Modifier.height(Space.s))
                    Text(
                        listOf(
                            stringResource(R.string.surah_number, surah.id),
                            stringResource(if (surah.revelation == Revelation.Makkah) R.string.makki else R.string.madani),
                            pluralStringResource(R.plurals.verses, surah.versesCount, surah.versesCount),
                        ).joinToString("  ·  "),
                        style = MaterialTheme.typography.labelLarge, color = Rehla.colors.textTertiary,
                    )
                    Spacer(Modifier.height(Space.l))
                    if (preferred != null) {
                        val reciter = catalog?.byId?.get(preferred.reciterId)
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            PrimaryButton(stringResource(R.string.action_play), onClick = { app.play(listOf(Track(preferred.id, id))) }, icon = Icons.Rounded.PlayArrow)
                            SecondaryButton(stringResource(R.string.action_read), { onRead(id) }, icon = Icons.AutoMirrored.Rounded.MenuBook)
                        }
                        Spacer(Modifier.height(Space.xs))
                        Text(reciter?.name(arabic).orEmpty(), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary)
                    }
                }
            }
            item(key = "h") {
                SectionHeader(stringResource(R.string.choose_a_reciter) + if (available.isNotEmpty()) "  ${available.size}" else "")
            }
            if (available.size > 8) item(key = "filter") {
                TextField(
                    value = filter, onValueChange = { filter = it }, singleLine = true,
                    placeholder = { Text(stringResource(R.string.filter_reciters_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = { if (filter.isNotEmpty()) IconButton({ filter = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.cd_clear_search)) } },
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.xs),
                )
            }
            when {
                catalog == null -> item { PlaceholderList(4) }
                available.isEmpty() -> item { EmptyState(stringResource(R.string.catalog_unavailable_title), stringResource(R.string.catalog_unavailable_body)) }
                else -> items(shown, key = { it.second.id }) { (r, rec) ->
                    val t = Track(rec.id, id)
                    val current = player.current == t
                    Row(
                        Modifier.fillMaxWidth()
                            .combinedClickable(onClick = { app.play(listOf(t)) }, onLongClick = { sheet = t })
                            .padding(start = Space.gutter, end = Space.xxs, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ReciterAvatar(r, 44.dp)
                        Spacer(Modifier.width(Space.m))
                        Column(Modifier.weight(1f)) {
                            Text(r.name(arabic), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            Text(recordingLabel(rec), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DownloadButton(
                            state = downloads[t.key], allowed = app.canDownload(rec.id),
                            onDownload = { app.download(listOf(t)) }, onPause = { app.pauseDownload(t) },
                            onResume = { app.resumeDownload(t) }, onRemove = { sheet = t },
                        )
                        IconButton(onClick = { sheet = t }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.cd_more), tint = Rehla.colors.textSecondary) }
                    }
                }
            }
        }
    }
    sheet?.let { TrackActionsSheet(it, onDismiss = { sheet = null }, onOpenReciter = onOpenReciter) }
}
