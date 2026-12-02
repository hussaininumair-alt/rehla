package app.rehla.data.model

import androidx.compose.runtime.Immutable

enum class Revelation { Makkah, Madinah }

@Immutable
data class Surah(
    val id: Int,
    val nameArabic: String,
    val nameSimple: String,
    val nameTranslated: String,
    val revelation: Revelation,
    val revelationOrder: Int,
    val versesCount: Int,
)

/** Where a recording's audio comes from. */
enum class ProviderId(val key: String, val displayName: String, val website: String) {
    Mp3Quran("mp3quran", "MP3Quran.net", "https://mp3quran.net"),
    QuranCom("qurancom", "Quran.com (Quran Foundation)", "https://quran.com"),
    ;
    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: Mp3Quran
    }
}

/**
 * What the provider permits for offline use. This is a property of the source,
 * not of the recording's reachability: a stream URL alone never implies download rights.
 */
enum class DownloadPolicy {
    /** Personal, on-device offline listening from the provider's own servers. No redistribution. */
    PersonalOffline,
    /** Streaming only. */
    StreamOnly,
}

/** Normalised recitation style. [Other] keeps the provider's own label. */
enum class RecitationStyle { Murattal, Mujawwad, Muallim, Other }

/**
 * A complete recording set ("moshaf") by one reciter in one riwayah and style.
 * Riwayah and style come from the provider; Rehla never infers them.
 */
@Immutable
data class Recording(
    val id: String,
    val reciterId: String,
    val provider: ProviderId,
    val providerRecordingId: String,
    val riwayahKey: String,
    val riwayahEn: String,
    val riwayahAr: String,
    val style: RecitationStyle,
    val labelEn: String,
    val labelAr: String,
    val surahs: List<Int>,
    val server: String,
    val downloadPolicy: DownloadPolicy,
) {
    val isComplete: Boolean get() = surahs.size == 114
    fun has(surahId: Int) = surahId in surahs
}

@Immutable
data class Reciter(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val recordings: List<Recording>,
) {
    fun name(arabic: Boolean) = if (arabic) nameAr.ifBlank { nameEn } else nameEn.ifBlank { nameAr }
    val initials: String
        get() = nameEn.split(' ', '-').filter { it.isNotBlank() && it.first().isUpperCase() }
            .let { parts -> (parts.firstOrNull()?.take(1).orEmpty() + parts.drop(1).lastOrNull()?.take(1).orEmpty()) }
            .ifBlank { nameEn.take(1) }
    val styles: Set<RecitationStyle> get() = recordings.map { it.style }.toSet()
    val riwayat: Set<String> get() = recordings.map { it.riwayahKey }.toSet()
    val surahCount: Int get() = recordings.flatMap { it.surahs }.toSet().size
}

/** One playable item: a Surah from a specific recording. */
@Immutable
data class Track(
    val recordingId: String,
    val surahId: Int,
) {
    val key: String get() = "$recordingId|$surahId"

    companion object {
        fun fromKey(key: String): Track? {
            val i = key.lastIndexOf('|')
            if (i <= 0) return null
            return key.substring(i + 1).toIntOrNull()?.let { Track(key.substring(0, i), it) }
        }
    }
}

