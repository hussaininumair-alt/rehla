package app.rehla.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rehla.BuildConfig
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.prefs.RepeatSetting
import app.rehla.data.prefs.SettingsRepository
import app.rehla.data.prefs.ThemeMode
import app.rehla.download.DownloadRepository
import app.rehla.ui.LocalApp
import app.rehla.ui.common.BackTopBar
import app.rehla.ui.common.NameDialog
import app.rehla.ui.common.EmptyState
import app.rehla.ui.common.FilterPill
import app.rehla.ui.common.SectionHeader
import app.rehla.ui.common.isArabicUi
import app.rehla.ui.common.recordingLabel
import app.rehla.ui.explore.ReciterListRow
import app.rehla.ui.player.OptionRow
import app.rehla.ui.player.speedLabel
import app.rehla.ui.prayer.SettingRow
import app.rehla.ui.prayer.SwitchRow
import app.rehla.ui.prayer.methodLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val downloads: DownloadRepository,
) : ViewModel() {
    fun setTheme(t: ThemeMode) = viewModelScope.launch { settings.setTheme(t) }
    fun setAutoplay(v: Boolean) = viewModelScope.launch { settings.setAutoplayNext(v) }
    fun setRepeat(r: RepeatSetting) = viewModelScope.launch { settings.setRepeat(r) }
    fun setSpeed(s: Float) = viewModelScope.launch { settings.setPlaybackSpeed(s) }
    fun setWifiOnly(v: Boolean) = viewModelScope.launch { settings.setWifiOnly(v); downloads.rescheduleQueued() }
    fun setAutoDownload(v: Boolean) = viewModelScope.launch { settings.setAutoDownloadFavorites(v) }
    fun setDefault(id: String?) = viewModelScope.launch { settings.setDefaultRecording(id) }
}

/** Switches the app language through AppCompat's per-app locale API (restores on next launch). */
fun applyLanguage(tag: String) {
    AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
}

fun currentLanguageTag(): String = AppCompatDelegate.getApplicationLocales().toLanguageTags()

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues, onBack: () -> Unit,
    onOpenDownloads: () -> Unit, onOpenPrayerSettings: () -> Unit, onOpenDocument: (String) -> Unit,
    onOpenReciterPicker: () -> Unit,
    vm: SettingsViewModel = hiltViewModel(),
) {
    val app = LocalApp.current
    val settings by app.settings.collectAsState()
    val catalog by app.catalog.collectAsState()
    val s = settings ?: return
    val arabic = isArabicUi()
    val lang = remember { currentLanguageTag() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = stringResource(R.string.settings_title), onBack = onBack)
        LazyColumn(contentPadding = contentPadding) {
            item {
                var editing by remember { mutableStateOf(false) }
                SettingRow(stringResource(R.string.your_name), s.userName.ifBlank { stringResource(R.string.not_set) }, { editing = true })
                if (editing) NameDialog(stringResource(R.string.your_name), s.userName, onDismiss = { editing = false }) {
                    app.setUserName(it); editing = false
                }
            }
            item { SectionHeader(stringResource(R.string.appearance)) }
            item {
                Row(Modifier.padding(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    FilterPill(stringResource(R.string.theme_system), s.theme == ThemeMode.System, { vm.setTheme(ThemeMode.System) })
                    FilterPill(stringResource(R.string.theme_dark), s.theme == ThemeMode.Dark, { vm.setTheme(ThemeMode.Dark) })
                    FilterPill(stringResource(R.string.theme_light), s.theme == ThemeMode.Light, { vm.setTheme(ThemeMode.Light) })
                }
            }
            item { SectionHeader(stringResource(R.string.language)) }
            item {
                Row(Modifier.padding(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    FilterPill(stringResource(R.string.theme_system), lang.isEmpty(), { applyLanguage("") })
                    FilterPill("English", lang.startsWith("en"), { applyLanguage("en") })
                    FilterPill("العربية", lang.startsWith("ar"), { applyLanguage("ar") })
                }
            }

            item { SectionHeader(stringResource(R.string.audio)) }
            item {
                val rec = s.defaultRecordingId?.let { catalog?.recordings?.get(it) }
                val reciter = rec?.let { catalog?.byId?.get(it.reciterId) }
                SettingRow(stringResource(R.string.default_reciter),
                    if (reciter != null && rec != null) reciter.name(arabic) + " · " + recordingLabel(rec) else stringResource(R.string.default_reciter_auto),
                    onOpenReciterPicker)
            }
            item {
                var open by remember { mutableStateOf(false) }
                SettingRow(stringResource(R.string.playback_speed), speedLabel(s.playbackSpeed), { open = !open })
                if (open) listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { sp ->
                    OptionRow(speedLabel(sp), s.playbackSpeed == sp) {
                        vm.setSpeed(sp); app.controller.setSpeed(sp); open = false
                    }
                }
            }
            item { SwitchRow(stringResource(R.string.autoplay_next), s.autoplayNext, stringResource(R.string.autoplay_next_sub)) { vm.setAutoplay(it) } }
            item {
                var open by remember { mutableStateOf(false) }
                val label = stringResource(when (s.repeat) { RepeatSetting.Off -> R.string.repeat_off; RepeatSetting.All -> R.string.repeat_all; RepeatSetting.One -> R.string.repeat_one })
                SettingRow(stringResource(R.string.repeat), label, { open = !open })
                if (open) listOf(RepeatSetting.Off to R.string.repeat_off, RepeatSetting.All to R.string.repeat_all, RepeatSetting.One to R.string.repeat_one).forEach { (r, l) ->
                    OptionRow(stringResource(l), s.repeat == r) {
                        vm.setRepeat(r); open = false
                        // Keep the live player in step with the saved preference.
                        val current = app.playerState.value.repeat.ordinal
                        repeat((r.ordinal - current + 3) % 3) { app.controller.cycleRepeat() }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.downloads_title)) }
            item { SwitchRow(stringResource(R.string.wifi_only), s.wifiOnlyDownloads, stringResource(R.string.wifi_only_sub)) { vm.setWifiOnly(it) } }
            item { SwitchRow(stringResource(R.string.auto_download_favourites), s.autoDownloadFavorites, stringResource(R.string.auto_download_favourites_sub)) { vm.setAutoDownload(it) } }
            item { SettingRow(stringResource(R.string.audio_quality), stringResource(R.string.audio_quality_sub)) }
            item { SettingRow(stringResource(R.string.manage_storage), stringResource(R.string.manage_storage_sub), onOpenDownloads) }

            item { SectionHeader(stringResource(R.string.nav_prayer)) }
            item {
                SettingRow(stringResource(R.string.prayer_settings),
                    listOfNotNull(s.prayer.location?.name, stringResource(methodLabel(s.prayer.method))).joinToString(" · "),
                    onOpenPrayerSettings)
            }

            item { SectionHeader(stringResource(R.string.general)) }
            item { SettingRow(stringResource(R.string.credits), stringResource(R.string.credits_sub), { onOpenDocument("credits") }) }
            item { SettingRow(stringResource(R.string.privacy_policy), null, { onOpenDocument("privacy") }) }
            item { SettingRow(stringResource(R.string.terms), null, { onOpenDocument("terms") }) }
            if (BuildConfig.SUPPORT_EMAIL.isNotBlank()) item {
                val context = androidx.compose.ui.platform.LocalContext.current
                SettingRow(stringResource(R.string.contact), BuildConfig.SUPPORT_EMAIL, {
                    runCatching {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO,
                            android.net.Uri.parse("mailto:" + BuildConfig.SUPPORT_EMAIL)).putExtra(android.content.Intent.EXTRA_SUBJECT, "Rehla " + BuildConfig.VERSION_NAME))
                    }
                })
            }
            item { SettingRow(stringResource(R.string.version), BuildConfig.VERSION_NAME) }
        }
    }
}

@Composable
fun ReciterPickerScreen(contentPadding: PaddingValues, onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val app = LocalApp.current
    val catalog by app.catalog.collectAsState()
    val settings by app.settings.collectAsState()
    var expanded by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = stringResource(R.string.default_reciter), onBack = onBack)
        LazyColumn(contentPadding = contentPadding) {
            item {
                OptionRow(stringResource(R.string.default_reciter_auto), settings?.defaultRecordingId == null) { vm.setDefault(null); onBack() }
            }
            val list = catalog?.reciters.orEmpty()
            if (list.isEmpty()) item { EmptyState(stringResource(R.string.catalog_unavailable_title)) }
            items(list, key = { it.id }) { r ->
                Column {
                    ReciterListRow(r) {
                        if (r.recordings.size == 1) { vm.setDefault(r.recordings.first().id); onBack() }
                        else expanded = if (expanded == r.id) null else r.id
                    }
                    if (expanded == r.id) r.recordings.forEach { rec ->
                        OptionRow("    " + recordingLabel(rec), settings?.defaultRecordingId == rec.id) { vm.setDefault(rec.id); onBack() }
                    }
                }
            }
        }
    }
}
