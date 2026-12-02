package app.rehla.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import app.rehla.R
import app.rehla.core.designsystem.AmiriQuran
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.BrandLockup
import app.rehla.core.designsystem.PlayPauseIcon
import app.rehla.core.designsystem.pressable
import app.rehla.core.designsystem.rememberHaptics
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import app.rehla.core.designsystem.Space
import app.rehla.data.model.Reciter
import app.rehla.data.model.Track
import app.rehla.data.repo.Collection
import app.rehla.data.repo.CatalogStatus
import app.rehla.data.repo.Curation
import app.rehla.data.repo.reciters
import app.rehla.prayer.PrayerNotificationScheduler
import app.rehla.ui.LocalApp
import app.rehla.ui.common.ErrorState
import app.rehla.ui.common.Placeholder
import app.rehla.ui.common.ReciterAvatar
import app.rehla.ui.common.SectionHeader
import app.rehla.ui.common.TrackActionsSheet
import app.rehla.ui.common.formatDuration
import app.rehla.ui.common.isArabicUi
import app.rehla.ui.common.recordingLabel
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.ui.res.pluralStringResource
import app.rehla.core.designsystem.Radius
import app.rehla.core.artwork.CollectionArt
import app.rehla.core.artwork.CollectionMotif
import app.rehla.core.artwork.PlaylistArt
import app.rehla.core.artwork.ReadAlongArt
import app.rehla.core.designsystem.LogoArabic
import app.rehla.ui.prayer.hijriText
import app.rehla.ui.prayer.formatTime
import app.rehla.ui.library.LibraryEntry
import app.rehla.ui.AppViewModel
import app.rehla.core.designsystem.RehlaType
import app.rehla.core.designsystem.Size
import app.rehla.data.model.RecitationStyle
import app.rehla.data.model.Revelation
import app.rehla.ui.common.FilterPill
import app.rehla.ui.common.SurahNumber
import app.rehla.ui.common.SurahRow
import app.rehla.ui.explore.ReciterListRow
import app.rehla.ui.explore.collectionTitle
import app.rehla.ui.explore.collectionDescription
import app.rehla.ui.library.TrackRow
import app.rehla.quran.QuranRepository

enum class HomeCategory(val label: Int) {
    All(R.string.cat_all), Surahs(R.string.tab_surahs), Reciters(R.string.tab_reciters),
    Collections(R.string.cat_collections), Playlists(R.string.cat_playlists), Juz(R.string.cat_juz), Recent(R.string.home_recently_played),
}

/** Editorial list of Surahs many people return to; not a popularity ranking. */
val WellLovedSurahs = listOf(18, 36, 55, 67, 56, 1, 19, 12, 2, 112)

@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    onOpenSettings: () -> Unit,
    onOpenReciter: (String) -> Unit,
    onOpenSurah: (Int) -> Unit,
    onOpenCollection: (Collection) -> Unit,
    onOpenPrayer: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenReader: (Int, Int) -> Unit = { _, _ -> },
    onOpenFavourites: () -> Unit = {},
    onOpenPlaylist: (Long) -> Unit = {},
    initialCategory: HomeCategory = HomeCategory.All,
    vm: HomeViewModel = hiltViewModel(),
) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val status by app.catalogStatus.collectAsState()
    val favIds by app.favoriteReciters.collectAsState()
    val favSurahs by app.favoriteSurahs.collectAsState()
    val player by app.playerState.collectAsState()
    val playlists by app.playlists.collectAsState()
    val last by vm.lastProgress.collectAsState()
    val recent by vm.recent.collectAsState()
    val today by vm.today.collectAsState()
    val settings by app.settings.collectAsState()
    val arabic = isArabicUi()
    var sheetFor by remember { mutableStateOf<Track?>(null) }
    var category by rememberSaveable { mutableStateOf(initialCategory) }

    val reciters = catalog?.reciters.orEmpty()
    val favorites = favIds.mapNotNull { catalog?.byId?.get(it) }
    val featured = remember(reciters) { Curation.match(reciters, Curation.featured) }
    val day = LocalDate.now().dayOfYear

    LazyColumn(contentPadding = contentPadding) {
        item(key = "header") {
            Header(settings?.userName.orEmpty(), today, onOpenSettings, onOpenPrayer, onOpenExplore, onOpenFavourites)
        }
        item(key = "chips") {
            LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.xs),
                modifier = Modifier.padding(top = Space.xs, bottom = Space.m)) {
                items(HomeCategory.entries) { c -> FilterPill(stringResource(c.label), c == category, { category = c }) }
            }
        }

        when (category) {
            HomeCategory.All -> {
                item(key = "featured") {
                    val items = featuredItems(featured, favIds, favSurahs, day)
                    FeaturedCarousel(
                        items,
                        onOpen = { f -> openFeatured(f, onOpenSurah, onOpenReciter, onOpenCollection, onOpenReader, settings?.reader?.lastSurah) },
                        onPlay = { f -> playFeatured(app, f) },
                        onFavourite = { f ->
                            when (f) {
                                is Featured.SurahOfDay -> app.toggleFavoriteSurah(f.surahId)
                                is Featured.ReciterSpot -> app.toggleFavoriteReciter(f.reciter.id)
                                else -> Unit
                            }
                        },
                        favouriteLabel = stringResource(R.string.action_favourite) to stringResource(R.string.action_unfavourite),
                    )
                }

                item(key = "quick") {
                    QuickAccessGrid(
                        recent = recent, current = player.current,
                        lastProgress = last, readingSurah = settings?.reader?.lastSurah, readingVerse = settings?.reader?.lastVerse ?: 1,
                        onPlay = { app.play(listOf(it), resume = true) }, onRead = onOpenReader, onOpenSurah = onOpenSurah,
                        onLongClick = { sheetFor = it },
                    )
                }

                if (catalog == null || (reciters.isEmpty() && status is CatalogStatus.Refreshing)) {
                    item(key = "loading") { ReciterRowPlaceholder() }
                } else if (reciters.isEmpty()) {
                    item(key = "error") { ErrorState(stringResource(R.string.catalog_unavailable_body), onRetry = { app.refreshCatalog() }) }
                }

                if (featured.isNotEmpty()) {
                    item(key = "featured-h") {
                        SectionHeader(stringResource(R.string.collection_featured), action = stringResource(R.string.see_all),
                            onAction = { onOpenCollection(Collection.Featured) })
                    }
                    item(key = "featured-r") { ReciterRow(featured.filter { it.id !in favIds }.ifEmpty { featured }, onOpenReciter) }
                }

                item(key = "loved-h") { SectionHeader(stringResource(R.string.home_well_loved)) }
                item(key = "loved") {
                    LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        items(WellLovedSurahs) { id -> SurahTile(id) { onOpenSurah(id) } }
                    }
                }

                if (reciters.isNotEmpty()) {
                    item(key = "collections-h") {
                        SectionHeader(stringResource(R.string.home_collections), action = stringResource(R.string.see_all),
                            onAction = { category = HomeCategory.Collections })
                    }
                    item(key = "collections") {
                        LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            items(visibleCollections(reciters)) { c -> CollectionCard(c, reciters) { onOpenCollection(c) } }
                        }
                    }
                }

                val recommended = recommendations(featured, recent, day)
                if (recommended.isNotEmpty()) {
                    item(key = "rec-h") { SectionHeader(stringResource(R.string.home_recommended)) }
                    item(key = "rec") { CompactRowGrid(recommended, { i -> app.play(recommended, i) }, { sheetFor = it }) }
                }

                if (playlists.isNotEmpty()) {
                    item(key = "pl-h") {
                        SectionHeader(stringResource(R.string.playlists), action = stringResource(R.string.see_all),
                            onAction = { category = HomeCategory.Playlists })
                    }
                    item(key = "pl") {
                        LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            items(playlists, key = { it.id }) { p -> PlaylistCard(p.name, p.id.toInt()) { onOpenPlaylist(p.id) } }
                        }
                    }
                }

                if (favorites.isNotEmpty()) {
                    item(key = "fav-h") { SectionHeader(stringResource(R.string.home_your_reciters)) }
                    item(key = "fav") { ReciterRow(favorites, onOpenReciter) }
                }
            }

            HomeCategory.Surahs -> items(app.surahs.all, key = { "s${it.id}" }) { s -> SurahRow(s, onClick = { onOpenSurah(s.id) }) }

            HomeCategory.Reciters -> {
                if (featured.isNotEmpty()) {
                    item(key = "rf-h") { SectionHeader(stringResource(R.string.collection_featured)) }
                    item(key = "rf") { ReciterRow(featured, onOpenReciter) }
                }
                item(key = "ra-h") { SectionHeader(pluralStringResource(R.plurals.reciters, reciters.size, reciters.size)) }
                items(reciters, key = { "r${it.id}" }) { r -> ReciterListRow(r) { onOpenReciter(r.id) } }
            }

            HomeCategory.Collections -> items(visibleCollections(reciters) + Collection.Featured, key = { "c${it.name}" }) { c ->
                CollectionWideCard(c, reciters) { onOpenCollection(c) }
            }

            HomeCategory.Playlists -> {
                if (playlists.isEmpty()) item(key = "pl-empty") {
                    EmptyStateText(stringResource(R.string.playlists_empty))
                }
                items(playlists, key = { "p${it.id}" }) { p ->
                    LibraryEntry(Icons.AutoMirrored.Rounded.QueueMusic, p.name, "") { onOpenPlaylist(p.id) }
                }
            }

            HomeCategory.Juz -> items(app.surahs.juz, key = { "j${it.juz}" }) { j -> JuzRow(j) { onOpenReader(j.surah, j.verse) } }

            HomeCategory.Recent -> {
                if (recent.isEmpty()) item(key = "rc-empty") { EmptyStateText(stringResource(R.string.history_empty)) }
                items(recent, key = { "rc" + it.key }) { t -> TrackRow(t, onClick = { app.play(listOf(t), resume = true) }, onLongClick = { sheetFor = t }) }
            }
        }
        item(key = "end") { Spacer(Modifier.height(Space.l)) }
    }
    sheetFor?.let { TrackActionsSheet(it, onDismiss = { sheetFor = null }, onOpenReciter = onOpenReciter) }
}

@Composable
private fun EmptyStateText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary,
        modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.l))
}

@Composable
private fun featuredItems(featured: List<Reciter>, favIds: Set<String>, favSurahs: Set<Int>, day: Int): List<Featured> {
    val app = LocalApp.current
    val arabic = isArabicUi()
    val now = LocalDate.now()
    val hour = LocalTime.now().hour
    val surahId = when {
        now.dayOfWeek == DayOfWeek.FRIDAY -> 18
        hour >= 20 || hour < 3 -> 67
        else -> WellLovedSurahs[day % WellLovedSurahs.size]
    }
    val surah = app.surahs.get(surahId)!!
    val out = mutableListOf<Featured>()
    out += Featured.SurahOfDay(
        surahId, surah.nameArabic, surah.revelation == Revelation.Makkah,
        title = if (arabic) surah.nameArabic else surah.nameSimple,
        subtitle = stringResource(when {
            now.dayOfWeek == DayOfWeek.FRIDAY -> R.string.daily_kahf_body
            hour >= 20 || hour < 3 -> R.string.daily_mulk_body
            else -> R.string.featured_surah_body
        }),
        meta = stringResource(R.string.featured_surah_meta),
        favourite = surahId in favSurahs,
    )
    val pool = featured.filter { it.id !in favIds }.ifEmpty { featured }
    pool.getOrNull(day % pool.size.coerceAtLeast(1))?.let { r ->
        out += Featured.ReciterSpot(r, r.name(arabic), recordingLabel(r.recordings.first()), stringResource(R.string.featured_reciter_meta), r.id in favIds)
    }
    val imams = Collection.Haramain.reciters(LocalApp.current.catalog.collectAsState().value?.reciters.orEmpty())
    if (imams.size >= 3) {
        out += Featured.Imams(imams, stringResource(R.string.collection_haramain), pluralStringResource(R.plurals.reciters, imams.size, imams.size),
            stringResource(R.string.featured_collection_meta))
    }
    out += Featured.ReadAlong(QuranRepository.forDisplay("ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَـٰلَمِينَ"), stringResource(R.string.featured_read_title),
        stringResource(R.string.featured_read_body), stringResource(R.string.featured_read_meta))
    out += Featured.JuzAmma(stringResource(R.string.collection_short_surahs), stringResource(R.string.collection_short_surahs_desc),
        stringResource(R.string.featured_collection_meta))
    return out
}

private fun openFeatured(
    f: Featured, onOpenSurah: (Int) -> Unit, onOpenReciter: (String) -> Unit, onOpenCollection: (Collection) -> Unit,
    onOpenReader: (Int, Int) -> Unit, lastSurah: Int?,
) = when (f) {
    is Featured.SurahOfDay -> onOpenSurah(f.surahId)
    is Featured.ReciterSpot -> onOpenReciter(f.reciter.id)
    is Featured.Imams -> onOpenCollection(Collection.Haramain)
    is Featured.ReadAlong -> onOpenReader(lastSurah ?: 18, 0)
    is Featured.JuzAmma -> onOpenCollection(Collection.ShortSurahs)
}

private fun playFeatured(app: AppViewModel, f: Featured) {
    when (f) {
        is Featured.SurahOfDay -> app.playSurah(f.surahId)
        is Featured.ReciterSpot -> f.reciter.recordings.first().let { rec -> app.play(rec.surahs.map { Track(rec.id, it) }) }
        // Al-Fatihah by each imam, one after another.
        is Featured.Imams -> app.play(f.reciters.mapNotNull { r -> r.recordings.firstOrNull { it.has(1) }?.let { Track(it.id, 1) } })
        is Featured.ReadAlong -> app.playSurah(1)
        is Featured.JuzAmma -> app.preferredRecording(114)?.let { rec -> app.play(Curation.shortSurahs.filter { rec.has(it) }.map { Track(rec.id, it) }) }
    }
}

/** Featured reciters × well-loved Surahs, rotated by day, skipping what was just played. */
private fun recommendations(featured: List<Reciter>, recent: List<Track>, day: Int): List<Track> {
    if (featured.isEmpty()) return emptyList()
    val played = recent.toSet()
    val out = LinkedHashSet<Track>()
    var k = 0
    while (out.size < 9 && k < 60) {
        val r = featured[(day + k) % featured.size]
        val s = WellLovedSurahs[(day * 3 + k * 7) % WellLovedSurahs.size]
        r.recordings.firstOrNull { it.has(s) }?.let { rec -> Track(rec.id, s).takeIf { it !in played }?.let(out::add) }
        k++
    }
    return out.toList()
}

fun visibleCollections(reciters: List<Reciter>) = listOf(
    Collection.Haramain, Collection.Classical, Collection.Mujawwad, Collection.Muallim,
    Collection.Complete, Collection.OtherRiwayat, Collection.ShortSurahs,
).filter { it == Collection.ShortSurahs || it.reciters(reciters).isNotEmpty() }

@Composable
private fun Header(name: String, today: TodayInfo?, onOpenSettings: () -> Unit, onOpenPrayer: () -> Unit, onSearch: () -> Unit, onFavourites: () -> Unit) {
    val next = today?.next
    val context = androidx.compose.ui.platform.LocalContext.current
    Row(
        Modifier.statusBarsPadding().padding(start = Space.gutter, end = Space.xs, top = Space.xs).height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Avatar: the user's initial, or the Rehla wordmark when no name is set. Opens settings.
        Surface(onClick = onOpenSettings, shape = CircleShape, color = Rehla.colors.highlight, modifier = Modifier.size(40.dp)) {
            Box(contentAlignment = Alignment.Center) {
                if (name.isNotBlank()) Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                else LogoArabic(14.dp)
            }
        }
        Spacer(Modifier.width(Space.s))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.greeting_salam), style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textSecondary, maxLines = 1)
            Text(name.ifBlank { stringResource(R.string.greeting_welcome) }, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        // Next prayer as a compact pill; the full schedule is one tap away.
        if (next != null) {
            val time = formatTime(next.at, false, context.resources.configuration.locales[0])
            Surface(onClick = onOpenPrayer, shape = Radius.pill, color = Rehla.colors.card, border = androidx.compose.foundation.BorderStroke(1.dp, Rehla.colors.border)) {
                Text(stringResource(PrayerNotificationScheduler.prayerLabel(next.prayer)) + " " + time,
                    style = MaterialTheme.typography.labelMedium, color = Rehla.colors.accent, maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
        IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, stringResource(R.string.cd_search)) }
        IconButton(onClick = onFavourites) { Icon(Icons.Rounded.FavoriteBorder, stringResource(R.string.cd_favourites)) }
    }
}

@Composable
private fun SurahTile(id: Int, onClick: () -> Unit) {
    val app = LocalApp.current
    val s = app.surahs.get(id) ?: return
    val arabic = isArabicUi()
    Column(Modifier.width(132.dp).clip(Radius.s).pressable(onClick = onClick)) {
        SurahArtwork(id, Modifier.size(132.dp), nameSize = 28, showNumber = true)
        Spacer(Modifier.height(Space.xs))
        Text(if (arabic) s.nameArabic else s.nameSimple, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        Text(if (arabic) pluralStringResource(R.plurals.verses, s.versesCount, s.versesCount) else s.nameTranslated,
            style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary, maxLines = 1)
    }
}

fun collectionMotif(c: Collection) = when (c) {
    Collection.Haramain -> CollectionMotif.Arcade
    Collection.Classical -> CollectionMotif.Grooves
    Collection.Mujawwad -> CollectionMotif.Ribbons
    Collection.Muallim -> CollectionMotif.Ruled
    Collection.Complete -> CollectionMotif.Juz
    Collection.OtherRiwayat -> CollectionMotif.Interlace
    Collection.ShortSurahs -> CollectionMotif.Stars
    Collection.Featured -> CollectionMotif.Mihrab
}

/** Square collection cover with title and count beneath, like an album. */
@Composable
fun CollectionCard(c: Collection, reciters: List<Reciter>, onClick: () -> Unit) {
    val count = if (c == Collection.ShortSurahs) Curation.shortSurahs.size else c.reciters(reciters).size
    Column(Modifier.width(140.dp).clip(Radius.s).pressable(onClick = onClick)) {
        CollectionArt(collectionMotif(c), c.ordinal + 1, Modifier.size(140.dp).clip(Radius.s))
        Spacer(Modifier.height(Space.xs))
        Text(stringResource(collectionTitle(c)), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            if (c == Collection.ShortSurahs) pluralStringResource(R.plurals.surahs, count, count) else pluralStringResource(R.plurals.reciters, count, count),
            style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
        )
    }
}

@Composable
private fun CollectionWideCard(c: Collection, reciters: List<Reciter>, onClick: () -> Unit) {
    val count = if (c == Collection.ShortSurahs) Curation.shortSurahs.size else c.reciters(reciters).size
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = 6.dp).clip(Radius.m)
            .pressable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CollectionArt(collectionMotif(c), c.ordinal + 1, Modifier.size(88.dp).clip(Radius.s))
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
        Text(stringResource(collectionTitle(c)), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(collectionDescription(c)), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
            modifier = Modifier.padding(top = 2.dp))
        Text(
            if (c == Collection.ShortSurahs) pluralStringResource(R.plurals.surahs, count, count) else pluralStringResource(R.plurals.reciters, count, count),
            style = MaterialTheme.typography.labelMedium, color = Rehla.colors.accent, modifier = Modifier.padding(top = Space.xs),
        )
        }
    }
}

@Composable
private fun PlaylistCard(name: String, seed: Int, onClick: () -> Unit) {
    val app = LocalApp.current
    val items by app.playlistSurahs(seed.toLong()).collectAsState(initial = emptyList())
    Column(Modifier.width(132.dp).clip(Radius.s).pressable(onClick = onClick)) {
        PlaylistArt(items.map { id -> id to (app.surahs.get(id)?.revelation == Revelation.Makkah) }, seed, Modifier.size(132.dp).clip(Radius.s))
        Spacer(Modifier.height(Space.xs))
        Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ContinueCard(track: Track, positionMs: Long, durationMs: Long, playing: Boolean, onPlay: () -> Unit, onOpen: () -> Unit) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val surah = app.surahs.get(track.surahId) ?: return
    val rec = catalog?.recordings?.get(track.recordingId) ?: return
    val reciter = catalog?.byId?.get(rec.reciterId)
    val arabic = isArabicUi()
    val haptic = rememberHaptics()
    Surface(
        shape = MaterialTheme.shapes.large, color = Rehla.colors.playerSurface,
        modifier = Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.gutter, bottom = Space.s)
            .clip(MaterialTheme.shapes.large).pressable(onClick = onOpen),
    ) {
        Column(Modifier.padding(horizontal = Space.l, vertical = Space.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (arabic) surah.nameArabic else surah.nameSimple, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        reciter?.name(arabic).orEmpty(), style = MaterialTheme.typography.bodyMedium,
                        color = Rehla.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(surah.nameArabic, fontFamily = AmiriQuran, fontSize = 30.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f))
            }
            Spacer(Modifier.height(Space.m))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(onClick = { haptic(HapticFeedbackType.ContextClick); onPlay() }, shape = CircleShape, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        PlayPauseIcon(playing, stringResource(if (playing) R.string.cd_pause else R.string.cd_resume),
                            MaterialTheme.colorScheme.surface, 24.dp)
                    }
                }
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f)) {
                    LinearProgressIndicator(
                        progress = { if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f },
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        color = MaterialTheme.colorScheme.primary, trackColor = Rehla.colors.hairline, drawStopIndicator = {},
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (durationMs > 0) stringResource(R.string.time_left, formatDuration(durationMs - positionMs))
                        else formatDuration(positionMs),
                        style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueReading(surahId: Int, verse: Int, onClick: () -> Unit) {
    val app = LocalApp.current
    val surah = app.surahs.get(surahId) ?: return
    val arabic = isArabicUi()
    Surface(
        onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.gutter, bottom = Space.s),
    ) {
        Row(Modifier.padding(horizontal = Space.m, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = Rehla.colors.accent)
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.home_continue_reading), style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textTertiary)
                Text(stringResource(R.string.surah_verse, if (arabic) surah.nameArabic else surah.nameSimple, verse), style = MaterialTheme.typography.titleMedium)
            }
            Text(surah.nameArabic, fontFamily = AmiriQuran, fontSize = 22.sp, color = Rehla.colors.textSecondary)
        }
    }
}

@Composable
fun ReciterRow(reciters: List<Reciter>, onOpen: (String) -> Unit) {
    val arabic = isArabicUi()
    LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        items(reciters, key = { it.id }) { r ->
            Column(
                Modifier.width(80.dp).clip(MaterialTheme.shapes.medium).pressable { onOpen(r.id) }.padding(vertical = Space.xxs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ReciterAvatar(r, 72.dp)
                Spacer(Modifier.height(Space.xs))
                Text(r.name(arabic), style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
private fun ReciterRowPlaceholder() {
    Row(Modifier.padding(horizontal = Space.gutter, vertical = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        repeat(4) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Placeholder(Modifier.size(96.dp), CircleShape)
                Spacer(Modifier.height(Space.xs))
                Placeholder(Modifier.width(72.dp).height(12.dp))
            }
        }
    }
}


/**
 * Quick access: up to six compact tiles for picking up where you left off.
 * The track already in the mini-player is left out, so the two never compete.
 */
@Composable
private fun QuickAccessGrid(
    recent: List<Track>, current: Track?, lastProgress: app.rehla.data.local.ProgressEntity?,
    readingSurah: Int?, readingVerse: Int,
    onPlay: (Track) -> Unit, onRead: (Int, Int) -> Unit, onOpenSurah: (Int) -> Unit, onLongClick: (Track) -> Unit,
) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val arabic = isArabicUi()
    data class Tile(val key: String, val surah: Int, val title: String, val subtitle: String, val progress: Float?, val reading: Boolean, val track: Track?)
    val tiles = buildList {
        if (readingSurah != null) app.surahs.get(readingSurah)?.let { s ->
            add(Tile("read", s.id, if (arabic) s.nameArabic else s.nameSimple, stringResource(R.string.quick_reading, readingVerse), null, true, null))
        }
        val tracks = recent.filter { it != current }
        val src = tracks.ifEmpty { WellLovedSurahs.take(6).mapNotNull { id -> app.preferredRecording(id)?.let { Track(it.id, id) } } }
        src.forEach { t ->
            val s = app.surahs.get(t.surahId) ?: return@forEach
            val reciter = catalog?.recordings?.get(t.recordingId)?.let { catalog?.byId?.get(it.reciterId) }
            val p = lastProgress?.takeIf { it.recordingId == t.recordingId && it.surahId == t.surahId && it.durationMs > 0 }
                ?.let { (it.positionMs.toFloat() / it.durationMs).coerceIn(0f, 1f) }
            add(Tile(t.key, s.id, if (arabic) s.nameArabic else s.nameSimple, reciter?.name(arabic).orEmpty(), p, false, t))
        }
    }.take(6).let { if (it.size > 1 && it.size % 2 == 1) it.dropLast(1) else it } // keep the grid even
    if (tiles.isEmpty()) return
    Column(Modifier.padding(horizontal = Space.gutter).padding(top = Space.m), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                row.forEach { t ->
                    Surface(shape = Radius.xs, color = Rehla.colors.card,
                        modifier = Modifier.weight(1f).height(56.dp).clip(Radius.xs)
                            .pressable(onLongClick = t.track?.let { { onLongClick(it) } }) {
                                if (t.reading) onRead(t.surah, readingVerse) else t.track?.let(onPlay) ?: onOpenSurah(t.surah)
                            }) {
                        Box {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (t.reading) ReadAlongArt(t.surah, Modifier.size(56.dp))
                                else SurahArtwork(t.surah, Modifier.size(56.dp), nameSize = 13)
                                Column(Modifier.weight(1f).padding(horizontal = Space.s)) {
                                    Text(t.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(t.subtitle, style = MaterialTheme.typography.labelSmall, color = Rehla.colors.textSecondary, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (t.progress != null) Box(Modifier.align(Alignment.BottomStart).padding(start = 56.dp).fillMaxWidth().height(2.dp).background(Rehla.colors.border)) {
                                Box(Modifier.fillMaxWidth(t.progress).height(2.dp).background(Rehla.colors.playing))
                            }
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun JuzRow(j: app.rehla.data.repo.SurahRepository.Juz, onOpen: () -> Unit) {
    val app = LocalApp.current
    val arabic = isArabicUi()
    val s = app.surahs.get(j.surah) ?: return
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = Space.gutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SurahNumber(j.juz)
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.juz_n, j.juz), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.juz_starts, if (arabic) s.nameArabic else s.nameSimple, j.verse) + " · " +
                pluralStringResource(R.plurals.verses, j.verses, j.verses),
                style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary)
        }
        Text(s.nameArabic, style = RehlaType.surahNameSmall, color = Rehla.colors.textSecondary)
    }
}
