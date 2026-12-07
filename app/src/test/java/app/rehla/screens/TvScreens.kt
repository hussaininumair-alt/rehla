package app.rehla.screens

import androidx.test.core.app.ApplicationProvider
import app.rehla.prayer.LocationRepository
import app.rehla.prayer.PrayerNotificationScheduler
import app.rehla.ui.home.HomeViewModel
import app.rehla.ui.library.LibraryViewModel
import app.rehla.ui.prayer.PrayerViewModel
import app.rehla.ui.tv.TvHomeScreen
import app.rehla.ui.tv.TvLibraryScreen
import app.rehla.ui.tv.TvPrayerScreen
import app.rehla.ui.tv.TvRoot
import app.rehla.ui.tv.TvRoute
import org.junit.Test
import org.robolectric.annotation.Config

/** Android TV screens at 1080p (960×540 dp at xhdpi). */
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvScreens : ScreenshotBase() {
    private fun prayerVm() = PrayerViewModel(settings,
        LocationRepository(ApplicationProvider.getApplicationContext()),
        PrayerNotificationScheduler(ApplicationProvider.getApplicationContext(), settings), ApplicationProvider.getApplicationContext())

    private fun tv(name: String, start: TvRoute) = shot(name, advanceMs = 2_000) {
        TvRoot(start) { r, nav ->
            when (r) {
                TvRoute.Home -> { TvHomeScreen(nav, HomeViewModel(library, settings)); true }
                TvRoute.Library -> { TvLibraryScreen(nav, LibraryViewModel(library)); true }
                TvRoute.Prayer -> { TvPrayerScreen(nav, prayerVm()); true }
                else -> false
            }
        }
    }

    @Test fun home() { playing(); tv("tv_01_home", TvRoute.Home) }
    @Test fun surahs() = tv("tv_02_surahs", TvRoute.Surahs)
    @Test fun reciters() = tv("tv_03_reciters", TvRoute.Reciters)
    @Test fun surah() = tv("tv_04_surah", TvRoute.Surah(18))
    @Test fun reciter() = tv("tv_05_reciter", TvRoute.Reciter("mp3quran:123"))
    @Test fun player() { playing(); tv("tv_06_player", TvRoute.Player) }
    @Test fun prayer() = tv("tv_07_prayer", TvRoute.Prayer)
    @Test fun library() = tv("tv_08_library", TvRoute.Library)
}
