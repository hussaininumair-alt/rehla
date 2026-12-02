package app.rehla.ui.reader

import android.content.ClipData
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import app.rehla.R
import app.rehla.core.designsystem.AmiriQuran
import app.rehla.core.designsystem.NotoNastaliqUrdu
import app.rehla.core.designsystem.QuranLarge
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.model.Revelation
import app.rehla.data.model.Track
import app.rehla.quran.QuranRepository
import app.rehla.quran.TranslationLanguage
import app.rehla.ui.LocalApp
import app.rehla.ui.common.BackTopBar
import app.rehla.ui.common.Hairline
import app.rehla.ui.common.Placeholder
import app.rehla.ui.common.SheetAction
import app.rehla.ui.common.isArabicUi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

const val BISMILLAH = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ" // exact text of 1:1 in the bundled Uthmani edition

/** Text for copying or sharing a verse: Arabic, translations, reference. */
fun verseShareText(surahName: String, line: VerseLine): String = buildString {
    append(line.arabic).append(" ").append(QuranRepository.ayahMarker(line.number)).append("\n\n")
    line.translations.forEach { (_, t) -> append(t).append("\n\n") }
    append("— ").append(surahName).append(" ").append(line.number)
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    vm: ReaderViewModel = hiltViewModel(),
) {
    val app = LocalApp.current
    val st by vm.state.collectAsState()
    val player by app.playerState.collectAsState()
    val surah = app.surahs.get(vm.surah) ?: return
    val arabicUi = isArabicUi()
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var showDisplay by rememberSaveable { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<VerseLine?>(null) }
    var lastUserScroll by remember { mutableLongStateOf(0L) }
    val s = st

    val surahName = if (arabicUi) surah.nameArabic else surah.nameSimple
    // Item 0 is the header; verse n is item n.
    val hasHeader = true

    // Restore position: explicit verse, else where the reader left off in this Surah.
    LaunchedEffect(s != null) {
        if (s == null) return@LaunchedEffect
        val target = when {
            vm.startVerse > 0 -> vm.startVerse
            s.settings.lastSurah == vm.surah && s.settings.lastVerse > 1 -> s.settings.lastVerse
            else -> 0
        }
        if (target > 0) list.scrollToItem(target.coerceAtMost(s.verses.size))
    }

    // Remember the first visible verse as the reading position.
    val firstVerse by remember { derivedStateOf { list.firstVisibleItemIndex.coerceAtLeast(1) } }
    LaunchedEffect(Unit) {
        snapshotFlow { firstVerse }.distinctUntilChanged().collect { vm.saveLastRead(it) }
    }
    LaunchedEffect(list.isScrollInProgress) { if (list.isScrollInProgress) lastUserScroll = System.currentTimeMillis() }

    // Follow the recitation unless the reader scrolled in the last few seconds.
    LaunchedEffect(Unit) {
        snapshotFlow { st?.activeVerse to (st?.settings?.followAudio == true) }
            .distinctUntilChanged()
            .filter { (v, follow) -> v != null && follow }
            .collect { (v, _) ->
                if (System.currentTimeMillis() - lastUserScroll < 4_000 || list.isScrollInProgress) return@collect
                val visible = list.layoutInfo.visibleItemsInfo
                val item = visible.firstOrNull { it.index == v }
                val vh = list.layoutInfo.viewportEndOffset
                // Only scroll when the active verse is off screen or in the lower third.
                if (item == null || item.offset > vh * 0.62 || item.offset < 0) {
                    list.animateScrollToItem(v!!, scrollOffset = -(vh * 0.18).toInt())
                }
            }
    }

    val playingHere = s?.playingHere
    val isPlayingHere = playingHere != null && player.isPlaying

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            val scrolled by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
            BackTopBar(title = surahName, onBack = onBack, scrolled = scrolled) {
                IconButton(onClick = { showDisplay = true }) { Icon(Icons.Rounded.TextFields, stringResource(R.string.reader_display)) }
            }
            if (s == null) { ReaderPlaceholder(); return@Column }
            LazyColumn(state = list, contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 72.dp)) {
                item(key = "header") { ReaderHeader(vm.surah) }
                items(s.verses, key = { it.number }) { line ->
                    VerseItem(
                        surahId = vm.surah, line = line, arabicSize = s.settings.arabicSize,
                        active = line.number == s.activeVerse,
                        onClick = { scope.launch { vm.seekToVerse(line.number) } },
                        onMenu = { menuFor = line },
                    )
                }
                item(key = "end") {
                    Text(stringResource(R.string.reader_end, surahName), style = MaterialTheme.typography.labelMedium,
                        color = Rehla.colors.textTertiary, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(Space.xl))
                }
            }
        }

        // Listen / pause pill
        AnimatedVisibility(
            visible = s != null,
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = contentPadding.calculateBottomPadding() + Space.m),
        ) {
            Surface(
                onClick = {
                    when {
                        playingHere != null -> app.controller.togglePlay()
                        else -> app.preferredRecording(vm.surah)?.let { rec ->
                            val from = firstVerse
                            if (from > 1) vm.playFromVerse(Track(rec.id, vm.surah), from) else app.play(listOf(Track(rec.id, vm.surah)))
                        } ?: app.message(R.string.msg_catalog_unavailable)
                    }
                },
                shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.onSurface, contentColor = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
            ) {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (isPlayingHere) Icons.Rounded.Pause else Icons.Rounded.Headphones, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(Space.xs))
                    Text(
                        stringResource(when {
                            isPlayingHere -> R.string.reader_pause
                            playingHere != null -> R.string.reader_resume
                            else -> R.string.reader_listen
                        }),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (showDisplay && s != null) DisplaySheet(vm, s, onDismiss = { showDisplay = false })

    menuFor?.let { line ->
        ModalBottomSheet(onDismissRequest = { menuFor = null }, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(bottom = Space.l)) {
                Text("$surahName ${line.number}", style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.xs))
                SheetAction(Icons.Rounded.PlayArrow, stringResource(R.string.reader_play_from_here)) {
                    val rec = playingHere?.let { app.catalogRepo.recording(it.recordingId) } ?: app.preferredRecording(vm.surah)
                    if (rec != null) vm.playFromVerse(Track(rec.id, vm.surah), line.number)
                    menuFor = null
                }
                SheetAction(Icons.Rounded.ContentCopy, stringResource(R.string.reader_copy)) {
                    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(surahName, verseShareText(surahName, line)))) }
                    app.message(R.string.msg_copied)
                    menuFor = null
                }
                SheetAction(Icons.Rounded.Share, stringResource(R.string.reader_share_text)) {
                    context.startActivity(Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, verseShareText(surahName, line)), null))
                    menuFor = null
                }
            }
        }
    }
}

@Composable
private fun ReaderHeader(surahId: Int) {
    val app = LocalApp.current
    val surah = app.surahs.get(surahId) ?: return
    val arabicUi = isArabicUi()
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.m), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(surah.nameArabic, style = QuranLarge, color = MaterialTheme.colorScheme.onSurface)
        if (!arabicUi) Text("${surah.nameSimple} · ${surah.nameTranslated}", style = MaterialTheme.typography.titleMedium, color = Rehla.colors.textSecondary)
        Text(
            stringResource(if (surah.revelation == Revelation.Makkah) R.string.makki else R.string.madani) + "  ·  " +
                pluralStringResource(R.plurals.verses, surah.versesCount, surah.versesCount),
            style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textTertiary, modifier = Modifier.padding(top = 2.dp),
        )
        // Al-Fatihah's basmala is its first verse; At-Tawbah has none.
        if (surahId != 1 && surahId != 9) {
            Spacer(Modifier.height(Space.l))
            Text(BISMILLAH, fontFamily = AmiriQuran, fontSize = 26.sp, lineHeight = 52.sp, color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(Space.m))
        Box(Modifier.width(48.dp).height(1.dp).background(Rehla.colors.accentGold.copy(alpha = 0.6f)))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VerseItem(surahId: Int, line: VerseLine, arabicSize: Float, active: Boolean, onClick: () -> Unit, onMenu: () -> Unit) {
    val bg by animateColorAsState(if (active) Rehla.colors.playerSurface else Color.Transparent, tween(300), label = "verse")
    val marker by animateColorAsState(if (active) Rehla.colors.accentGold else Color.Transparent, tween(300), label = "marker")
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    Column(
        Modifier.fillMaxWidth()
            .padding(horizontal = Space.xs)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .combinedClickable(onClick = onClick, onLongClick = onMenu)
            .padding(start = Space.s, end = Space.xxs, top = Space.s, bottom = Space.m),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(marker))
            Spacer(Modifier.width(Space.xs))
            Text("$surahId:${line.number}", style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textTertiary, modifier = Modifier.weight(1f))
            IconButton(onClick = onMenu, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.MoreVert, stringResource(R.string.cd_more), tint = Rehla.colors.textTertiary, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            QuranRepository.forDisplay(line.arabic) + "\u00A0\u00A0" + QuranRepository.ayahMarker(line.number),
            style = TextStyle(
                fontFamily = AmiriQuran, fontSize = arabicSize.sp, lineHeight = (arabicSize * 1.95f).sp,
                textDirection = TextDirection.Rtl, textAlign = TextAlign.Start,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.xs),
        )
        line.translations.forEach { (info, text) ->
            Spacer(Modifier.height(Space.s))
            val urdu = info.language == TranslationLanguage.Urdu
            Text(
                text,
                style = if (urdu) TextStyle(fontFamily = NotoNastaliqUrdu, fontSize = 17.sp, lineHeight = 40.sp, textDirection = TextDirection.Rtl)
                else MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr, lineHeight = 26.sp),
                color = Rehla.colors.textSecondary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.xs),
            )
            if (line.translations.size > 1) {
                Text(info.name, style = MaterialTheme.typography.labelSmall, color = Rehla.colors.textTertiary,
                    modifier = Modifier.padding(horizontal = Space.xs, vertical = 2.dp))
            }
        }
    }
}

/** Shaped like verses: a right-aligned Arabic block over lighter translation lines. */
@Composable
private fun ReaderPlaceholder() {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.l), verticalArrangement = Arrangement.spacedBy(Space.xl)) {
        repeat(4) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Placeholder(Modifier.fillMaxWidth(0.92f).height(22.dp))
                Placeholder(Modifier.fillMaxWidth(0.6f).height(22.dp))
                Spacer(Modifier.height(4.dp))
                Placeholder(Modifier.fillMaxWidth().height(12.dp))
                Placeholder(Modifier.fillMaxWidth(0.7f).height(12.dp).align(Alignment.Start))
            }
        }
    }
}
