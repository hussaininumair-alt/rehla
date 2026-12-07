package app.rehla.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import app.rehla.R
import app.rehla.core.artwork.SurahArt
import app.rehla.core.designsystem.QuranTitle
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.RehlaPalette
import app.rehla.data.local.DownloadStatus
import app.rehla.data.model.Recording
import app.rehla.data.model.Reciter
import app.rehla.data.model.Revelation
import app.rehla.data.model.Track
import app.rehla.data.repo.Collection
import app.rehla.data.repo.Curation
import app.rehla.data.repo.reciters
import app.rehla.prayer.PrayerNotificationScheduler
import app.rehla.ui.LocalApp
import app.rehla.ui.common.ReciterAvatar
import app.rehla.ui.common.isArabicUi
import app.rehla.ui.common.recordingLabel
import app.rehla.ui.common.surahMeta
import app.rehla.ui.home.HomeViewModel
import app.rehla.ui.library.LibraryViewModel
import app.rehla.ui.prayer.PrayerViewModel
import app.rehla.ui.prayer.formatCountdown
import app.rehla.ui.prayer.formatTime
import app.rehla.ui.prayer.hijriText
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Gives the first control of a screen focus when it opens, so the remote always has a starting point. */
@Composable
private fun rememberInitialFocus(key: Any? = Unit): FocusRequester {
    val r = remember { FocusRequester() }
    LaunchedEffect(key) { runCatching { r.requestFocus() } }
    return r
}

@Composable
private fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
        modifier = modifier.padding(start = TvH, top = TvV, bottom = 6.dp))
}

/** Reciters ordered as the phone app does: favourites, then the curated featured list, then everyone else. */
private fun orderedReciters(all: List<Reciter>, favourites: Set<String>): List<Reciter> {
    val featured = Curation.match(all, Curation.featured)
    val fav = all.filter { it.id in favourites }
    return (fav + featured + all.sortedBy { it.nameEn }).distinctBy { it.id }
}

// ---------------------------------------------------------------- Home

@Composable
fun TvHomeScreen(nav: TvNav, vm: HomeViewModel = hiltViewModel()) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val last by vm.lastProgress.collectAsState()
    val recent by vm.recent.collectAsState()
    val today by vm.today.collectAsState()
    val favR by app.favoriteReciters.collectAsState()
    val favS by app.favoriteSurahs.collectAsState()
    val favT by app.favoriteTracks.collectAsState()
    val reciters = catalog?.reciters.orEmpty()
    val focus = rememberInitialFocus()

    val t_collection_classical = stringResource(R.string.collection_classical)
    val t_collection_featured = stringResource(R.string.collection_featured)
    val t_collection_haramain = stringResource(R.string.collection_haramain)
    val t_favourite_recitations = stringResource(R.string.favourite_recitations)
    val t_favourite_reciters = stringResource(R.string.favourite_reciters)
    val t_favourite_surahs = stringResource(R.string.favourite_surahs)
    val t_tv_recently_played = stringResource(R.string.tv_recently_played)
    val t_tv_short_surahs = stringResource(R.string.tv_short_surahs)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = TvV)) {
        item(key = "hero") {
            val resume = last?.let { Track(it.recordingId, it.surahId) }?.takeIf { catalog?.recordings?.containsKey(it.recordingId) == true }
            val dayId = LocalDate.now().dayOfYear % 114 + 1
            Hero(
                surahId = resume?.surahId ?: dayId,
                eyebrow = stringResource(if (resume != null) R.string.tv_continue_listening else R.string.tv_surah_of_the_day),
                reciterName = resume?.let { t -> catalog?.recordings?.get(t.recordingId)?.let { catalog?.byId?.get(it.reciterId)?.name(isArabicUi()) } },
                nextPrayer = today?.next?.let { stringResource(PrayerNotificationScheduler.prayerLabel(it.prayer)) + " · " +
                    formatTime(it.at, app.settings.value?.prayer?.use24h == true, LocalConfiguration.current.locales[0]) },
                primaryText = stringResource(if (resume != null) R.string.continue_label else R.string.tv_play),
                onPrimary = {
                    if (resume != null) app.play(listOf(resume), resume = true) else app.playSurah(dayId)
                    nav.go(TvRoute.Player)
                },
                secondaryText = stringResource(if (resume != null) R.string.tv_open_surah else R.string.choose_a_reciter),
                onSecondary = { nav.go(TvRoute.Surah(resume?.surahId ?: dayId)) },
                onPrayer = { nav.tab(TvRoute.Prayer) },
                focus = focus,
            )
        }
        tvRow(t_tv_recently_played, recent, key = { it.key }) { t ->
            TvTrackCard(t, onClick = { app.play(recent, recent.indexOf(t), resume = true); nav.go(TvRoute.Player) })
        }
        tvRow(t_collection_featured, Collection.Featured.reciters(reciters), key = { it.id }) { r ->
            TvReciterCard(r, onClick = { nav.go(TvRoute.Reciter(r.id)) })
        }
        tvRow(t_tv_short_surahs, Curation.shortSurahs.reversed(), key = { it }) { id ->
            TvSurahCard(id, onClick = { nav.go(TvRoute.Surah(id)) })
        }
        tvRow(t_collection_haramain, Collection.Haramain.reciters(reciters), key = { it.id }) { r ->
            TvReciterCard(r, onClick = { nav.go(TvRoute.Reciter(r.id)) })
        }
        tvRow(t_favourite_recitations, favT.toList(), key = { it.key }) { t ->
            val list = favT.toList()
            TvTrackCard(t, onClick = { app.play(list, list.indexOf(t)); nav.go(TvRoute.Player) })
        }
        tvRow(t_favourite_reciters, reciters.filter { it.id in favR }, key = { it.id }) { r ->
            TvReciterCard(r, onClick = { nav.go(TvRoute.Reciter(r.id)) })
        }
        tvRow(t_favourite_surahs, favS.sorted(), key = { it }) { id ->
            TvSurahCard(id, onClick = { nav.go(TvRoute.Surah(id)) })
        }
        tvRow(t_collection_classical, Collection.Classical.reciters(reciters), key = { it.id }) { r ->
            TvReciterCard(r, onClick = { nav.go(TvRoute.Reciter(r.id)) })
        }
    }
}

@Composable
private fun Hero(
    surahId: Int, eyebrow: String, reciterName: String?, nextPrayer: String?,
    primaryText: String, onPrimary: () -> Unit, secondaryText: String, onSecondary: () -> Unit,
    onPrayer: () -> Unit, focus: FocusRequester,
) {
    val app = LocalApp.current
    val s = app.surahs.get(surahId) ?: return
    val bg = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth().height(330.dp)) {
        // Wide artwork on the right, fading into the page like the phone's featured card.
        Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().aspectRatio(1.6f)) {
            SurahArt(s.id, s.revelation == Revelation.Makkah, Modifier.matchParentSize(), s.nameArabic, nameSize = 72)
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to bg, 0.45f to bg.copy(alpha = 0.35f), 1f to Color.Transparent)))
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.75f to Color.Transparent, 1f to bg)))
        Column(Modifier.padding(start = TvH, top = TvV).width(520.dp)) {
            if (nextPrayer != null) {
                Row(
                    Modifier.tvFocus(CircleShape, onPrayer).background(RehlaPalette.Plum, CircleShape).padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.next_prayer), style = MaterialTheme.typography.labelMedium, color = RehlaPalette.Pink)
                    Spacer(Modifier.width(8.dp))
                    Text(nextPrayer, style = MaterialTheme.typography.labelLarge, color = RehlaPalette.Blush)
                }
                Spacer(Modifier.height(26.dp))
            } else Spacer(Modifier.height(20.dp))
            Text(eyebrow.uppercase(), style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.5.sp), color = RehlaPalette.Pink)
            Spacer(Modifier.height(6.dp))
            Text(if (isArabicUi()) s.nameArabic else s.nameSimple, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                maxLines = 1)
            Text(listOfNotNull(surahMeta(s), reciterName).joinToString(" · "), style = MaterialTheme.typography.bodyLarge,
                color = Rehla.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                TvButton(primaryText, onPrimary, Modifier.focusRequester(focus), icon = Icons.Rounded.PlayArrow, primary = true)
                TvButton(secondaryText, onSecondary)
            }
        }
    }
}

// ---------------------------------------------------------------- All Surahs

@Composable
fun TvSurahsScreen(nav: TvNav) {
    val app = LocalApp.current
    var filter by rememberSaveable { mutableStateOf(0) }
    val list = app.surahs.all.filter {
        when (filter) { 1 -> it.revelation == Revelation.Makkah; 2 -> it.revelation == Revelation.Madinah; else -> true }
    }
    val focus = rememberInitialFocus()
    LazyVerticalGrid(
        GridCells.Adaptive(150.dp), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = TvH, end = TvH, bottom = TvV),
        horizontalArrangement = Arrangement.spacedBy(22.dp), verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text(stringResource(R.string.tv_all_surahs), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    modifier = Modifier.padding(top = TvV))
                Row(Modifier.padding(top = 10.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.focusRequester(focus)) { TvChip(stringResource(R.string.cat_all), filter == 0) { filter = 0 } }
                    TvChip(stringResource(R.string.surahs_makki), filter == 1) { filter = 1 }
                    TvChip(stringResource(R.string.surahs_madani), filter == 2) { filter = 2 }
                }
            }
        }
        items(list, key = { it.id }) { s -> TvSurahCard(s.id, onClick = { nav.go(TvRoute.Surah(s.id)) }, width = 150.dp) }
    }
}

// ---------------------------------------------------------------- All reciters

@Composable
fun TvRecitersScreen(nav: TvNav) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val fav by app.favoriteReciters.collectAsState()
    val list = remember(catalog, fav) { orderedReciters(catalog?.reciters.orEmpty(), fav) }
    val focus = rememberInitialFocus(list.isNotEmpty())
    LazyVerticalGrid(
        GridCells.Adaptive(150.dp), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = TvH, end = TvH, bottom = TvV),
        horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text(stringResource(R.string.tv_all_reciters), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    modifier = Modifier.padding(top = TvV))
                Text(if (list.isEmpty()) stringResource(R.string.tv_loading)
                    else androidx.compose.ui.res.pluralStringResource(R.plurals.reciters, list.size, list.size),
                    style = MaterialTheme.typography.bodyLarge, color = Rehla.colors.textSecondary, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        items(list, key = { it.id }) { r ->
            val m = if (r == list.first()) Modifier.focusRequester(focus) else Modifier
            Box(m) { TvReciterCard(r, onClick = { nav.go(TvRoute.Reciter(r.id)) }, size = 118.dp) }
        }
    }
}

// ---------------------------------------------------------------- Surah

@Composable
fun TvSurahScreen(surahId: Int, nav: TvNav) {
    val app = LocalApp.current
    val s = app.surahs.get(surahId) ?: return
    val catalog by app.catalog.collectAsState()
    val fav by app.favoriteReciters.collectAsState()
    val favS by app.favoriteSurahs.collectAsState()
    val settings by app.settings.collectAsState()
    val reciters = remember(catalog, fav, surahId) {
        orderedReciters(catalog?.reciters.orEmpty(), fav).filter { r -> r.recordings.any { it.has(surahId) } }
    }
    val focus = rememberInitialFocus()
    val arabic = isArabicUi()

    Row(Modifier.fillMaxSize().padding(start = TvH, top = TvV, end = TvH)) {
        Column(Modifier.width(340.dp)) {
            SurahArt(s.id, s.revelation == Revelation.Makkah, Modifier.size(220.dp),
                s.nameArabic, nameSize = 40, shape = RoundedCornerShape(18.dp))
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.surah_number, s.id).uppercase(), style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.5.sp),
                color = RehlaPalette.Pink)
            Text(if (arabic) s.nameArabic else s.nameSimple, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold))
            if (!arabic) Text(s.nameArabic, style = QuranTitle, color = Rehla.colors.textSecondary)
            Text(surahMeta(s), style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton(stringResource(R.string.tv_play), { app.playSurah(surahId); nav.go(TvRoute.Player) },
                    Modifier.focusRequester(focus), icon = Icons.Rounded.PlayArrow, primary = true)
                TvIconButton(if (surahId in favS) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(R.string.tv_favourite),
                    { app.toggleFavoriteSurah(surahId) }, size = 46.dp, active = surahId in favS)
            }
        }
        Spacer(Modifier.width(36.dp))
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(bottom = TvV), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Text(stringResource(R.string.tv_reciters_for_surah), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 10.dp))
                if (reciters.isEmpty()) Text(stringResource(R.string.tv_loading), color = Rehla.colors.textSecondary)
            }
            items(reciters, key = { it.id }) { r ->
                val rec = r.recordings.first { it.has(surahId) }
                ReciterLine(r, rec, isDefault = settings?.defaultRecordingId == rec.id) {
                    app.play(listOf(Track(rec.id, surahId))); nav.go(TvRoute.Player)
                }
            }
        }
    }
}

@Composable
private fun ReciterLine(r: Reciter, rec: Recording, isDefault: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().tvFocus(RoundedCornerShape(16.dp), onClick, scale = 1.02f)
            .background(Rehla.colors.card, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReciterAvatar(r, 48.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(r.name(isArabicUi()), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(recordingLabel(rec), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary, maxLines = 1)
        }
        if (isDefault) Text("✓", color = RehlaPalette.Pink, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(10.dp))
        Icon(Icons.Rounded.PlayArrow, null, tint = Rehla.colors.textSecondary)
    }
}

// ---------------------------------------------------------------- Reciter

@Composable
fun TvReciterScreen(reciterId: String, initialRecording: String?, nav: TvNav) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val fav by app.favoriteReciters.collectAsState()
    val r = catalog?.byId?.get(reciterId)
    if (r == null) {
        Text(stringResource(R.string.tv_loading), color = Rehla.colors.textSecondary, modifier = Modifier.padding(TvH))
        return
    }
    var recId by rememberSaveable(reciterId) { mutableStateOf(initialRecording?.takeIf { id -> r.recordings.any { it.id == id } } ?: r.recordings.first().id) }
    val rec = r.recordings.first { it.id == recId }
    val tracks = rec.surahs.sorted().map { Track(rec.id, it) }
    val focus = rememberInitialFocus()

    Row(Modifier.fillMaxSize().padding(start = TvH, top = TvV)) {
        Column(Modifier.width(320.dp)) {
            ReciterAvatar(r, 120.dp)
            Spacer(Modifier.height(18.dp))
            Text(r.name(isArabicUi()), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 2)
            if (!isArabicUi() && r.nameAr.isNotBlank()) Text(r.nameAr, style = MaterialTheme.typography.titleMedium, color = Rehla.colors.textSecondary)
            Text(surahCount(rec.surahs.size) + " · " + recordingLabel(rec), style = MaterialTheme.typography.bodyMedium,
                color = Rehla.colors.textSecondary, maxLines = 2)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TvButton(stringResource(R.string.tv_play_all), { app.play(tracks); nav.go(TvRoute.Player) }, Modifier.focusRequester(focus),
                    icon = Icons.Rounded.PlayArrow, primary = true)
                TvIconButton(Icons.Rounded.Shuffle, stringResource(R.string.shuffle), { app.play(tracks.shuffled()); nav.go(TvRoute.Player) }, size = 46.dp)
                TvIconButton(if (r.id in fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(R.string.tv_favourite),
                    { app.toggleFavoriteReciter(r.id) }, size = 46.dp, active = r.id in fav)
            }
            if (r.recordings.size > 1) {
                Spacer(Modifier.height(18.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(r.recordings, key = { it.id }) { x -> TvChip(recordingLabel(x), x.id == recId) { recId = x.id } }
                }
            }
        }
        Spacer(Modifier.width(30.dp))
        LazyVerticalGrid(
            GridCells.Adaptive(118.dp), Modifier.weight(1f).fillMaxHeight(),
            contentPadding = PaddingValues(end = TvH, bottom = TvV, top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(tracks, key = { it.key }) { t ->
                TvSurahCard(t.surahId, onClick = { app.play(tracks, tracks.indexOf(t)); nav.go(TvRoute.Player) }, width = 118.dp)
            }
        }
    }
}

// ---------------------------------------------------------------- Library

@Composable
fun TvLibraryScreen(nav: TvNav, vm: LibraryViewModel = hiltViewModel()) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val recent by vm.recent.collectAsState()
    val favR by app.favoriteReciters.collectAsState()
    val favS by app.favoriteSurahs.collectAsState()
    val favT by app.favoriteTracks.collectAsState()
    val downloads by app.downloads.collectAsState()
    val focus = rememberInitialFocus()
    val reciters = catalog?.reciters.orEmpty()
    val downloaded = downloads.values.filter { it.status == DownloadStatus.Completed }
        .map { Track(it.recordingId, it.surahId) }

    val t_downloaded = stringResource(R.string.downloaded)
    val t_favourite_recitations = stringResource(R.string.favourite_recitations)
    val t_favourite_reciters = stringResource(R.string.favourite_reciters)
    val t_favourite_surahs = stringResource(R.string.favourite_surahs)
    val t_tv_recently_played = stringResource(R.string.tv_recently_played)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = TvV)) {
        item {
            Row(Modifier.fillMaxWidth().padding(end = TvH), verticalAlignment = Alignment.Bottom) {
                ScreenTitle(stringResource(R.string.nav_library), Modifier.weight(1f))
                TvButton(stringResource(R.string.downloads_title), { nav.go(TvRoute.Downloads) }, Modifier.focusRequester(focus))
            }
        }
        tvRow(t_tv_recently_played, recent, key = { it.key }) { t ->
            TvTrackCard(t, onClick = { app.play(recent, recent.indexOf(t), resume = true); nav.go(TvRoute.Player) })
        }
        tvRow(t_favourite_recitations, favT.toList(), key = { it.key }) { t ->
            val list = favT.toList()
            TvTrackCard(t, onClick = { app.play(list, list.indexOf(t)); nav.go(TvRoute.Player) })
        }
        tvRow(t_favourite_reciters, reciters.filter { it.id in favR }, key = { it.id }) { r ->
            TvReciterCard(r, onClick = { nav.go(TvRoute.Reciter(r.id)) })
        }
        tvRow(t_favourite_surahs, favS.sorted(), key = { it }) { id ->
            TvSurahCard(id, onClick = { nav.go(TvRoute.Surah(id)) })
        }
        tvRow(t_downloaded, downloaded, key = { it.key }) { t ->
            TvTrackCard(t, onClick = { app.play(downloaded, downloaded.indexOf(t)); nav.go(TvRoute.Player) })
        }
        if (recent.isEmpty() && favT.isEmpty() && favR.isEmpty() && favS.isEmpty() && downloaded.isEmpty()) {
            item {
                Text(stringResource(R.string.tv_nothing_playing), style = MaterialTheme.typography.titleMedium, color = Rehla.colors.textSecondary,
                    modifier = Modifier.padding(start = TvH, top = 24.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- Prayer

@Composable
fun TvPrayerScreen(nav: TvNav, vm: PrayerViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsState()
    val s = ui ?: return
    val focus = rememberInitialFocus()
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxSize().padding(start = TvH, end = TvH, top = TvV)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.nav_prayer), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.weight(1f))
            TvButton(stringResource(R.string.tv_change_city), { nav.go(TvRoute.Location) }, Modifier.focusRequester(focus), icon = Icons.Rounded.LocationOn)
            Spacer(Modifier.width(12.dp))
            TvButton(stringResource(R.string.prayer_settings), { nav.go(TvRoute.PrayerSettings) }, icon = Icons.Rounded.Tune)
        }
        val location = s.settings.location
        if (location == null || s.today == null) {
            Spacer(Modifier.height(40.dp))
            Text(stringResource(R.string.prayer_no_location_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.location_rationale), style = MaterialTheme.typography.bodyLarge, color = Rehla.colors.textSecondary,
                modifier = Modifier.width(640.dp))
            return
        }
        val date = LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
        Text("${location.name} · $date · ${hijriText(s.hijri)}", style = MaterialTheme.typography.bodyLarge, color = Rehla.colors.textSecondary)
        Spacer(Modifier.height(26.dp))
        s.next?.let { (p, at) ->
            Column(Modifier.background(Rehla.colors.playerSurface, RoundedCornerShape(22.dp)).padding(horizontal = 28.dp, vertical = 20.dp)) {
                Text(stringResource(R.string.next_prayer).uppercase(), style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.5.sp),
                    color = RehlaPalette.Pink)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(stringResource(PrayerNotificationScheduler.prayerLabel(p)), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold))
                    Spacer(Modifier.width(18.dp))
                    Text(formatTime(at, s.settings.use24h, locale), style = MaterialTheme.typography.headlineMedium, color = Rehla.colors.textSecondary,
                        modifier = Modifier.padding(bottom = 4.dp))
                }
                Text(stringResource(R.string.starts_in, formatCountdown(Duration.between(s.now, at))), style = MaterialTheme.typography.titleMedium,
                    color = RehlaPalette.Blush)
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            s.today.times.forEach { (p, at) ->
                // Highlight only today's upcoming prayer (after Isha, the next one is tomorrow's Fajr).
                val next = s.next?.second == at
                Column(
                    Modifier.weight(1f).background(if (next) RehlaPalette.Plum else Rehla.colors.card, RoundedCornerShape(18.dp))
                        .padding(vertical = 18.dp, horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(PrayerNotificationScheduler.prayerLabel(p)), style = MaterialTheme.typography.titleSmall,
                        color = if (next) RehlaPalette.Pink else Rehla.colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Text(formatTime(at, s.settings.use24h, locale), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (next) RehlaPalette.Blush else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
