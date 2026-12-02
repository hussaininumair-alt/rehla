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
    vm: HomeViewModel = hiltViewModel(),
) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val status by app.catalogStatus.collectAsState()
    val favIds by app.favoriteReciters.collectAsState()
    val player by app.playerState.collectAsState()
    val last by vm.lastProgress.collectAsState()
    val recent by vm.recent.collectAsState()
    val today by vm.today.collectAsState()
    val settings by app.settings.collectAsState()
    val arabic = isArabicUi()
    var sheetFor by remember { mutableStateOf<Track?>(null) }

    val reciters = catalog?.reciters.orEmpty()
    val favorites = favIds.mapNotNull { catalog?.byId?.get(it) }
    val featured = remember(reciters) { Curation.match(reciters, Curation.featured) }

    LazyColumn(contentPadding = contentPadding) {
        item(key = "header") { Header(today, onOpenSettings, onOpenPrayer) }

        // Continue listening
        val cont = last?.let { Track(it.recordingId, it.surahId) }
        if (cont != null && catalog?.recordings?.containsKey(cont.recordingId) == true) {
            item(key = "continue") {
                val isCurrent = player.current == cont
                val pos = if (isCurrent) player.positionMs else last!!.positionMs
                val dur = if (isCurrent && player.durationMs > 0) player.durationMs else last!!.durationMs
                ContinueCard(
                    track = cont, positionMs = pos, durationMs = dur,
                    playing = isCurrent && player.isPlaying,
                    onPlay = { if (isCurrent) app.controller.togglePlay() else app.play(listOf(cont), resume = true) },
                    onOpen = { onOpenSurah(cont.surahId) },
                )
            }
        }

        settings?.reader?.lastSurah?.let { s ->
            item(key = "reading") { ContinueReading(s, settings!!.reader.lastVerse) { onOpenReader(s, settings!!.reader.lastVerse) } }
        }
        item(key = "daily") {
            DailySuggestion(hasContinue = cont != null, onOpenSurah = onOpenSurah, onPlaySurah = { app.playSurah(it) },
                featured = featured, favorites = favIds, onOpenReciter = onOpenReciter, onExplore = onOpenExplore)
        }

        if (catalog == null || (reciters.isEmpty() && status is CatalogStatus.Refreshing)) {
            item(key = "loading") { ReciterRowPlaceholder() }
        } else if (reciters.isEmpty()) {
            item(key = "error") {
                ErrorState(stringResource(R.string.catalog_unavailable_body), onRetry = { app.refreshCatalog() })
            }
        }

        if (favorites.isNotEmpty()) {
            item(key = "fav-h") { SectionHeader(stringResource(R.string.home_your_reciters)) }
            item(key = "fav") { ReciterRow(favorites, onOpenReciter) }
        }

        if (recent.isNotEmpty()) {
            item(key = "recent-h") { SectionHeader(stringResource(R.string.home_recently_played)) }
            item(key = "recent") {
                LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    items(recent, key = { it.key }) { t ->
                        RecentTile(t, onClick = { app.play(listOf(t), resume = true) }, onLongClick = { sheetFor = t })
                    }
                }
            }
        }

        if (reciters.isNotEmpty()) {
            item(key = "discover-h") { SectionHeader(stringResource(R.string.home_discover)) }
            item(key = "discover") { CollectionGrid(reciters, onOpenCollection) }
            if (featured.isNotEmpty()) {
                item(key = "featured-h") {
                    SectionHeader(stringResource(R.string.collection_featured), action = stringResource(R.string.see_all),
                        onAction = { onOpenCollection(Collection.Featured) })
                }
                item(key = "featured") { ReciterRow(featured.filter { it.id !in favIds }.ifEmpty { featured }, onOpenReciter) }
            }
        }
        item(key = "end") { Spacer(Modifier.height(Space.l)) }
    }
    sheetFor?.let { TrackActionsSheet(it, onDismiss = { sheetFor = null }, onOpenReciter = onOpenReciter) }
}

@Composable
private fun Header(today: TodayInfo?, onOpenSettings: () -> Unit, onOpenPrayer: () -> Unit) {
    val next = today?.next
    Column(Modifier.statusBarsPadding().padding(start = Space.gutter, end = Space.xs, top = Space.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            app.rehla.ui.onboarding.RehlaMark(Modifier.size(34.dp).padding(end = 2.dp), animate = false)
            Spacer(Modifier.width(Space.xs))
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_title), tint = Rehla.colors.textSecondary)
            }
        }
        val context = if (next != null) {
            val mins = Duration.between(Instant.now(), next.at).toMinutes().coerceAtLeast(0)
            val name = stringResource(PrayerNotificationScheduler.prayerLabel(next.prayer))
            if (mins < 60) stringResource(R.string.home_prayer_in_minutes, name, mins.toInt())
            else stringResource(R.string.home_prayer_in_hours, name, (mins / 60).toInt(), (mins % 60).toInt())
        } else stringResource(greeting())
        today?.let { Text(app.rehla.ui.prayer.hijriText(it.hijri), style = MaterialTheme.typography.labelMedium, color = Rehla.colors.accentGold,
            modifier = Modifier.padding(top = Space.xs)) }
        Text(
            context, style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary,
            modifier = if (next != null) Modifier.clickable(onClick = onOpenPrayer).padding(vertical = 2.dp) else Modifier,
        )
    }
}

private fun greeting(): Int {
    val h = LocalTime.now().hour
    return when (h) { in 4..11 -> R.string.greeting_morning; in 12..16 -> R.string.greeting_afternoon; else -> R.string.greeting_evening }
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.m)
            .clip(MaterialTheme.shapes.large).pressable(onClick = onOpen),
    ) {
        Column(Modifier.padding(Space.l)) {
            Text(stringResource(R.string.home_continue_listening), style = MaterialTheme.typography.labelMedium, color = Rehla.colors.accentGold)
            Spacer(Modifier.height(Space.s))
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
            Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = Rehla.colors.accentGold)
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
private fun DailySuggestion(
    hasContinue: Boolean, onOpenSurah: (Int) -> Unit, onPlaySurah: (Int) -> Unit,
    featured: List<Reciter>, favorites: Set<String>, onOpenReciter: (String) -> Unit, onExplore: () -> Unit,
) {
    val app = LocalApp.current
    val today = LocalDate.now()
    val hour = LocalTime.now().hour
    // Sunnah-based suggestions: Al-Kahf on Friday, Al-Mulk at night. Otherwise a reciter to discover.
    val (title, body, action) = when {
        today.dayOfWeek == DayOfWeek.FRIDAY ->
            Triple(stringResource(R.string.daily_kahf_title), stringResource(R.string.daily_kahf_body)) { onPlaySurah(18) }
        hour >= 20 || hour < 3 ->
            Triple(stringResource(R.string.daily_mulk_title), stringResource(R.string.daily_mulk_body)) { onPlaySurah(67) }
        else -> {
            val pool = featured.filter { it.id !in favorites }
            val pick = pool.getOrNull(today.dayOfYear % pool.size.coerceAtLeast(1))
            if (pick == null) return
            Triple(
                stringResource(R.string.daily_discover_title),
                pick.name(isArabicUi()) + " · " + recordingLabel(pick.recordings.first()),
            ) { onOpenReciter(pick.id) }
        }
    }
    Surface(
        onClick = action, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = if (hasContinue) 0.dp else Space.m),
    ) {
        Row(Modifier.padding(horizontal = Space.m, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.home_today), style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textTertiary)
                Spacer(Modifier.height(2.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Rehla.colors.textSecondary)
        }
    }
}

@Composable
fun ReciterRow(reciters: List<Reciter>, onOpen: (String) -> Unit) {
    val arabic = isArabicUi()
    LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        items(reciters, key = { it.id }) { r ->
            Column(
                Modifier.width(104.dp).clip(MaterialTheme.shapes.medium).pressable { onOpen(r.id) }.padding(vertical = Space.xxs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ReciterAvatar(r, 96.dp)
                Spacer(Modifier.height(Space.xs))
                Text(r.name(arabic), style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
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

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RecentTile(track: Track, onClick: () -> Unit, onLongClick: () -> Unit) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val surah = app.surahs.get(track.surahId) ?: return
    val rec = catalog?.recordings?.get(track.recordingId) ?: return
    val reciter = catalog?.byId?.get(rec.reciterId)
    val arabic = isArabicUi()
    Column(
        Modifier.width(148.dp).clip(MaterialTheme.shapes.medium)
            .pressable(onLongClick = onLongClick, onClick = onClick),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium)
                .background(Brush.linearGradient(listOf(tileTone(surah.id), MaterialTheme.colorScheme.surfaceContainerLow))),
            contentAlignment = Alignment.Center,
        ) {
            Text(surah.nameArabic, fontFamily = AmiriQuran, fontSize = 34.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(
                surah.id.toString(), style = MaterialTheme.typography.labelMedium, color = Rehla.colors.accentGold,
                modifier = Modifier.align(Alignment.TopStart).padding(Space.s),
            )
        }
        Spacer(Modifier.height(Space.xs))
        Text(if (arabic) surah.nameArabic else surah.nameSimple, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        Text(reciter?.name(arabic).orEmpty(), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Muted tints from the Rehla palette, chosen by Surah number. */
@Composable
private fun tileTone(id: Int): androidx.compose.ui.graphics.Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val tones = if (dark) listOf(0xFF1F3127, 0xFF2A2A1F, 0xFF1D2A2C, 0xFF2B2421) else listOf(0xFFDDE7DF, 0xFFEDE6D4, 0xFFDCE6E6, 0xFFEADFD6)
    return androidx.compose.ui.graphics.Color(tones[id % tones.size])
}

@Composable
private fun CollectionGrid(reciters: List<Reciter>, onOpen: (Collection) -> Unit) {
    val items = listOf(
        Collection.Haramain to R.string.collection_haramain,
        Collection.Classical to R.string.collection_classical,
        Collection.Mujawwad to R.string.collection_mujawwad,
        Collection.Muallim to R.string.collection_muallim,
        Collection.Complete to R.string.collection_complete,
        Collection.OtherRiwayat to R.string.collection_other_riwayat,
        Collection.ShortSurahs to R.string.collection_short_surahs,
    ).filter { (c, _) -> c == Collection.ShortSurahs || c.reciters(reciters).isNotEmpty() }
    Column(Modifier.padding(horizontal = Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                row.forEach { (c, label) ->
                    val count = if (c == Collection.ShortSurahs) Curation.shortSurahs.size else c.reciters(reciters).size
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.weight(1f).height(84.dp).clip(MaterialTheme.shapes.medium).pressable { onOpen(c) },
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(label), style = MaterialTheme.typography.titleSmall, maxLines = 2)
                            Text(
                                if (c == Collection.ShortSurahs) androidx.compose.ui.res.pluralStringResource(R.plurals.surahs, count, count)
                                else androidx.compose.ui.res.pluralStringResource(R.plurals.reciters, count, count),
                                style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textTertiary,
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
