package app.rehla.ui.explore

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.model.RecitationStyle
import app.rehla.data.model.Reciter
import app.rehla.data.model.Surah
import app.rehla.data.repo.CatalogStatus
import app.rehla.data.repo.looseLatin
import app.rehla.data.repo.normalizedForSearch
import app.rehla.ui.LocalApp
import app.rehla.ui.common.EmptyState
import app.rehla.ui.common.ErrorState
import app.rehla.ui.common.FilterPill
import app.rehla.ui.common.PlaceholderList
import app.rehla.ui.common.ReciterAvatar
import app.rehla.ui.common.SectionHeader
import app.rehla.ui.common.SurahRow
import app.rehla.ui.common.isArabicUi

enum class ExploreTab { Surahs, Reciters }
enum class ReciterSort { Alphabetical, MostRecordings }

fun Surah.matches(q: String): Boolean {
    if (q.isBlank()) return true
    val n = q.normalizedForSearch()
    if (n.toIntOrNull() == id) return true
    val loose = q.looseLatin()
    return nameArabic.normalizedForSearch().contains(n) ||
        nameSimple.looseLatin().contains(loose) ||
        nameSimple.looseLatin().removePrefix("al").contains(loose.removePrefix("al")) ||
        nameTranslated.lowercase().contains(q.trim().lowercase())
}

fun Reciter.matches(q: String): Boolean {
    if (q.isBlank()) return true
    return nameAr.normalizedForSearch().contains(q.normalizedForSearch()) || nameEn.looseLatin().contains(q.looseLatin())
}

@Composable
fun ExploreScreen(
    contentPadding: PaddingValues,
    onOpenSurah: (Int) -> Unit,
    onOpenReciter: (String) -> Unit,
) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val status by app.catalogStatus.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(ExploreTab.Surahs) }
    var style by rememberSaveable { mutableStateOf<RecitationStyle?>(null) }
    var riwayah by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(ReciterSort.Alphabetical) }
    val arabic = isArabicUi()
    val focus = LocalFocusManager.current

    val surahs = app.surahs.all
    val reciters = catalog?.reciters.orEmpty()
    val riwayat = remember(reciters, arabic) {
        reciters.flatMap { it.recordings }.groupBy { it.riwayahKey }
            .map { (k, recs) -> k to (if (arabic) recs.first().riwayahAr else recs.first().riwayahEn) to recs.map { it.reciterId }.toSet().size }
            .sortedByDescending { it.second }.map { it.first }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding().padding(top = Space.m)) {
            Text(stringResource(R.string.nav_explore), style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(horizontal = Space.gutter))
            Spacer(Modifier.height(Space.m))
            TextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cd_clear_search))
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter),
            )
        }

        AnimatedContent(query.isBlank(), transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) }, label = "explore") { browsing ->
            if (!browsing) {
                SearchResults(query, surahs, reciters, contentPadding, onOpenSurah, onOpenReciter)
            } else {
                Column {
                    Row(Modifier.padding(horizontal = Space.gutter, vertical = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        FilterPill(stringResource(R.string.tab_surahs), tab == ExploreTab.Surahs, { tab = ExploreTab.Surahs })
                        FilterPill(stringResource(R.string.tab_reciters), tab == ExploreTab.Reciters, { tab = ExploreTab.Reciters })
                    }
                    when (tab) {
                        ExploreTab.Surahs -> LazyColumn(contentPadding = contentPadding) {
                            items(surahs, key = { it.id }) { s -> SurahRow(s, onClick = { onOpenSurah(s.id) }) }
                        }
                        ExploreTab.Reciters -> when {
                            catalog == null || (reciters.isEmpty() && status is CatalogStatus.Refreshing) -> PlaceholderList()
                            reciters.isEmpty() -> ErrorState(stringResource(R.string.catalog_unavailable_body), onRetry = { app.refreshCatalog() })
                            else -> {
                                val filtered = reciters
                                    .filter { r -> style == null || style in r.styles }
                                    .filter { r -> riwayah == null || riwayah in r.riwayat }
                                    .let { l ->
                                        when (sort) {
                                            ReciterSort.Alphabetical -> if (arabic) l.sortedBy { it.nameAr.ifBlank { it.nameEn } } else l
                                            ReciterSort.MostRecordings -> l.sortedByDescending { r -> r.recordings.sumOf { it.surahs.size } }
                                        }
                                    }
                                ReciterFilters(
                                    style, { style = it }, riwayah, { riwayah = it }, riwayat, sort, { sort = it }, filtered.size,
                                )
                                LazyColumn(contentPadding = contentPadding) {
                                    items(filtered, key = { it.id }) { r -> ReciterListRow(r) { onOpenReciter(r.id) } }
                                    if (filtered.isEmpty()) item {
                                        EmptyState(stringResource(R.string.no_reciters_match), action = stringResource(R.string.clear_filters),
                                            onAction = { style = null; riwayah = null })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReciterFilters(
    style: RecitationStyle?, onStyle: (RecitationStyle?) -> Unit,
    riwayah: String?, onRiwayah: (String?) -> Unit, riwayat: List<Pair<String, String>>,
    sort: ReciterSort, onSort: (ReciterSort) -> Unit, count: Int,
) {
    var riwayahMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        item { FilterPill(stringResource(R.string.filter_all_styles), style == null, { onStyle(null) }) }
        items(listOf(RecitationStyle.Murattal, RecitationStyle.Mujawwad, RecitationStyle.Muallim)) { s ->
            FilterPill(stringResource(styleLabel(s)), style == s, { onStyle(if (style == s) null else s) })
        }
        item {
            Box {
                FilterPill(
                    riwayat.firstOrNull { it.first == riwayah }?.second ?: stringResource(R.string.filter_riwayah),
                    riwayah != null, { riwayahMenu = true },
                )
                DropdownMenu(riwayahMenu, onDismissRequest = { riwayahMenu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.filter_all_riwayat)) }, onClick = { onRiwayah(null); riwayahMenu = false })
                    riwayat.forEach { (k, name) ->
                        DropdownMenuItem(text = { Text(name) }, onClick = { onRiwayah(k); riwayahMenu = false })
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.xxs, top = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(pluralStringResource(R.plurals.reciters, count, count), style = MaterialTheme.typography.labelMedium,
            color = Rehla.colors.textTertiary, modifier = Modifier.weight(1f))
        Box {
            Row(Modifier.clickable { sortMenu = true }.padding(Space.xs), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SwapVert, null, Modifier.size(18.dp), tint = Rehla.colors.textSecondary)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(if (sort == ReciterSort.Alphabetical) R.string.sort_alphabetical else R.string.sort_most_recordings),
                    style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textSecondary)
            }
            DropdownMenu(sortMenu, onDismissRequest = { sortMenu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.sort_alphabetical)) }, onClick = { onSort(ReciterSort.Alphabetical); sortMenu = false })
                DropdownMenuItem(text = { Text(stringResource(R.string.sort_most_recordings)) }, onClick = { onSort(ReciterSort.MostRecordings); sortMenu = false })
            }
        }
    }
}

fun styleLabel(s: RecitationStyle) = when (s) {
    RecitationStyle.Murattal -> R.string.style_murattal
    RecitationStyle.Mujawwad -> R.string.style_mujawwad
    RecitationStyle.Muallim -> R.string.style_muallim
    RecitationStyle.Other -> R.string.style_other
}

@Composable
fun ReciterListRow(r: Reciter, onClick: () -> Unit) {
    val arabic = isArabicUi()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Space.gutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReciterAvatar(r, 48.dp)
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(r.name(arabic), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val secondary = if (arabic) r.nameEn else r.nameAr
            val n = r.recordings.size
            Text(
                // Isolate the other-script name (U+2068…U+2069) so bidi reordering can't scramble the line.
                listOf(secondary.takeIf { it.isNotBlank() }?.let { "\u2068$it\u2069" }, pluralStringResource(R.plurals.recordings, n, n))
                    .filterNotNull().joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SearchResults(
    query: String, surahs: List<Surah>, reciters: List<Reciter>, contentPadding: PaddingValues,
    onOpenSurah: (Int) -> Unit, onOpenReciter: (String) -> Unit,
) {
    val s = remember(query) { surahs.filter { it.matches(query) } }
    val r = remember(query, reciters) { reciters.filter { it.matches(query) } }
    LazyColumn(contentPadding = contentPadding) {
        if (s.isEmpty() && r.isEmpty()) item { EmptyState(stringResource(R.string.no_results_title), stringResource(R.string.no_results_body, query)) }
        if (s.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.tab_surahs)) }
            items(s.take(30), key = { "s${it.id}" }) { SurahRow(it, onClick = { onOpenSurah(it.id) }) }
        }
        if (r.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.tab_reciters)) }
            items(r.take(50), key = { "r${it.id}" }) { ReciterListRow(it) { onOpenReciter(it.id) } }
        }
    }
}
