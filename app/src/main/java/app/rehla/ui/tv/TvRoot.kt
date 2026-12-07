package app.rehla.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.RehlaPalette
import app.rehla.ui.LocalApp
import app.rehla.ui.downloads.DownloadsScreen
import app.rehla.ui.prayer.LocationScreen
import app.rehla.ui.prayer.PrayerSettingsScreen
import app.rehla.ui.settings.DocumentScreen
import app.rehla.ui.settings.ReciterPickerScreen
import app.rehla.ui.settings.SettingsScreen

/** Places in the TV app. Tabs are the roots; the rest stack on top of them. */
sealed interface TvRoute {
    data object Home : TvRoute
    data object Surahs : TvRoute
    data object Reciters : TvRoute
    data object Library : TvRoute
    data object Prayer : TvRoute
    data object Settings : TvRoute
    data object Player : TvRoute
    data class Surah(val id: Int) : TvRoute
    data class Reciter(val id: String, val recordingId: String? = null) : TvRoute
    data object PrayerSettings : TvRoute
    data object Location : TvRoute
    data object Downloads : TvRoute
    data object ReciterPicker : TvRoute
    data class Document(val doc: String) : TvRoute
}

/** Navigation handed to every TV screen. */
class TvNav(private val stack: MutableList<TvRoute>) {
    val current: TvRoute get() = stack.last()
    val depth: Int get() = stack.size
    fun go(r: TvRoute) { if (stack.lastOrNull() != r) stack.add(r) }
    fun tab(r: TvRoute) { stack.clear(); stack.add(r) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) else if (stack.last() != TvRoute.Home) tab(TvRoute.Home) }
}

private data class Tab(val route: TvRoute, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(TvRoute.Home, R.string.nav_home, Icons.Rounded.Home),
    Tab(TvRoute.Surahs, R.string.tv_all_surahs, Icons.Rounded.MenuBook),
    Tab(TvRoute.Reciters, R.string.tv_all_reciters, Icons.Rounded.Person),
    Tab(TvRoute.Library, R.string.nav_library, Icons.Rounded.LibraryMusic),
    Tab(TvRoute.Prayer, R.string.nav_prayer, Icons.Rounded.WbTwilight),
)

/** Root of the TV app: a side rail like Google TV apps, content on the right. */
@Composable
fun TvRoot(
    start: TvRoute = TvRoute.Home,
    /** Lets previews and tests supply screens with hand-built view models; returns false to use the default. */
    override: @Composable (TvRoute, TvNav) -> Boolean = { _, _ -> false },
) {
    val app = LocalApp.current
    val stack = remember { mutableStateListOf(start) }
    val nav = remember { TvNav(stack) }
    val player by app.playerState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        app.messages.collect { m ->
            snackbar.showSnackbar(if (m.arg != null) context.getString(m.text, m.arg) else context.getString(m.text))
        }
    }
    BackHandler(enabled = stack.size > 1 || stack.last() != TvRoute.Home) { nav.back() }

    val route = stack.last()
    if (route == TvRoute.Player) {
        if (!override(route, nav)) TvPlayerScreen(nav)
        return
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxSize()) {
            // The collapsed rail reserves its width; when it expands it floats over the content.
            Box(Modifier.fillMaxSize().padding(start = 88.dp)) {
                if (!override(route, nav)) when (val r = route) {
                    TvRoute.Home -> TvHomeScreen(nav)
                    TvRoute.Surahs -> TvSurahsScreen(nav)
                    TvRoute.Reciters -> TvRecitersScreen(nav)
                    TvRoute.Library -> TvLibraryScreen(nav)
                    TvRoute.Prayer -> TvPrayerScreen(nav)
                    is TvRoute.Surah -> TvSurahScreen(r.id, nav)
                    is TvRoute.Reciter -> TvReciterScreen(r.id, r.recordingId, nav)
                    // Shared with the phone app; they work with a remote as they are.
                    TvRoute.Settings -> SettingsScreen(pad, nav::back,
                        onOpenDownloads = { nav.go(TvRoute.Downloads) },
                        onOpenPrayerSettings = { nav.go(TvRoute.PrayerSettings) },
                        onOpenDocument = { nav.go(TvRoute.Document(it)) },
                        onOpenReciterPicker = { nav.go(TvRoute.ReciterPicker) })
                    TvRoute.PrayerSettings -> PrayerSettingsScreen(pad, nav::back, onOpenLocation = { nav.go(TvRoute.Location) })
                    TvRoute.Location -> LocationScreen(pad, nav::back)
                    TvRoute.Downloads -> DownloadsScreen(pad, nav::back) { nav.go(TvRoute.Reciter(it)) }
                    TvRoute.ReciterPicker -> ReciterPickerScreen(pad, nav::back)
                    is TvRoute.Document -> DocumentScreen(r.doc, pad, nav::back)
                    TvRoute.Player -> Unit
                }
            }
            Rail(nav, stack.first(), showPlaying = player.hasMedia, playing = player.isPlaying)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = TvV))
    }
}

private val pad = PaddingValues(start = 24.dp, end = TvH, bottom = TvV)

@Composable
private fun Rail(nav: TvNav, root: TvRoute, showPlaying: Boolean, playing: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    val width by animateDpAsState(if (expanded) 232.dp else 88.dp, label = "rail")
    Column(
        Modifier.width(width).fillMaxHeight()
            .background(if (expanded) Rehla.colors.elevated else MaterialTheme.colorScheme.background)
            .onFocusChanged { expanded = it.hasFocus }
            .padding(vertical = TvV, horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.height(48.dp).padding(start = 6.dp), contentAlignment = Alignment.CenterStart) {
            Image(painterResource(R.drawable.logo_ar), null, Modifier.height(30.dp))
        }
        Spacer(Modifier.height(18.dp))
        tabs.forEach { t ->
            RailItem(stringResource(t.label), t.icon, selected = root == t.route, expanded = expanded) { nav.tab(t.route) }
        }
        if (showPlaying) {
            Spacer(Modifier.height(10.dp))
            RailItem(stringResource(R.string.now_playing), Icons.Rounded.Equalizer, selected = false, expanded = expanded,
                accent = playing) { nav.go(TvRoute.Player) }
        }
        Spacer(Modifier.weight(1f))
        RailItem(stringResource(R.string.tv_settings), Icons.Rounded.Settings, selected = root == TvRoute.Settings, expanded = expanded) { nav.tab(TvRoute.Settings) }
    }
}

@Composable
private fun RailItem(label: String, icon: ImageVector, selected: Boolean, expanded: Boolean, accent: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> RehlaPalette.Blush
        selected -> RehlaPalette.Plum
        else -> Color.Transparent
    }
    val fg = when {
        focused -> Color(0xFF2A0F24)
        selected || accent -> RehlaPalette.Pink
        else -> Rehla.colors.textSecondary
    }
    Row(
        Modifier.fillMaxWidth().height(48.dp)
            .onFocusChanged { focused = it.isFocused }
            .tvFocus(RoundedCornerShape(24.dp), onClick, scale = 1.03f)
            .background(bg, RoundedCornerShape(24.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = fg, modifier = Modifier.size(24.dp))
        if (expanded) {
            Spacer(Modifier.width(14.dp))
            Text(label, color = if (focused) fg else MaterialTheme.colorScheme.onSurface, maxLines = 1,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium))
        }
    }
}

/** "12 Surahs"-style counts, shared by TV screens. */
@Composable
fun surahCount(n: Int) = pluralStringResource(R.plurals.surahs, n, n)
