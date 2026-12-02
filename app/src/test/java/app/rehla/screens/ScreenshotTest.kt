package app.rehla.screens

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.rehla.Fixtures
import app.rehla.core.designsystem.RehlaTheme
import app.rehla.data.local.DownloadEntity
import app.rehla.data.local.DownloadStatus
import app.rehla.data.local.RehlaDatabase
import app.rehla.data.model.ProviderId
import app.rehla.data.model.Reciter
import app.rehla.data.model.Recording
import app.rehla.data.model.Track
import app.rehla.data.prefs.SavedLocation
import app.rehla.data.prefs.SettingsRepository
import app.rehla.data.prefs.ThemeMode
import app.rehla.data.provider.AudioProvider
import app.rehla.data.provider.Mp3QuranProvider
import app.rehla.data.repo.CatalogRepository
import app.rehla.data.repo.LibraryRepository
import app.rehla.data.repo.SurahRepository
import app.rehla.download.DownloadRepository
import app.rehla.playback.PlayerController
import app.rehla.playback.PlayerState
import app.rehla.playback.QueueEntry
import app.rehla.playback.TrackResolver
import app.rehla.ui.AppViewModel
import app.rehla.ui.LocalApp
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Fake provider serving the captured MP3Quran catalogue. */
class FixtureProvider : AudioProvider {
    override val id = ProviderId.Mp3Quran
    private val real = Mp3QuranProvider(OkHttpClient(), Fixtures.json)
    override suspend fun fetchCatalogue(): List<Reciter> = real.map(
        Fixtures.json.decodeFromString(Fixtures.read("mp3quran_reciters_eng.json")),
        Fixtures.json.decodeFromString(Fixtures.read("mp3quran_reciters_ar.json")),
        Fixtures.json.decodeFromString(Fixtures.read("mp3quran_moshaf_eng.json")),
    )
    override suspend fun audioUrl(recording: Recording, surahId: Int) = real.audioUrl(recording, surahId)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
abstract class ScreenshotBase {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    protected lateinit var vm: AppViewModel
    protected lateinit var player: PlayerController
    protected lateinit var settings: SettingsRepository
    protected lateinit var library: LibraryRepository
    protected lateinit var db: RehlaDatabase

    protected val alafasy = "mp3quran:123:123"   // Mishary Alafasy, Hafs Murattal
    protected val kahf = Track(alafasy, 18)

    @Before fun build() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, RehlaDatabase::class.java).allowMainThreadQueries().build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        settings = SettingsRepository(context)
        val catalog = CatalogRepository(db.catalogDao(), setOf(FixtureProvider()), settings, scope)
        catalog.refresh()
        catalog.awaitCatalog()
        val surahs = SurahRepository(context, Fixtures.json)
        library = LibraryRepository(db.libraryDao())
        val downloads = DownloadRepository(context, db.downloadDao(), catalog, settings)
        player = PlayerController(context, TrackResolver(catalog, surahs, downloads), library).also { it.connectEnabled = false }
        vm = AppViewModel(catalog, surahs, settings, library, downloads, player)
        seed()
        // Let flows settle.
        Thread.sleep(400)
    }

    private suspend fun seed() {
        settings.setOnboardingDone()
        settings.setUserName("Yusuf")
        settings.setLocation(SavedLocation(51.5074, -0.1278, "London", true, "Europe/London"))
        settings.setPrayerMethod(app.rehla.data.prefs.PrayerMethod.MuslimWorldLeague)
        listOf("mp3quran:123", "mp3quran:54", "mp3quran:112", "mp3quran:118", "mp3quran:102").forEach { library.setFavoriteReciter(it, true) }
        listOf(Track(alafasy, 36), Track("mp3quran:54:54", 55), Track("mp3quran:112:112", 19), Track(alafasy, 67), kahf).forEach { library.recordPlay(it) }
        library.saveProgress(kahf, 14 * 60_000L, 46 * 60_000L + 12_000)
        val now = System.currentTimeMillis()
        fun dl(s: Int, size: Long, status: DownloadStatus = DownloadStatus.Completed, done: Long = size) =
            DownloadEntity(alafasy, s, "mp3quran:123", "", "/nonexistent/$s.mp3", size, done, status, null, now, now)
        db.downloadDao().upsert(dl(1, 837_734)); db.downloadDao().upsert(dl(18, 31_938_492)); db.downloadDao().upsert(dl(36, 15_210_000))
        db.downloadDao().upsert(dl(67, 8_400_000)); db.downloadDao().upsert(dl(2, 92_000_000, DownloadStatus.Running, 42_300_000))
        val pl = library.createPlaylist("Before sleep")
        library.addToPlaylist(pl, listOf(Track(alafasy, 67), Track("mp3quran:54:54", 32), Track(alafasy, 112)))
    }

    protected fun playing() {
        player.setStateForTest(PlayerState(
            connected = true, current = kahf, isPlaying = true, positionMs = 14 * 60_000L + 32_000, durationMs = 46 * 60_000L + 12_000,
            queue = listOf(kahf, Track(alafasy, 19), Track(alafasy, 36)).mapIndexed { i, t -> QueueEntry("${t.key}#$i", t) },
            currentIndex = 0, hasNext = true, hasPrevious = false, speed = 1f,
        ))
    }

    protected fun shot(name: String, theme: ThemeMode = ThemeMode.Dark, arabic: Boolean = false, advanceMs: Long = 1_500, ready: () -> Boolean = { true }, content: @Composable () -> Unit) {
        compose.setContent {
            RehlaTheme(themeMode = theme, arabicUi = arabic) {
                CompositionLocalProvider(LocalApp provides vm) {
                    androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
                }
            }
        }
        compose.waitUntil(15_000) { ready() }
        compose.mainClock.advanceTimeBy(advanceMs)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../screenshots/$name.png")
    }

    protected val pad = PaddingValues(bottom = 24.dp)
}

