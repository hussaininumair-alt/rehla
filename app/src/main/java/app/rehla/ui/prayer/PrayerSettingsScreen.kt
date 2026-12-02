package app.rehla.ui.prayer

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.prefs.AsrMethod
import app.rehla.data.prefs.HighLatitude
import app.rehla.data.prefs.PrayerMethod
import app.rehla.data.prefs.PrayerName
import app.rehla.prayer.PrayerNotificationScheduler
import app.rehla.ui.common.BackTopBar
import app.rehla.ui.common.FilterPill
import app.rehla.ui.common.SectionHeader
import app.rehla.ui.player.OptionRow

@Composable
fun PrayerSettingsScreen(contentPadding: PaddingValues, onBack: () -> Unit, onOpenLocation: () -> Unit, vm: PrayerViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsState()
    val s = ui?.settings ?: return
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = stringResource(R.string.prayer_settings), onBack = onBack)
        LazyColumn(contentPadding = contentPadding) {
            item {
                SettingRow(stringResource(R.string.location), s.location?.name ?: stringResource(R.string.not_set), onOpenLocation)
            }
            item { SectionHeader(stringResource(R.string.calculation_method)) }
            item { MethodList(s.method) { vm.setMethod(it) } }
            item { SectionHeader(stringResource(R.string.asr_calculation)) }
            item {
                Row(Modifier.padding(horizontal = Space.gutter), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Space.xs)) {
                    FilterPill(stringResource(R.string.asr_standard), s.asr == AsrMethod.Standard, { vm.setAsr(AsrMethod.Standard) })
                    FilterPill(stringResource(R.string.asr_hanafi), s.asr == AsrMethod.Hanafi, { vm.setAsr(AsrMethod.Hanafi) })
                }
                Text(stringResource(R.string.asr_explainer), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textTertiary,
                    modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.xs))
            }
            item { SectionHeader(stringResource(R.string.high_latitude)) }
            item {
                Column {
                    listOf(
                        HighLatitude.Auto to R.string.high_lat_auto, HighLatitude.MiddleOfNight to R.string.high_lat_middle,
                        HighLatitude.SeventhOfNight to R.string.high_lat_seventh, HighLatitude.TwilightAngle to R.string.high_lat_angle,
                    ).forEach { (h, label) -> OptionRow(stringResource(label), s.highLatitude == h) { vm.setHighLatitude(h) } }
                }
            }
            item { SectionHeader(stringResource(R.string.manual_adjustments)) }
            item {
                Column {
                    PrayerName.entries.forEach { p ->
                        val v = s.adjustments[p.ordinal]
                        Row(Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(PrayerNotificationScheduler.prayerLabel(p)), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = { vm.setAdjustment(p, v - 1) }, enabled = v > -30) { Icon(Icons.Rounded.Remove, stringResource(R.string.cd_minus_minute)) }
                            Text(stringResource(R.string.minutes_short, (if (v > 0) "+" else "") + v), style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Center, modifier = Modifier.width(64.dp))
                            IconButton(onClick = { vm.setAdjustment(p, v + 1) }, enabled = v < 30) { Icon(Icons.Rounded.Add, stringResource(R.string.cd_plus_minute)) }
                        }
                    }
                }
            }
            item { SectionHeader(stringResource(R.string.display)) }
            item { SwitchRow(stringResource(R.string.use_24h), s.use24h) { vm.setUse24h(it) } }
            item {
                Row(Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.hijri_adjustment), style = MaterialTheme.typography.bodyLarge)
                        ui?.let { Text(hijriText(it.hijri), style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary) }
                    }
                    IconButton(onClick = { vm.setHijriOffset(s.hijriOffsetDays - 1) }, enabled = s.hijriOffsetDays > -2) { Icon(Icons.Rounded.Remove, stringResource(R.string.cd_minus_day)) }
                    Text((if (s.hijriOffsetDays > 0) "+" else "") + s.hijriOffsetDays, style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center, modifier = Modifier.width(32.dp))
                    IconButton(onClick = { vm.setHijriOffset(s.hijriOffsetDays + 1) }, enabled = s.hijriOffsetDays < 2) { Icon(Icons.Rounded.Add, stringResource(R.string.cd_plus_day)) }
                }
            }
            item { SectionHeader(stringResource(R.string.notifications)) }
            item {
                Column {
                    PrayerName.entries.filter { it != PrayerName.Sunrise }.forEach { p ->
                        SwitchRow(stringResource(PrayerNotificationScheduler.prayerLabel(p)), p in s.notify) { vm.toggleNotify(p, s.notify) }
                    }
                    if (s.notify.isNotEmpty() && !vm.canScheduleExact() && Build.VERSION.SDK_INT >= 31) {
                        SettingRow(stringResource(R.string.exact_alarms_title), stringResource(R.string.exact_alarms_body)) {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(android.net.Uri.parse("package:" + context.packageName)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MethodList(selected: PrayerMethod, onSelect: (PrayerMethod) -> Unit) {
    Column {
        PrayerMethod.entries.forEach { m -> OptionRow(stringResource(methodLabel(m)), selected == m) { onSelect(m) } }
    }
}

@Composable
fun SettingRow(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Space.gutter, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary)
        }
        trailing()
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    SettingRow(title, subtitle, onClick = { onChange(!checked) }) {
        Switch(checked, onCheckedChange = onChange)
    }
}
