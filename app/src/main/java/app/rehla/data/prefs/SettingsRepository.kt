package app.rehla.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { System, Dark, Light }
enum class RepeatSetting { Off, All, One }

/** Prayer calculation methods supported by the adhan library (plus Diyanet, defined in PrayerCalculator). */
enum class PrayerMethod {
    UmmAlQura, MuslimWorldLeague, Egyptian, Karachi, NorthAmerica,
    Dubai, Kuwait, Qatar, Singapore, Turkey, MoonsightingCommittee,
}

enum class AsrMethod { Standard, Hanafi }
enum class HighLatitude { Auto, MiddleOfNight, SeventhOfNight, TwilightAngle }
enum class PrayerName { Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha }

data class SavedLocation(
    val latitude: Double,
    val longitude: Double,
    val name: String,
    val isManual: Boolean,
    val timeZoneId: String,
)

data class PrayerSettings(
    val location: SavedLocation?,
    val method: PrayerMethod,
    val methodChosen: Boolean,
    val asr: AsrMethod,
    val highLatitude: HighLatitude,
    /** Minutes added to each prayer, indexed by [PrayerName.ordinal]. */
    val adjustments: List<Int>,
    val use24h: Boolean,
    val hijriOffsetDays: Int,
    val notify: Set<PrayerName>,
)

data class ReaderSettings(
    /** Arabic text size in sp. */
    val arabicSize: Float,
    /** Translation edition ids to show under each verse, in display order. */
    val translations: List<Int>,
    val followAudio: Boolean,
    val lastSurah: Int?,
    val lastVerse: Int,
)

data class Settings(
    val onboardingDone: Boolean,
    /** Optional; only used for the greeting. Never leaves the device. */
    val userName: String,
    val language: String,            // "" = follow system, otherwise a BCP-47 tag
    val theme: ThemeMode,
    val defaultRecordingId: String?,
    val playbackSpeed: Float,
    val autoplayNext: Boolean,
    val repeat: RepeatSetting,
    val wifiOnlyDownloads: Boolean,
    val autoDownloadFavorites: Boolean,
    val catalogRefreshedAt: Long,
    val prayer: PrayerSettings,
    val reader: ReaderSettings,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.dataStore

    private object K {
        val onboarding = booleanPreferencesKey("onboarding_done")
        val userName = stringPreferencesKey("user_name")
        val language = stringPreferencesKey("language")
        val theme = stringPreferencesKey("theme")
        val defaultRecording = stringPreferencesKey("default_recording")
        val speed = floatPreferencesKey("speed")
        val autoplay = booleanPreferencesKey("autoplay_next")
        val repeat = stringPreferencesKey("repeat")
        val wifiOnly = booleanPreferencesKey("wifi_only")
        val autoDl = booleanPreferencesKey("auto_download_favorites")
        val catalogAt = longPreferencesKey("catalog_refreshed_at")
        val lat = doublePreferencesKey("loc_lat")
        val lng = doublePreferencesKey("loc_lng")
        val locName = stringPreferencesKey("loc_name")
        val locManual = booleanPreferencesKey("loc_manual")
        val locTz = stringPreferencesKey("loc_tz")
        val method = stringPreferencesKey("prayer_method")
        val methodChosen = booleanPreferencesKey("prayer_method_chosen")
        val asr = stringPreferencesKey("asr")
        val highLat = stringPreferencesKey("high_lat")
        val adjustments = stringPreferencesKey("adjustments")
        val use24h = booleanPreferencesKey("use_24h")
        val hijriOffset = intPreferencesKey("hijri_offset")
        val notify = stringSetPreferencesKey("notify")
        val arabicSize = floatPreferencesKey("reader_arabic_size")
        val translations = stringPreferencesKey("reader_translations")
        val follow = booleanPreferencesKey("reader_follow")
        val lastSurah = intPreferencesKey("reader_last_surah")
        val lastVerse = intPreferencesKey("reader_last_verse")
    }

    val settings: Flow<Settings> = store.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { p -> p.toSettings() }

    suspend fun current(): Settings = settings.first()

    private inline fun <reified T : Enum<T>> String?.enumOr(default: T): T =
        this?.let { v -> enumValues<T>().firstOrNull { it.name == v } } ?: default

    private fun Preferences.toSettings(): Settings {
        val lat = this[K.lat]; val lng = this[K.lng]
        val location = if (lat != null && lng != null) SavedLocation(
            latitude = lat, longitude = lng,
            name = this[K.locName].orEmpty(),
            isManual = this[K.locManual] ?: false,
            timeZoneId = this[K.locTz] ?: java.util.TimeZone.getDefault().id,
        ) else null
        val adj = this[K.adjustments]?.split(',')?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == PrayerName.entries.size } ?: List(PrayerName.entries.size) { 0 }
        return Settings(
            onboardingDone = this[K.onboarding] ?: false,
            userName = this[K.userName].orEmpty(),
            language = this[K.language].orEmpty(),
            theme = this[K.theme].enumOr(ThemeMode.System),
            defaultRecordingId = this[K.defaultRecording],
            playbackSpeed = this[K.speed] ?: 1f,
            autoplayNext = this[K.autoplay] ?: true,
            repeat = this[K.repeat].enumOr(RepeatSetting.Off),
            wifiOnlyDownloads = this[K.wifiOnly] ?: true,
            autoDownloadFavorites = this[K.autoDl] ?: false,
            catalogRefreshedAt = this[K.catalogAt] ?: 0L,
            prayer = PrayerSettings(
                location = location,
                method = this[K.method].enumOr(PrayerMethod.MuslimWorldLeague),
                methodChosen = this[K.methodChosen] ?: false,
                asr = this[K.asr].enumOr(AsrMethod.Standard),
                highLatitude = this[K.highLat].enumOr(HighLatitude.Auto),
                adjustments = adj,
                use24h = this[K.use24h] ?: false,
                hijriOffsetDays = this[K.hijriOffset] ?: 0,
                notify = this[K.notify]?.mapNotNull { n -> PrayerName.entries.firstOrNull { it.name == n } }?.toSet()
                    ?: emptySet(),
            ),
            reader = ReaderSettings(
                arabicSize = this[K.arabicSize] ?: 28f,
                translations = this[K.translations]?.split(',')?.mapNotNull { it.toIntOrNull() }
                    ?: defaultTranslations(),
                followAudio = this[K.follow] ?: true,
                lastSurah = this[K.lastSurah],
                lastVerse = this[K.lastVerse] ?: 1,
            ),
        )
    }

    /** Saheeh International by default; Jalandhari's Urdu when the device is set to Urdu. */
    private fun defaultTranslations(): List<Int> =
        if (java.util.Locale.getDefault().language == "ur") listOf(234) else listOf(20)

    suspend fun setArabicSize(sp: Float) = store.edit { it[K.arabicSize] = sp.coerceIn(20f, 44f) }
    suspend fun setTranslations(ids: List<Int>) = store.edit { it[K.translations] = ids.joinToString(",") }
    suspend fun setFollowAudio(v: Boolean) = store.edit { it[K.follow] = v }
    suspend fun setLastRead(surah: Int, verse: Int) = store.edit { it[K.lastSurah] = surah; it[K.lastVerse] = verse }

    suspend fun setUserName(name: String) = store.edit { it[K.userName] = name.trim().take(40) }

    suspend fun setOnboardingDone() = store.edit { it[K.onboarding] = true }
    suspend fun setLanguage(tag: String) = store.edit { it[K.language] = tag }
    suspend fun setTheme(mode: ThemeMode) = store.edit { it[K.theme] = mode.name }
    suspend fun setDefaultRecording(id: String?) = store.edit { if (id == null) it.remove(K.defaultRecording) else it[K.defaultRecording] = id }
    suspend fun setPlaybackSpeed(speed: Float) = store.edit { it[K.speed] = speed }
    suspend fun setAutoplayNext(v: Boolean) = store.edit { it[K.autoplay] = v }
    suspend fun setRepeat(r: RepeatSetting) = store.edit { it[K.repeat] = r.name }
    suspend fun setWifiOnly(v: Boolean) = store.edit { it[K.wifiOnly] = v }
    suspend fun setAutoDownloadFavorites(v: Boolean) = store.edit { it[K.autoDl] = v }
    suspend fun setCatalogRefreshedAt(t: Long) = store.edit { it[K.catalogAt] = t }

    suspend fun setLocation(loc: SavedLocation) = store.edit {
        it[K.lat] = loc.latitude; it[K.lng] = loc.longitude; it[K.locName] = loc.name
        it[K.locManual] = loc.isManual; it[K.locTz] = loc.timeZoneId
    }
    suspend fun setPrayerMethod(m: PrayerMethod) = store.edit { it[K.method] = m.name; it[K.methodChosen] = true }
    suspend fun setAsr(a: AsrMethod) = store.edit { it[K.asr] = a.name }
    suspend fun setHighLatitude(h: HighLatitude) = store.edit { it[K.highLat] = h.name }
    suspend fun setAdjustment(prayer: PrayerName, minutes: Int) = store.edit { p ->
        val cur = p[K.adjustments]?.split(',')?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == PrayerName.entries.size }?.toMutableList()
            ?: MutableList(PrayerName.entries.size) { 0 }
        cur[prayer.ordinal] = minutes.coerceIn(-30, 30)
        p[K.adjustments] = cur.joinToString(",")
    }
    suspend fun setUse24h(v: Boolean) = store.edit { it[K.use24h] = v }
    suspend fun setHijriOffset(d: Int) = store.edit { it[K.hijriOffset] = d.coerceIn(-2, 2) }
    suspend fun setNotify(prayers: Set<PrayerName>) = store.edit { it[K.notify] = prayers.map { p -> p.name }.toSet() }
}
