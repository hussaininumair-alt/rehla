package app.rehla.data.provider

import app.rehla.data.model.DownloadPolicy
import app.rehla.data.model.ProviderId
import app.rehla.data.model.RecitationStyle
import app.rehla.data.model.Reciter
import app.rehla.data.model.Recording
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MP3Quran.net API v3 (https://mp3quran.net/eng/api).
 *
 * Audio files live at `{moshaf.server}{surah:3 digits}.mp3`; verified against
 * the live CDN (HTTP 200, audio/mpeg, Content-Length and byte-range support).
 */
@Singleton
class Mp3QuranProvider @Inject constructor(
    private val http: OkHttpClient,
    private val json: Json,
) : AudioProvider {

    override val id = ProviderId.Mp3Quran

    /**
     * MP3Quran.net offers per-Surah download links on its own site. Rehla only
     * stores files in app-private storage for the user's own offline listening and
     * never re-hosts them. Confirm this with MP3Quran before a commercial release;
     * switching to [DownloadPolicy.StreamOnly] here disables downloads app-wide.
     */
    private val downloadPolicy = DownloadPolicy.PersonalOffline

    override suspend fun fetchCatalogue(): List<Reciter> = coroutineScope {
        val en = async { json.decodeFromString<RecitersResponse>(http.getString("$BASE/reciters?language=eng")) }
        val ar = async { json.decodeFromString<RecitersResponse>(http.getString("$BASE/reciters?language=ar")) }
        val types = async { json.decodeFromString<MoshafTypesResponse>(http.getString("$BASE/moshaf?language=eng")) }
        map(en.await(), ar.await(), types.await())
    }

    internal fun map(en: RecitersResponse, ar: RecitersResponse, types: MoshafTypesResponse): List<Reciter> {
        val arById = ar.reciters.associateBy { it.id }
        // moshaf_type in a reciter entry == the "id" of /moshaf; that entry's moshaf_id is the style.
        val styleIdByType = types.riwayat.associate { it.id to it.moshafId }
        return en.reciters.mapNotNull { r ->
            val arR = arById[r.id]
            val arMoshaf = arR?.moshaf.orEmpty().associateBy { it.id }
            val reciterId = "${id.key}:${r.id}"
            val recordings = r.moshaf.mapNotNull { m ->
                val surahs = m.surahList.split(',').mapNotNull { it.trim().toIntOrNull() }
                    .filter { it in 1..114 }.distinct().sorted()
                if (surahs.isEmpty() || m.server.isBlank()) return@mapNotNull null
                val labelEn = m.name.trim()
                val labelAr = arMoshaf[m.id]?.name?.trim().orEmpty().ifBlank { labelEn }
                Recording(
                    id = "${id.key}:${r.id}:${m.id}",
                    reciterId = reciterId,
                    provider = id,
                    providerRecordingId = m.id.toString(),
                    riwayahKey = "${id.key}-rw-${m.rewayaId}",
                    riwayahEn = cleanRiwayahEn(labelEn.substringBefore(" - ")),
                    riwayahAr = labelAr.substringBefore(" - ").trim(),
                    style = when (styleIdByType[m.moshafType]) {
                        1 -> RecitationStyle.Murattal
                        2 -> RecitationStyle.Mujawwad
                        3 -> RecitationStyle.Muallim
                        else -> RecitationStyle.Other
                    },
                    labelEn = labelEn.substringAfter(" - ", "").trim().let(::cleanStyleEn),
                    labelAr = labelAr.substringAfter(" - ", "").trim(),
                    surahs = surahs,
                    server = m.server.trim().let { if (it.endsWith('/')) it else "$it/" },
                    downloadPolicy = downloadPolicy,
                )
            }
            if (recordings.isEmpty()) null
            else Reciter(
                id = reciterId,
                nameEn = r.name.replace(Regex("\\s+"), " ").trim(),
                nameAr = arR?.name?.replace(Regex("\\s+"), " ")?.trim().orEmpty(),
                recordings = recordings,
            )
        }
    }

    override suspend fun audioUrl(recording: Recording, surahId: Int): String =
        recording.server + surahId.toString().padStart(3, '0') + ".mp3"

    @Serializable
    internal data class RecitersResponse(val reciters: List<ReciterDto> = emptyList())

    @Serializable
    internal data class ReciterDto(
        val id: Int,
        val name: String = "",
        val moshaf: List<MoshafDto> = emptyList(),
    )

    @Serializable
    internal data class MoshafDto(
        val id: Int,
        val name: String = "",
        val server: String = "",
        @SerialName("surah_total") val surahTotal: Int = 0,
        @SerialName("moshaf_type") val moshafType: Int = 0,
        @SerialName("rewaya_id") val rewayaId: Int = 0,
        @SerialName("surah_list") val surahList: String = "",
    )

    @Serializable
    internal data class MoshafTypesResponse(val riwayat: List<MoshafTypeDto> = emptyList())

    @Serializable
    internal data class MoshafTypeDto(
        val id: Int,
        @SerialName("moshaf_id") val moshafId: Int = 0,
        val name: String = "",
    )

    companion object {
        const val BASE = "https://www.mp3quran.net/api/v3"

        /** "Rewayat Hafs A'n Assem" -> "Hafs an Assem". Wording only; never changes which riwayah. */
        internal fun cleanRiwayahEn(s: String) = s.trim()
            .removePrefix("Rewayat ").replace(" A'n ", " an ").replace(Regex("\\s+"), " ").trim()

        internal fun cleanStyleEn(s: String) = when (s) {
            "Almusshaf Al Mojawwad" -> "Mujawwad"
            "Almusshaf Al Mo'lim" -> "Muallim (teaching)"
            else -> s
        }
    }
}
