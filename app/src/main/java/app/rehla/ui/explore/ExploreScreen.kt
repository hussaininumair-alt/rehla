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
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import app.rehla.core.artwork.CollectionArt
import app.rehla.core.artwork.CollectionMotif
import app.rehla.core.artwork.ReciterArt
import app.rehla.core.artwork.SurahArt
import app.rehla.core.designsystem.Radius
import app.rehla.core.designsystem.RehlaPalette
import app.rehla.core.designsystem.pressable
import app.rehla.data.model.Revelation
import app.rehla.data.repo.Collection
import app.rehla.ui.home.CollectionCard
import app.rehla.ui.home.JuzRow
import app.rehla.ui.home.visibleCollections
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

enum class ExploreTab { Browse, Surahs, Reciters, Juz }
enum class SurahFilter { All, Makki, Madani }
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
    onOpenCollection: (Collection) -> Unit = {},
    onOpenReader: (Int, Int) -> Unit = { _, _ -> },
    initialTab: ExploreTab = ExploreTab.Browse,
) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val status by app.catalogStatus.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var surahFilter by rememberSaveable { mutableStateOf(SurahFilter.All) }
    var revelationOrder by rememberSaveable { mutableStateOf(false) }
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
                    LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.xs),
                        modifier = Modifier.padding(vertical = Space.s)) {
                        items(ExploreTab.entries) { t ->
                            FilterPill(stringResource(when (t) {
                                ExploreTab.Browse -> R.string.tab_browse; ExploreTab.Surahs -> R.string.tab_surahs
                                ExploreTab.Reciters -> R.string.tab_reciters; ExploreTab.Juz -> R.string.cat_juz
                            }), tab == t, { tab = t })
                        }
                    }
                    when (tab) {
                        ExploreTab.Browse -> BrowseView(contentPadding, reciters, onOpenSurah, onOpenCollection,
                            onBrowse = { t, f -> tab = t; if (f != null) surahFilter = f })
                        ExploreTab.Surahs -> LazyColumn(contentPadding = contentPadding) {
                            item {
                                Row(Modifier.padding(horizontal = Space.gutter).padding(bottom = Space.xs), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                                    SurahFilter.entries.forEach { f ->
                                        FilterPill(stringResource(when (f) { SurahFilter.All -> R.string.filter_all_styles; SurahFilter.Makki -> R.string.makki; SurahFilter.Madani -> R.string.madani }),
                                            surahFilter == f, { surahFilter = f })
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Row(Modifier.clickable { revelationOrder = !revelationOrder }.padding(Space.xs), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.SwapVert, null, Modifier.size(18.dp), tint = Rehla.colors.textSecondary)
                                        Text(stringResource(if (revelationOrder) R.string.order_revelation else R.string.order_mushaf),
                                            style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textSecondary)
                                    }
                                }
                            }
                            val shown = surahs.filter {
                                when (surahFilter) {
                                    SurahFilter.All -> true
                                    SurahFilter.Makki -> it.revelation == Revelation.Makkah
                                    SurahFilter.Madani -> it.revelation == Revelation.Madinah
                                }
                            }.let { l -> if (revelationOrder) l.sortedBy { it.revelationOrder } else l }
                            items(shown, key = { it.id }) { s -> SurahRow(s, onClick = { onOpenSurah(s.id) }) }
                        }
                        ExploreTab.Juz -> LazyColumn(contentPadding = contentPadding) {
                            items(app.surahs.juz, key = { it.juz }) { j -> JuzRow(j) { onOpenReader(j.surah, j.verse) } }
                        }
                        ExploreTab.Reciters -> when {
                            catalog == null || (reciters.isEmpty() && status is CatalogStatus.Refreshing) -> PlaceholderList()
                            reciters.isEmpty() -> ErrorState(stringResource(R.string.catalog_unavailable_body), onRetry = { app.refreshCatalog() })
                            else -> {
                                val filtered = remember(reciters, style, riwayah, sort, arabic) { reciters
                                    .filter { r -> style == null || style in r.styles }
                                    .filter { r -> riwayah == null || riwayah in r.riwayat }
                                    .let { l ->
                                        when (sort) {
                                            ReciterSort.Alphabetical -> if (arabic) l.sortedBy { it.nameAr.ifBlank { it.nameEn } } else l
                                            ReciterSort.MostRecordings -> l.sortedByDescending { r -> r.recordings.sumOf { it.surahs.size } }
                                        }
                                    } }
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

/** Discovery landing: artwork category cards, curated collections, and the start of the Surah list. */
@Composable
private fun BrowseView(
    contentPadding: PaddingValues, reciters: List<Reciter>,
    onOpenSurah: (Int) -> Unit, onOpenCollection: (Collection) -> Unit,
    onBrowse: (ExploreTab, SurahFilter?) -> Unit,
) {
    val app = LocalApp.current
    class Cat(val title: Int, val sub: String, val art: @Composable (Modifier) -> Unit, val go: () -> Unit)
    val makkiCount = app.surahs.all.count { it.revelation == Revelation.Makkah }
    val cats = listOf(
        Cat(R.string.tab_surahs, "114", { m -> SurahArt(18, true, m) }) { onBrowse(ExploreTab.Surahs, SurahFilter.All) },
        Cat(R.string.tab_reciters, reciters.size.toString(), { m -> ReciterArt(7, "ق", m, 30) }) { onBrowse(ExploreTab.Reciters, null) },
        Cat(R.string.cat_juz, "30", { m -> CollectionArt(CollectionMotif.Juz, 5, m) }) { onBrowse(ExploreTab.Juz, null) },
        Cat(R.string.collection_short_surahs, "37", { m -> CollectionArt(CollectionMotif.Stars, 7, m) }) { onOpenCollection(Collection.ShortSurahs) },
        Cat(R.string.surahs_makki, makkiCount.toString(), { m -> SurahArt(6, true, m) }) { onBrowse(ExploreTab.Surahs, SurahFilter.Makki) },
        Cat(R.string.surahs_madani, (114 - makkiCount).toString(), { m -> SurahArt(2, false, m) }) { onBrowse(ExploreTab.Surahs, SurahFilter.Madani) },
    )
    LazyColumn(contentPadding = contentPadding) {
        item {
            Column(Modifier.padding(horizontal = Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                cats.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        row.forEach { c ->
                            Box(Modifier.weight(1f).height(92.dp).clip(Radius.s).pressable(onClick = c.go)) {
                                c.art(Modifier.fillMaxSize())
                                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to RehlaPalette.Plum.copy(alpha = 0.75f), 1f to Color.Transparent)))
                                Column(Modifier.align(Alignment.BottomStart).padding(Space.s)) {
                                    Text(stringResource(c.title), style = MaterialTheme.typography.titleSmall, color = RehlaPalette.Blush)
                                    Text(c.sub, style = MaterialTheme.typography.labelSmall, color = RehlaPalette.Pink)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (reciters.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.home_collections)) }
            item {
                val collections = remember(reciters) { visibleCollections(reciters) }
                LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    items(collections) { c -> CollectionCard(c, reciters) { onOpenCollection(c) } }
                }
            }
        }
        item { SectionHeader(stringResource(R.string.tab_surahs), action = stringResource(R.string.see_all_114), onAction = { onBrowse(ExploreTab.Surahs, SurahFilter.All) }) }
        items(app.surahs.all.take(8), key = { "b${it.id}" }) { s -> SurahRow(s, onClick = { onOpenSurah(s.id) }) }
    }
}
