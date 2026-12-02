package app.rehla.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rehla.R
import app.rehla.core.designsystem.AmiriQuran
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.quran.QuranRepository
import app.rehla.quran.TranslationLanguage
import app.rehla.ui.LocalApp
import app.rehla.ui.common.SectionHeader
import app.rehla.ui.prayer.SwitchRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplaySheet(vm: ReaderViewModel, state: ReaderState, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val available by vm.available.collectAsState()
    val downloading by vm.downloading.collectAsState()
    var size by remember { mutableFloatStateOf(state.settings.arabicSize) }
    LaunchedEffect(Unit) { vm.failed.collect { app.message(R.string.msg_translation_failed) } }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = Space.l)) {
            Text(stringResource(R.string.reader_display), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Space.gutter))
            Text(
                "ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَـٰلَمِينَ",
                style = TextStyle(fontFamily = AmiriQuran, fontSize = size.sp, lineHeight = (size * 1.9f).sp, textDirection = TextDirection.Rtl),
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.s),
            )
            Row(Modifier.padding(horizontal = Space.gutter), verticalAlignment = Alignment.CenterVertically) {
                Text("ا", fontFamily = AmiriQuran, fontSize = 16.sp, color = Rehla.colors.textSecondary)
                Slider(
                    value = size, onValueChange = { size = it }, onValueChangeFinished = { vm.setArabicSize(size) },
                    valueRange = 20f..44f, steps = 11, modifier = Modifier.weight(1f).padding(horizontal = Space.s),
                )
                Text("ا", fontFamily = AmiriQuran, fontSize = 28.sp, color = Rehla.colors.textSecondary)
            }

            SectionHeader(stringResource(R.string.reader_translations))
            TranslationLanguage.entries.forEach { lang ->
                Text(
                    stringResource(if (lang == TranslationLanguage.English) R.string.language_english else R.string.language_urdu),
                    style = MaterialTheme.typography.labelMedium, color = Rehla.colors.textTertiary,
                    modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.xxs),
                )
                QuranRepository.CATALOG.filter { it.language == lang }.forEach { info ->
                    val selected = info.id in state.settings.translations
                    val busy = info.id in downloading
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = !busy) { vm.toggleTranslation(info.id, state.settings.translations) }
                            .padding(start = Space.gutter, end = Space.s, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(info.name, style = MaterialTheme.typography.bodyLarge)
                            if (info.id !in available) Text(stringResource(R.string.reader_tap_to_download), style = MaterialTheme.typography.bodySmall,
                                color = Rehla.colors.textTertiary)
                        }
                        if (busy) CircularProgressIndicator(Modifier.size(22.dp).padding(2.dp), strokeWidth = 2.dp)
                        else Checkbox(selected, onCheckedChange = { vm.toggleTranslation(info.id, state.settings.translations) })
                    }
                }
                Spacer(Modifier.height(Space.xs))
            }
            SwitchRow(stringResource(R.string.reader_follow), state.settings.followAudio, stringResource(R.string.reader_follow_sub)) { vm.setFollow(it) }
            if (state.playingHere != null && !state.hasTimings) {
                Text(stringResource(R.string.reader_no_timings), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textTertiary,
                    modifier = Modifier.padding(horizontal = Space.gutter))
            }
        }
    }
}
