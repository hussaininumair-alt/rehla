package app.rehla.ui.prayer

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.prefs.PrayerName
import app.rehla.prayer.HijriDate
import app.rehla.prayer.PrayerNotificationScheduler
import app.rehla.ui.common.PrimaryButton
import app.rehla.ui.common.SecondaryButton
import app.rehla.ui.common.isArabicUi
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun formatTime(i: Instant, use24h: Boolean, locale: Locale): String =
    DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm a", locale).withZone(ZoneId.systemDefault()).format(i)

fun formatCountdown(d: Duration): String {
    val s = d.seconds.coerceAtLeast(0)
    return "%d:%02d:%02d".format(Locale.US, s / 3600, (s % 3600) / 60, s % 60)
}

@Composable
fun hijriText(h: HijriDate): String {
    val months = stringArrayResource(R.array.hijri_months)
    return stringResource(R.string.hijri_date, h.day, months[(h.month - 1).coerceIn(0, 11)], h.year)
}

@Composable
fun PrayerScreen(
    contentPadding: PaddingValues,
    onOpenSettings: () -> Unit,
    onOpenLocation: () -> Unit,
    vm: PrayerViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsState()
    val locate by vm.locate.collectAsState()
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
    val arabic = isArabicUi()
    val fallback = stringResource(R.string.current_location)

    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) vm.useCurrentLocation(fallback)
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.reschedule() }

    val s = ui ?: return
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        item {
            Row(Modifier.statusBarsPadding().padding(start = Space.gutter, end = Space.xs, top = Space.m), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.nav_prayer), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f).semantics { heading() })
                IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Tune, stringResource(R.string.prayer_settings)) }
            }
        }
        val loc = s.settings.location
        if (loc == null) {
            item {
                Column(Modifier.fillMaxWidth().padding(Space.gutter)) {
                    Text(stringResource(R.string.prayer_no_location_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(Space.xs))
                    Text(stringResource(R.string.location_rationale), style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary)
                    Spacer(Modifier.height(Space.l))
                    PrimaryButton(
                        stringResource(if (locate is LocateState.Locating) R.string.locating else R.string.use_my_location),
                        onClick = {
                            if (vm.hasLocationPermission()) vm.useCurrentLocation(fallback)
                            else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                        },
                        icon = Icons.Rounded.MyLocation, modifier = Modifier.fillMaxWidth(),
                        enabled = locate !is LocateState.Locating,
                    )
                    Spacer(Modifier.height(Space.s))
                    SecondaryButton(stringResource(R.string.choose_city), onOpenLocation, icon = Icons.Rounded.Search, modifier = Modifier.fillMaxWidth())
                    LocateMessage(locate)
                }
            }
            return@LazyColumn
        }

        item {
            Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocationOn, null, Modifier.size(16.dp), tint = Rehla.colors.textSecondary)
                    Spacer(Modifier.width(4.dp))
                    Text(loc.name, style = MaterialTheme.typography.titleSmall, color = Rehla.colors.textSecondary,
                        modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    androidx.compose.material3.TextButton(onClick = onOpenLocation) { Text(stringResource(R.string.change)) }
                }
                Text(
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(s.now.atZone(ZoneId.systemDefault())) +
                        "\n" + hijriText(s.hijri),
                    style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary,
                )
            }
        }

        // Next prayer
        s.next?.let { (prayer, at) ->
            item {
                Surface(shape = MaterialTheme.shapes.large, color = Rehla.colors.playerSurface,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.m)) {
                    Column(Modifier.padding(Space.l)) {
                        Text(stringResource(R.string.next_prayer), style = MaterialTheme.typography.labelMedium, color = Rehla.colors.accentGold)
                        Spacer(Modifier.height(Space.xs))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(stringResource(PrayerNotificationScheduler.prayerLabel(prayer)), style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
                            Text(formatTime(at, s.settings.use24h, locale), style = MaterialTheme.typography.headlineSmall, color = Rehla.colors.textSecondary)
                        }
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            stringResource(R.string.starts_in, formatCountdown(Duration.between(s.now, at))),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Today's times
        s.today?.let { day ->
            item {
                Column(Modifier.padding(horizontal = Space.gutter)) {
                    day.times.forEach { (prayer, at) ->
                        val isNext = s.next?.first == prayer && s.next.second == at
                        val passed = at.isBefore(s.now)
                        val bg by animateColorAsState(if (isNext) MaterialTheme.colorScheme.surfaceContainerHigh else androidx.compose.ui.graphics.Color.Transparent, label = "bg")
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(bg)
                                .padding(start = Space.m, end = Space.xxs, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isNext) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                                Spacer(Modifier.width(Space.s))
                            }
                            Text(
                                stringResource(PrayerNotificationScheduler.prayerLabel(prayer)),
                                style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                                color = if (passed && !isNext) Rehla.colors.textTertiary else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                formatTime(at, s.settings.use24h, locale),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (passed && !isNext) Rehla.colors.textTertiary else MaterialTheme.colorScheme.onSurface,
                            )
                            if (prayer != PrayerName.Sunrise) {
                                val on = prayer in s.settings.notify
                                IconButton(onClick = {
                                    if (!on && Build.VERSION.SDK_INT >= 33 && !vm.canPostNotifications()) {
                                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    vm.toggleNotify(prayer, s.settings.notify)
                                }) {
                                    Icon(if (on) Icons.Rounded.Notifications else Icons.Rounded.NotificationsNone,
                                        stringResource(if (on) R.string.cd_notify_off else R.string.cd_notify_on,
                                            stringResource(PrayerNotificationScheduler.prayerLabel(prayer))),
                                        tint = if (on) MaterialTheme.colorScheme.primary else Rehla.colors.textTertiary)
                                }
                            } else Spacer(Modifier.size(48.dp))
                        }
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.calculated_with, stringResource(methodLabel(s.settings.method)),
                        stringResource(if (s.settings.asr == app.rehla.data.prefs.AsrMethod.Hanafi) R.string.asr_hanafi else R.string.asr_standard)),
                    style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textTertiary,
                    modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.l),
                )
            }
            if (s.settings.notify.isNotEmpty() && !vm.canPostNotifications()) {
                item {
                    Text(stringResource(R.string.notifications_blocked), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = Space.gutter))
                }
            }
        }
    }
}

@Composable
fun LocateMessage(state: LocateState) {
    val msg = when (state) {
        LocateState.NoPermission -> R.string.locate_no_permission
        LocateState.Disabled -> R.string.locate_disabled
        LocateState.Failed -> R.string.locate_failed
        else -> null
    } ?: return
    Text(stringResource(msg), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(top = Space.s))
}

fun methodLabel(m: app.rehla.data.prefs.PrayerMethod) = when (m) {
    app.rehla.data.prefs.PrayerMethod.UmmAlQura -> R.string.method_umm_al_qura
    app.rehla.data.prefs.PrayerMethod.MuslimWorldLeague -> R.string.method_mwl
    app.rehla.data.prefs.PrayerMethod.Egyptian -> R.string.method_egyptian
    app.rehla.data.prefs.PrayerMethod.Karachi -> R.string.method_karachi
    app.rehla.data.prefs.PrayerMethod.NorthAmerica -> R.string.method_isna
    app.rehla.data.prefs.PrayerMethod.Dubai -> R.string.method_dubai
    app.rehla.data.prefs.PrayerMethod.Kuwait -> R.string.method_kuwait
    app.rehla.data.prefs.PrayerMethod.Qatar -> R.string.method_qatar
    app.rehla.data.prefs.PrayerMethod.Singapore -> R.string.method_singapore
    app.rehla.data.prefs.PrayerMethod.Turkey -> R.string.method_turkey
    app.rehla.data.prefs.PrayerMethod.MoonsightingCommittee -> R.string.method_moonsighting
}
