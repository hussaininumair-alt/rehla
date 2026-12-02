package app.rehla.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.width
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.ui.LocalApp
import app.rehla.ui.downloads.DownloadsScreen
import app.rehla.ui.explore.CollectionScreen
import app.rehla.ui.explore.ExploreScreen
import app.rehla.ui.explore.SurahScreen
import app.rehla.ui.home.HomeScreen
import app.rehla.ui.library.FavoritesScreen
import app.rehla.ui.library.HistoryScreen
import app.rehla.ui.library.LibraryScreen
import app.rehla.ui.library.PlaylistScreen
import app.rehla.ui.player.MiniPlayer
import app.rehla.ui.player.PlayerScreen
import app.rehla.ui.prayer.LocationScreen
import app.rehla.ui.prayer.PrayerScreen
import app.rehla.ui.prayer.PrayerSettingsScreen
import app.rehla.ui.reciters.ReciterScreen
import app.rehla.ui.reader.ReaderScreen
import app.rehla.ui.settings.DocumentScreen
import app.rehla.ui.settings.ReciterPickerScreen
import app.rehla.ui.settings.SettingsScreen
import kotlin.reflect.KClass

private data class Tab(val route: Any, val cls: KClass<*>, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    Tab(HomeRoute, HomeRoute::class, R.string.nav_home, Icons.Outlined.Home, Icons.Rounded.Home),
    Tab(ExploreRoute, ExploreRoute::class, R.string.nav_explore, Icons.Outlined.Explore, Icons.Rounded.Explore),
    Tab(LibraryRoute, LibraryRoute::class, R.string.nav_library, Icons.Outlined.LibraryMusic, Icons.Rounded.LibraryMusic),
    Tab(PrayerRoute, PrayerRoute::class, R.string.nav_prayer, Icons.Outlined.WbTwilight, Icons.Rounded.WbTwilight),
)

@Composable
fun RehlaRoot(startDestination: String?, onDestinationHandled: () -> Unit) {
    val app = LocalApp.current
    val nav = rememberNavController()
    val player by app.playerState.collectAsState()
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        app.messages.collect { m ->
            val text = if (m.arg != null) context.getString(m.text, m.arg) else context.getString(m.text)
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }
    LaunchedEffect(startDestination) {
        if (startDestination == "prayer") { nav.navigateTab(PrayerRoute); playerOpen = false; onDestinationHandled() }
        if (startDestination == "player" && player.hasMedia) { playerOpen = true; onDestinationHandled() }
        if (startDestination?.startsWith("reader:") == true) {
            val (s, v) = startDestination.removePrefix("reader:").split(':').map { it.toIntOrNull() ?: 0 }.let { it.getOrElse(0) { 1 } to it.getOrElse(1) { 0 } }
            playerOpen = false; nav.navigate(ReaderRoute(s.coerceIn(1, 114), v)); onDestinationHandled()
        }
    }
    BackHandler(enabled = playerOpen) { playerOpen = false }

    val hasMini = player.hasMedia
    // Content scrolls under the floating chrome; reserve enough room to reach the last item.
    val navInset = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomInset = PaddingValues(bottom = navInset + (if (hasMini) 160.dp else 96.dp))

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                NavHost(
                    nav, startDestination = HomeRoute,
                    enterTransition = { fadeIn(tween(220)) }, exitTransition = { fadeOut(tween(160)) },
                    popEnterTransition = { fadeIn(tween(220)) }, popExitTransition = { fadeOut(tween(160)) },
                ) {
                    val openReciter = { id: String -> nav.navigate(ReciterRoute(id)) }
                    val openSurah = { id: Int -> nav.navigate(SurahRoute(id)) }
                    val back: () -> Unit = { nav.popBackStack() }
                    composable<HomeRoute> {
                        HomeScreen(bottomInset,
                            onOpenSettings = { nav.navigate(SettingsRoute) }, onOpenReciter = openReciter, onOpenSurah = openSurah,
                            onOpenCollection = { nav.navigate(CollectionRoute(it.name)) }, onOpenPrayer = { nav.navigateTab(PrayerRoute) },
                            onOpenExplore = { nav.navigateTab(ExploreRoute) },
                            onOpenReader = { s, v -> nav.navigate(ReaderRoute(s, v)) },
                            onOpenFavourites = { nav.navigateTab(LibraryRoute) },
                            onOpenPlaylist = { nav.navigate(PlaylistRoute(it)) })
                    }
                    composable<ExploreRoute> { ExploreScreen(bottomInset, openSurah, openReciter, onOpenCollection = { nav.navigate(CollectionRoute(it.name)) }, onOpenReader = { s, v -> nav.navigate(ReaderRoute(s, v)) }) }
                    composable<LibraryRoute> {
                        LibraryScreen(bottomInset,
                            onOpenDownloads = { nav.navigate(DownloadsRoute) }, onOpenPlaylist = { nav.navigate(PlaylistRoute(it)) },
                            onOpenFavorites = { nav.navigate(FavoritesRoute(it)) }, onOpenHistory = { nav.navigate(HistoryRoute) },
                            onOpenReciter = openReciter)
                    }
                    composable<PrayerRoute> {
                        PrayerScreen(bottomInset, onOpenSettings = { nav.navigate(PrayerSettingsRoute) }, onOpenLocation = { nav.navigate(LocationRoute) })
                    }
                    composable<SurahRoute> { SurahScreen(it.toRoute<SurahRoute>().id, bottomInset, back, openReciter, onRead = { s -> nav.navigate(ReaderRoute(s)) }) }
                    composable<ReciterRoute> { val r = it.toRoute<ReciterRoute>(); ReciterScreen(r.id, r.recordingId, bottomInset, back) }
                    composable<CollectionRoute> { CollectionScreen(it.toRoute<CollectionRoute>().name, bottomInset, back, openReciter, openSurah) }
                    composable<PlaylistRoute> { PlaylistScreen(bottomInset, back, openReciter) }
                    composable<FavoritesRoute> { FavoritesScreen(it.toRoute<FavoritesRoute>().kind, bottomInset, back, openReciter, openSurah) }
                    composable<HistoryRoute> { HistoryScreen(bottomInset, back, openReciter) }
                    composable<DownloadsRoute> { DownloadsScreen(bottomInset, back, openReciter) }
                    composable<SettingsRoute> {
                        SettingsScreen(bottomInset, back,
                            onOpenDownloads = { nav.navigate(DownloadsRoute) }, onOpenPrayerSettings = { nav.navigate(PrayerSettingsRoute) },
                            onOpenDocument = { nav.navigate(DocumentRoute(it)) }, onOpenReciterPicker = { nav.navigate(ReciterPickerRoute) })
                    }
                    composable<PrayerSettingsRoute> { PrayerSettingsScreen(bottomInset, back, onOpenLocation = { nav.navigate(LocationRoute) }) }
                    composable<LocationRoute> { LocationScreen(bottomInset, back) }
                    composable<DocumentRoute> { DocumentScreen(it.toRoute<DocumentRoute>().doc, bottomInset, back) }
                    composable<ReciterPickerRoute> { ReciterPickerScreen(bottomInset, back) }
                    composable<ReaderRoute> { ReaderScreen(bottomInset, back) }
                }
                // Soft fade so content dissolves under the floating chrome instead of being cut off.
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(navInset + if (hasMini) 170.dp else 110.dp)
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to androidx.compose.ui.graphics.Color.Transparent,
                        0.35f to MaterialTheme.colorScheme.background, 1f to MaterialTheme.colorScheme.background)))
                Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 10.dp)) {
                    SnackbarHost(snackbar)
                    AnimatedVisibility(hasMini, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                        MiniPlayer(onExpand = { playerOpen = true }, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp))
                    }
                    BottomBar(nav)
                }
            }
        }

        AnimatedVisibility(
            visible = playerOpen && hasMini,
            // Rises from the mini-player's position and settles to full size.
            enter = slideInVertically(tween(360, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220)) +
                androidx.compose.animation.scaleIn(tween(360, easing = FastOutSlowInEasing), initialScale = 0.94f,
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)),
            exit = slideOutVertically(tween(280, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(220)),
        ) {
            PlayerScreen(onCollapse = { playerOpen = false }, onOpenReciter = { playerOpen = false; nav.navigate(ReciterRoute(it)) },
                onReadAlong = { s -> playerOpen = false; nav.navigate(ReaderRoute(s)) })
        }
    }
}

private fun NavHostController.navigateTab(route: Any) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun BottomBar(nav: NavHostController) {
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val selected = tabs.indexOfFirst { tab -> dest?.hierarchy?.any { it.hasRoute(tab.cls) } == true }
    BottomBarContent(selected) { i ->
        if (i != selected) nav.navigateTab(tabs[i].route) else nav.popBackStack(tabs[i].route, inclusive = false)
    }
}

/** Floating pill navigation, also rendered directly by screenshot tests. */
@Composable
internal fun BottomBarContent(selectedIndex: Int, onSelect: (Int) -> Unit) {
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        color = Rehla.colors.elevated, shadowElevation = 10.dp, tonalElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, Rehla.colors.border),
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(64.dp),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { i, tab ->
                val selected = i == selectedIndex
                val pill by androidx.compose.animation.core.animateFloatAsState(if (selected) 1f else 0f,
                    androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 500f), label = "pill")
                val label = stringResource(tab.label)
                Box(
                    Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                        .selectable(selected = selected, role = Role.Tab) { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.fillMaxSize().graphicsLayer { scaleX = 0.6f + 0.4f * pill; alpha = pill }
                        .background(Rehla.colors.highlight, androidx.compose.foundation.shape.RoundedCornerShape(20.dp)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(if (selected) tab.selectedIcon else tab.icon, label, Modifier.size(22.dp),
                            tint = if (selected) MaterialTheme.colorScheme.onSurface else Rehla.colors.textTertiary)
                        if (selected) Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}
