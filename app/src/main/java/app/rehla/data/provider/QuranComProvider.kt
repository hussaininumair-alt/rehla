package app.rehla.data.provider

import app.rehla.data.model.DownloadPolicy
import app.rehla.data.model.ProviderId
import app.rehla.data.model.RecitationStyle
import app.rehla.data.model.Reciter
import app.rehla.data.model.Recording
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Quran.com API v4 chapter recitations (https://api-docs.quran.com/).
 *
 * Recordings are attached to the matching MP3Quran reciter through
 * [SAME_RECITER], a hand-checked table, so that one reciter is not listed twice.
 * Anything not in the table is listed as its own reciter.
 */
@Singleton
class QuranComProvider @Inject constructor(
    private val http: OkHttpClient,
    private val json: Json,
) : AudioProvider {

    override val id = ProviderId.QuranCom

    /**
     * Quran.com streams these files from its own CDN. Its public terms do not
     * clearly grant offline storage to third-party apps, so Rehla streams only.
     */
    private val downloadPolicy = DownloadPolicy.StreamOnly

    private val urlCache = mutableMapOf<String, Map<Int, String>>()
    private val mutex = Mutex()

    override suspend fun fetchCatalogue(): List<Reciter> {
        val res = json.decodeFromString<RecitersResponse>(http.getString("$BASE/resources/chapter_reciters?language=en"))
        return map(res)
    }

    internal fun map(res: RecitersResponse): List<Reciter> = res.reciters
        .filter { it.id !in EXCLUDED }
        .groupBy { SAME_RECITER[it.id]?.let { mp -> "${ProviderId.Mp3Quran.key}:$mp" } ?: "${id.key}:${it.id}" }
        .map { (reciterId, dtos) ->
            Reciter(
                id = reciterId,
                nameEn = dtos.first().translatedName?.name ?: dtos.first().name,
                nameAr = "",
                recordings = dtos.map { d ->
                    val styleName = d.style?.name.orEmpty()
                    val qirat = d.qirat?.name.orEmpty()
                    Recording(
                        id = "${id.key}:${d.id}",
                        reciterId = reciterId,
                        provider = id,
                        providerRecordingId = d.id.toString(),
                        riwayahKey = if (qirat.equals("Hafs", true)) HAFS_KEY else "${id.key}-q-$qirat",
                        riwayahEn = if (qirat.equals("Hafs", true)) "Hafs an Assem" else qirat,
                        riwayahAr = if (qirat.equals("Hafs", true)) "حفص عن عاصم" else qirat,
                        style = when (styleName.lowercase()) {
                            "murattal" -> RecitationStyle.Murattal
                            "mujawwad" -> RecitationStyle.Mujawwad
                            "muallim" -> RecitationStyle.Muallim
                            else -> RecitationStyle.Other
                        },
                        labelEn = styleName,
                        labelAr = when (styleName.lowercase()) {
                            "murattal" -> "مرتل"; "mujawwad" -> "مجود"; "muallim" -> "معلم"; else -> styleName
                        },
                        surahs = (1..114).toList(),
                        server = "",
                        downloadPolicy = downloadPolicy,
                    )
                },
            )
        }

    override suspend fun audioUrl(recording: Recording, surahId: Int): String {
        val files = mutex.withLock {
            urlCache.getOrPut(recording.providerRecordingId) {
                json.decodeFromString<AudioFilesResponse>(
                    http.getString("$BASE/chapter_recitations/${recording.providerRecordingId}")
                ).audioFiles.associate { it.chapterId to it.audioUrl }
            }
        }
        return files[surahId] ?: throw ProviderException("No audio for Surah $surahId in ${recording.id}")
    }

    @Serializable internal data class Named(val name: String = "")

    @Serializable
    internal data class ReciterDto(
        val id: Int,
        val name: String = "",
        val style: Named? = null,
        val qirat: Named? = null,
        @SerialName("translated_name") val translatedName: Named? = null,
    )

    @Serializable internal data class RecitersResponse(val reciters: List<ReciterDto> = emptyList())

    @Serializable
    internal data class AudioFileDto(
        @SerialName("chapter_id") val chapterId: Int,
        @SerialName("audio_url") val audioUrl: String,
    )

    @Serializable
    internal data class AudioFilesResponse(@SerialName("audio_files") val audioFiles: List<AudioFileDto> = emptyList())

    companion object {
        const val BASE = "https://api.quran.com/api/v4"
        const val HAFS_KEY = "mp3quran-rw-1" // same riwayah key MP3Quran uses for Hafs an Assem

        /** Quran.com chapter-reciter id -> MP3Quran reciter id (checked by name on both services). */
        val SAME_RECITER = mapOf(
            97 to 92,   // Yasser Al-Dosari
            1 to 51, 2 to 51, // Abdul Basit Abdul Samad
            3 to 54,    // Abdul Rahman Al-Sudais
            4 to 4,     // Abu Bakr Al-Shatri
            5 to 89,    // Hani Ar-Rifai
            6 to 118, 12 to 118, // Mahmoud Khalil Al-Husary
            10 to 31,   // Saud Al-Shuraim
            7 to 123,   // Mishary Alafasy
            9 to 112,   // Mohamed Siddiq Al-Minshawi
        )

        /** 168: children's repetition track; 173: duplicate streaming copy of id 7. */
        val EXCLUDED = setOf(168, 173)
    }
}
