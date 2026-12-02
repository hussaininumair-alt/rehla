package app.rehla.ui.prayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rehla.data.prefs.AsrMethod
import app.rehla.data.prefs.HighLatitude
import app.rehla.data.prefs.PrayerMethod
import app.rehla.data.prefs.PrayerName
import app.rehla.data.prefs.PrayerSettings
import app.rehla.data.prefs.SavedLocation
import app.rehla.data.prefs.SettingsRepository
import app.rehla.prayer.DayTimes
import app.rehla.prayer.HijriDate
import app.rehla.prayer.LocationRepository
import app.rehla.prayer.Place
import app.rehla.prayer.PrayerCalculator
import app.rehla.prayer.PrayerNotificationScheduler
import app.rehla.widget.Widgets
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject

data class PrayerUi(
    val settings: PrayerSettings,
    val today: DayTimes?,
    val next: Pair<PrayerName, Instant>?,
    val hijri: HijriDate,
    val now: Instant,
)

sealed interface LocateState {
    data object Idle : LocateState
    data object Locating : LocateState
    data object NoPermission : LocateState
    data object Disabled : LocateState
    data object Failed : LocateState
}

@HiltViewModel
class PrayerViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val location: LocationRepository,
    private val scheduler: PrayerNotificationScheduler,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
) : ViewModel() {

    private val ticker = flow { while (true) { emit(Instant.now()); delay(1_000) } }

    val ui: StateFlow<PrayerUi?> = combine(settingsRepo.settings.map { it.prayer }, ticker) { s, now ->
        val zone = ZoneId.systemDefault()
        val date = LocalDate.ofInstant(now, zone)
        PrayerUi(s, PrayerCalculator.day(s, date, zone), PrayerCalculator.next(s, now, zone), PrayerCalculator.hijri(date, s.hijriOffsetDays), now)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _locate = MutableStateFlow<LocateState>(LocateState.Idle)
    val locate: StateFlow<LocateState> = _locate.asStateFlow()

    private val _results = MutableStateFlow<List<Place>>(emptyList())
    val results: StateFlow<List<Place>> = _results.asStateFlow()
    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()
    private var searchJob: Job? = null

    val geocoderAvailable get() = location.geocoderAvailable()
    fun hasLocationPermission() = location.hasPermission()

    init {
        // Recalculate notification alarms whenever anything that affects times changes.
        viewModelScope.launch {
            settingsRepo.settings.map { it.prayer }.distinctUntilChanged().drop(1).collect {
                scheduler.reschedule()
                Widgets.updatePrayer(context)
            }
        }
    }

    /** Uses the device position; [onDone] is called with true when a location was saved. */
    fun useCurrentLocation(fallbackName: String, onDone: (Boolean) -> Unit = {}) = viewModelScope.launch {
        if (!location.hasPermission()) { _locate.value = LocateState.NoPermission; onDone(false); return@launch }
        if (!location.isLocationEnabled()) { _locate.value = LocateState.Disabled; onDone(false); return@launch }
        _locate.value = LocateState.Locating
        val fix = location.currentLocation()
        if (fix == null) { _locate.value = LocateState.Failed; onDone(false); return@launch }
        settingsRepo.setLocation(location.toSavedLocation(fix.latitude, fix.longitude, manual = false,
            fallbackName = String.format(Locale.US, "%.3f, %.3f", fix.latitude, fix.longitude).ifBlank { fallbackName }))
        _locate.value = LocateState.Idle
        onDone(true)
    }

    fun search(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) { _results.value = emptyList(); return }
        searchJob = viewModelScope.launch {
            delay(350)
            _searching.value = true
            _results.value = location.search(query.trim())
            _searching.value = false
        }
    }

    fun choose(place: Place) = viewModelScope.launch {
        settingsRepo.setLocation(SavedLocation(place.latitude, place.longitude, place.name, true, java.util.TimeZone.getDefault().id))
    }

    fun setManual(lat: Double, lng: Double, name: String) = viewModelScope.launch {
        settingsRepo.setLocation(SavedLocation(lat, lng, name, true, java.util.TimeZone.getDefault().id))
    }

    fun setMethod(m: PrayerMethod) = viewModelScope.launch { settingsRepo.setPrayerMethod(m) }
    fun setAsr(a: AsrMethod) = viewModelScope.launch { settingsRepo.setAsr(a) }
    fun setHighLatitude(h: HighLatitude) = viewModelScope.launch { settingsRepo.setHighLatitude(h) }
    fun setAdjustment(p: PrayerName, m: Int) = viewModelScope.launch { settingsRepo.setAdjustment(p, m) }
    fun setUse24h(v: Boolean) = viewModelScope.launch { settingsRepo.setUse24h(v) }
    fun setHijriOffset(d: Int) = viewModelScope.launch { settingsRepo.setHijriOffset(d) }
    fun toggleNotify(p: PrayerName, current: Set<PrayerName>) = viewModelScope.launch {
        settingsRepo.setNotify(if (p in current) current - p else current + p)
    }
    fun canPostNotifications() = scheduler.canPostNotifications()
    fun canScheduleExact() = scheduler.canScheduleExact()
    fun reschedule() = viewModelScope.launch { scheduler.reschedule() }

    companion object {
        /** A sensible default by country; the user always confirms or changes it. */
        fun suggestedMethod(country: String): Pair<PrayerMethod, AsrMethod> = when (country.uppercase()) {
            "SA", "YE", "BH", "OM" -> PrayerMethod.UmmAlQura to AsrMethod.Standard
            "EG", "SY", "LB", "IQ", "SD", "LY", "JO", "PS" -> PrayerMethod.Egyptian to AsrMethod.Standard
            "PK", "IN", "BD", "AF" -> PrayerMethod.Karachi to AsrMethod.Hanafi
            "US", "CA" -> PrayerMethod.NorthAmerica to AsrMethod.Standard
            "AE" -> PrayerMethod.Dubai to AsrMethod.Standard
            "KW" -> PrayerMethod.Kuwait to AsrMethod.Standard
            "QA" -> PrayerMethod.Qatar to AsrMethod.Standard
            "SG", "MY", "ID", "BN" -> PrayerMethod.Singapore to AsrMethod.Standard
            "TR" -> PrayerMethod.Turkey to AsrMethod.Hanafi
            "GB", "IE" -> PrayerMethod.MoonsightingCommittee to AsrMethod.Standard
            else -> PrayerMethod.MuslimWorldLeague to AsrMethod.Standard
        }
    }
}
