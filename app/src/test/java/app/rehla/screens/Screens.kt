package app.rehla.screens

import app.rehla.data.prefs.ThemeMode
import app.rehla.ui.downloads.DownloadsScreen
import app.rehla.ui.explore.ExploreScreen
import app.rehla.ui.explore.SurahScreen
import app.rehla.ui.library.LibraryScreen
import app.rehla.ui.nav.BottomBarContent
import app.rehla.ui.home.HomeScreen
import app.rehla.ui.player.MiniPlayer
import app.rehla.ui.library.LibraryViewModel
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import app.rehla.ui.onboarding.OnboardingScreen
import app.rehla.ui.player.PlayerScreen
import app.rehla.ui.prayer.PrayerScreen
import app.rehla.ui.prayer.PrayerViewModel
import app.rehla.ui.reciters.ReciterScreen
import app.rehla.ui.home.HomeViewModel
import app.rehla.data.prefs.SettingsRepository
import app.rehla.prayer.LocationRepository
import app.rehla.prayer.PrayerNotificationScheduler
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import org.robolectric.annotation.Config

class Screens : ScreenshotBase() {
    private fun prayerVm() = PrayerViewModel(settings,
        LocationRepository(ApplicationProvider.getApplicationContext()),
        PrayerNotificationScheduler(ApplicationProvider.getApplicationContext(), settings), ApplicationProvider.getApplicationContext())

    @Test fun onboardingWelcome() = shot("01_onboarding_welcome", advanceMs = 3_000) { OnboardingScreen(onFinished = {}, prayerVm = prayerVm()) }

    /** Home as it appears in the app shell: content under a floating mini-player and navigation bar. */
    @androidx.compose.runtime.Composable
    private fun HomeShell(category: app.rehla.ui.home.HomeCategory = app.rehla.ui.home.HomeCategory.All) {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
            HomeScreen(androidx.compose.foundation.layout.PaddingValues(bottom = androidx.compose.ui.unit.Dp(170f)), {}, {}, {}, {}, {}, {},
                initialCategory = category, vm = HomeViewModel(library, settings))
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = androidx.compose.ui.unit.Dp(10f))) {
                MiniPlayer(onExpand = {}, modifier = androidx.compose.ui.Modifier.padding(horizontal = androidx.compose.ui.unit.Dp(6f), vertical = androidx.compose.ui.unit.Dp(6f)))
                BottomBarContent(0) {}
            }
        }
    }

    @Test fun homeJuz() { playing(); shot("30_home_juz") { HomeShell(app.rehla.ui.home.HomeCategory.Juz) } }

    @Config(qualifiers = "w411dp-h2400dp-xxhdpi")
    @Test fun homeFull() { playing(); shot("31_home_full_page") { HomeShell() } }

    @Test fun home() { playing(); shot("02_home") { HomeShell() } }

    @Test fun explore() = shot("03_explore_surahs") { ExploreScreen(pad, {}, {}) }

    @Test fun surah() { playing(); shot("04_surah_kahf") { SurahScreen(18, pad, {}, {}) } }

    @Test fun reciter() = shot("05_reciter_husary") { ReciterScreen("mp3quran:118", null, pad, {}) }

    @Test fun player() { playing(); shot("06_player") { PlayerScreen({}, {}) } }

    @Test fun prayer() = shot("07_prayer") { PrayerScreen(pad, {}, {}, prayerVm()) }

    @Test fun library() = shot("08_library") { LibraryScreen(pad, {}, {}, {}, {}, {}, vm = LibraryViewModel(library)) }

    @Test fun downloads() = shot("09_downloads") { DownloadsScreen(pad, {}, {}) }

    @Test fun homeLight() { playing(); shot("10_home_light", theme = ThemeMode.Light) { HomeShell() } }

    @Test fun playerLight() { playing(); shot("17_player_light", theme = ThemeMode.Light) { PlayerScreen({}, {}) } }

    @Test fun readerLight() = readerVm(18, listOf(20)).let { rv -> shot("18_reader_light", theme = ThemeMode.Light, advanceMs = 2_000) { app.rehla.ui.reader.ReaderScreen(pad, {}, rv) } }

    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    @Test fun homeArabic() { playing(); shot("11_home_arabic", arabic = true) { HomeShell() } }

    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    @Test fun playerArabic() { playing(); shot("12_player_arabic", arabic = true) { PlayerScreen({}, {}) } }

    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test fun playerSmallPhone() { playing(); shot("13_player_small") { PlayerScreen({}, {}) } }

    private fun readerVm(surah: Int, translations: List<Int>) = run {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        kotlinx.coroutines.runBlocking { settings.setTranslations(translations) }
        val quran = app.rehla.quran.QuranRepository(ctx, app.rehla.data.repo.SurahRepository(ctx, app.rehla.Fixtures.json), okhttp3.OkHttpClient(), app.rehla.Fixtures.json)
        val timings = app.rehla.quran.VerseTimingRepository(ctx, okhttp3.OkHttpClient(), app.rehla.Fixtures.json, vm.catalogRepo)
        app.rehla.ui.reader.ReaderViewModel(androidx.lifecycle.SavedStateHandle(mapOf("surah" to surah, "verse" to 0)), quran, timings, settings, player, ctx).also { rv ->
            // Keep a subscriber so the shared state is loaded before composing (the pulsing placeholder never lets the test clock idle).
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch { rv.state.collect {} }
            val end = System.currentTimeMillis() + 10_000
            while (rv.state.value == null && System.currentTimeMillis() < end) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); Thread.sleep(25) }
        }
    }

    @Test fun reader() = readerVm(18, listOf(20)).let { rv -> shot("14_reader_kahf", advanceMs = 2_000) { app.rehla.ui.reader.ReaderScreen(pad, {}, rv) } }

    @Test fun readerUrdu() = readerVm(1, listOf(20, 234)).let { rv -> shot("15_reader_urdu", advanceMs = 2_000) { app.rehla.ui.reader.ReaderScreen(pad, {}, rv) } }

    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    @Test fun readerArabic() = readerVm(112, emptyList()).let { rv -> shot("16_reader_arabic", arabic = true, advanceMs = 2_000) { app.rehla.ui.reader.ReaderScreen(pad, {}, rv) } }

    @Test fun settingsScreen() = shot("19_settings") { app.rehla.ui.settings.SettingsScreen(pad, {}, {}, {}, {}, {}, vm = settingsVm()) }

    @Test fun prayerSettings() = shot("20_prayer_settings") { app.rehla.ui.prayer.PrayerSettingsScreen(pad, {}, {}, prayerVm()) }

    @Test fun location() = shot("21_location") { app.rehla.ui.prayer.LocationScreen(pad, {}, prayerVm()) }

    @Test fun collection() = shot("22_collection_haramain") { app.rehla.ui.explore.CollectionScreen("Haramain", pad, {}, {}, {}) }

    @Test fun shortSurahs() = shot("23_collection_short_surahs") { app.rehla.ui.explore.CollectionScreen("ShortSurahs", pad, {}, {}, {}) }

    @Test fun favourites() = shot("24_favourite_reciters") { app.rehla.ui.library.FavoritesScreen("reciters", pad, {}, {}, {}) }

    @Test fun history() {
        val lvm = LibraryViewModel(library)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch { lvm.history.collect {} }
        Thread.sleep(500)
        shot("25_history") { app.rehla.ui.library.HistoryScreen(pad, {}, {}, vm = lvm) }
    }

    @Test fun playlist() {
        val id = kotlinx.coroutines.runBlocking { library.playlists.first().first().id }
        val pvm = app.rehla.ui.library.PlaylistViewModel(library, androidx.lifecycle.SavedStateHandle(mapOf("id" to id)))
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch { pvm.items.collect {} }
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch { pvm.playlist.collect {} }
        Thread.sleep(500)
        shot("26_playlist") { app.rehla.ui.library.PlaylistScreen(pad, {}, {}, pvm) }
    }

    @Test fun prayerLight() = shot("27_prayer_light", theme = ThemeMode.Light) { PrayerScreen(pad, {}, {}, prayerVm()) }

    @Test fun libraryLight() = shot("28_library_light", theme = ThemeMode.Light) { LibraryScreen(pad, {}, {}, {}, {}, {}, vm = LibraryViewModel(library)) }

    @Test fun reciterLight() = shot("29_reciter_light", theme = ThemeMode.Light) { ReciterScreen("mp3quran:123", null, pad, {}) }

    private fun settingsVm() = app.rehla.ui.settings.SettingsViewModel(settings,
        app.rehla.download.DownloadRepository(ApplicationProvider.getApplicationContext(), db.downloadDao(), vm.catalogRepo, settings))

    @Test fun exploreSurahs() = shot("32_explore_surah_list") { ExploreScreen(pad, {}, {}, initialTab = app.rehla.ui.explore.ExploreTab.Surahs) }
}
