package app.rehla.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rehla.data.local.ProgressEntity
import app.rehla.data.model.Track
import app.rehla.data.prefs.PrayerName
import app.rehla.data.prefs.SettingsRepository
import app.rehla.data.repo.LibraryRepository
import app.rehla.prayer.PrayerCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class NextPrayer(val prayer: PrayerName, val at: Instant)

data class TodayInfo(val hijri: app.rehla.prayer.HijriDate, val next: NextPrayer?)

@HiltViewModel
class HomeViewModel @Inject constructor(
    library: LibraryRepository,
    settings: SettingsRepository,
) : ViewModel() {
    val lastProgress: StateFlow<ProgressEntity?> =
        library.lastProgress.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val recent: StateFlow<List<Track>> =
        library.recentTracks(12).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val minuteTicker = flow { while (true) { emit(Instant.now()); delay(30_000) } }

    val today: StateFlow<TodayInfo?> = combine(settings.settings, minuteTicker) { s, now ->
        val zone = ZoneId.systemDefault()
        TodayInfo(
            hijri = PrayerCalculator.hijri(java.time.LocalDate.ofInstant(now, zone), s.prayer.hijriOffsetDays),
            next = PrayerCalculator.next(s.prayer, now, zone)?.let { NextPrayer(it.first, it.second) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
