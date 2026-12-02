package app.rehla.ui.reader

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rehla.data.model.Track
import app.rehla.data.prefs.ReaderSettings
import app.rehla.data.prefs.SettingsRepository
import app.rehla.playback.PlayerController
import app.rehla.quran.QuranRepository
import app.rehla.quran.TranslationInfo
import app.rehla.quran.VerseTiming
import app.rehla.quran.VerseTimingRepository
import app.rehla.quran.verseAt
import app.rehla.widget.Widgets
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class VerseLine(val number: Int, val arabic: String, val translations: List<Pair<TranslationInfo, String>>)

@Immutable
data class ReaderState(
    val surah: Int,
    val verses: List<VerseLine>,
    val settings: ReaderSettings,
    /** The current track's recording if it is playing this Surah. */
    val playingHere: Track?,
    val activeVerse: Int?,
    val hasTimings: Boolean,
)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val quran: QuranRepository,
    private val timings: VerseTimingRepository,
    private val settings: SettingsRepository,
    private val player: PlayerController,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
) : ViewModel() {
    val surah: Int = savedState.get<Int>("surah") ?: 1
    val startVerse: Int = savedState.get<Int>("verse") ?: 0

    private val readerSettings = settings.settings.map { it.reader }.distinctUntilChanged()

    private val verses = combine(readerSettings.map { it.translations }.distinctUntilChanged(), quran.available) { ids, _ -> ids }
        .map { ids ->
            val base = quran.verses(surah)
            val tr = ids.mapNotNull { id ->
                val info = QuranRepository.CATALOG.firstOrNull { it.id == id } ?: return@mapNotNull null
                quran.translation(id, surah)?.let { info to it }
            }
            base.map { v -> VerseLine(v.number, v.arabic, tr.map { (info, lines) -> info to lines[v.number - 1] }) }
        }

    /** Timings for whatever recording is playing this Surah right now (null when none or not published). */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val currentTimings = player.state.map { it.current?.takeIf { t -> t.surahId == surah } }.distinctUntilChanged()
        .flatMapLatest { t -> flow<Pair<Track?, List<VerseTiming>?>> {
            emit(t to null)
            if (t != null) emit(t to timings.timings(t.recordingId, surah))
        } }

    /** The verse being recited; changes once per verse, not on every position tick. */
    private val activeVerse = combine(currentTimings, player.position) { (track, tm), p ->
        if (track != null && tm != null) tm.verseAt(p.positionMs) else null
    }.distinctUntilChanged()

    val state: StateFlow<ReaderState?> = combine(verses, readerSettings, currentTimings, activeVerse) { v, s, (track, tm), active ->
        ReaderState(
            surah = surah, verses = v, settings = s,
            playingHere = track,
            activeVerse = active,
            hasTimings = tm != null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _downloading = MutableStateFlow<Set<Int>>(emptySet())
    val downloading: StateFlow<Set<Int>> = _downloading.asStateFlow()
    val available = quran.available

    /** Jump the audio to [verse] when the current recording of this Surah has timings. Returns false otherwise. */
    suspend fun seekToVerse(verse: Int): Boolean {
        val t = state.value?.playingHere ?: return false
        val tm = timings.timings(t.recordingId, surah) ?: return false
        val at = tm.firstOrNull { it.verse == verse } ?: return false
        player.seekTo(at.startMs)
        return true
    }

    /** Starts [track] and, once its timings are known, moves to [verse]. */
    fun playFromVerse(track: Track, verse: Int) = viewModelScope.launch {
        val tm = timings.timings(track.recordingId, surah)
        val start = tm?.firstOrNull { it.verse == verse }?.startMs ?: 0L
        player.play(listOf(track))
        if (start > 0) {
            // Wait until the new track is current, then seek.
            player.state.map { it.current }.filterNotNull().map { it == track }.first { it }
            player.seekTo(start)
        }
    }

    fun recordedTimingsAvailable(recordingId: String, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        onResult(timings.timings(recordingId, surah) != null)
    }

    fun saveLastRead(verse: Int) = viewModelScope.launch { settings.setLastRead(surah, verse.coerceAtLeast(1)) }
    fun setArabicSize(sp: Float) = viewModelScope.launch { settings.setArabicSize(sp) }
    fun setFollow(v: Boolean) = viewModelScope.launch { settings.setFollowAudio(v) }

    fun toggleTranslation(id: Int, current: List<Int>) = viewModelScope.launch {
        if (id in current) { settings.setTranslations(current - id); Widgets.updateVerse(context); return@launch }
        if (id !in quran.available.value) {
            _downloading.value = _downloading.value + id
            val ok = quran.download(id)
            _downloading.value = _downloading.value - id
            if (!ok) { _failed.emit(id); return@launch }
        }
        settings.setTranslations(current + id)
        Widgets.updateVerse(context)
    }

    private val _failed = kotlinx.coroutines.flow.MutableSharedFlow<Int>(extraBufferCapacity = 2)
    val failed = _failed
}

