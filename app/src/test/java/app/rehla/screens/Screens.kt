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
import org.robolectric.annotation.Config

class Screens : ScreenshotBase() {
    private fun prayerVm() = PrayerViewModel(settings,
        LocationRepository(ApplicationProvider.getApplicationContext()),
        PrayerNotificationScheduler(ApplicationProvider.getApplicationContext(), settings))

    @Test fun onboardingWelcome() = shot("01_onboarding_welcome", advanceMs = 3_000) { OnboardingScreen(onFinished = {}, prayerVm = prayerVm()) }

    /** Home as it appears in the app shell: content, mini-player and bottom bar. */
    @androidx.compose.runtime.Composable
    private fun HomeShell() {
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                HomeScreen(androidx.compose.foundation.layout.PaddingValues(bottom = androidx.compose.ui.unit.Dp(80f)), {}, {}, {}, {}, {}, {},
                    vm = HomeViewModel(library, settings))
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) {
                    MiniPlayer(onExpand = {}, modifier = androidx.compose.ui.Modifier.padding(bottom = androidx.compose.ui.unit.Dp(6f)))
                }
            }
            BottomBarContent(0) {}
        }
    }

    @Test fun home() { playing(); shot("02_home") { HomeShell() } }

    @Test fun explore() = shot("03_explore_surahs") { ExploreScreen(pad, {}, {}) }

    @Test fun surah() { playing(); shot("04_surah_kahf") { SurahScreen(18, pad, {}, {}) } }

    @Test fun reciter() = shot("05_reciter_husary") { ReciterScreen("mp3quran:118", null, pad, {}) }

    @Test fun player() { playing(); shot("06_player") { PlayerScreen({}, {}) } }

    @Test fun prayer() = shot("07_prayer") { PrayerScreen(pad, {}, {}, prayerVm()) }

    @Test fun library() = shot("08_library") { LibraryScreen(pad, {}, {}, {}, {}, {}, vm = LibraryViewModel(library)) }

    @Test fun downloads() = shot("09_downloads") { DownloadsScreen(pad, {}, {}) }

    @Test fun homeLight() { playing(); shot("10_home_light", theme = ThemeMode.Light) { HomeShell() } }

    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    @Test fun homeArabic() { playing(); shot("11_home_arabic", arabic = true) { HomeShell() } }

    @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    @Test fun playerArabic() { playing(); shot("12_player_arabic", arabic = true) { PlayerScreen({}, {}) } }

    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test fun playerSmallPhone() { playing(); shot("13_player_small") { PlayerScreen({}, {}) } }
}
