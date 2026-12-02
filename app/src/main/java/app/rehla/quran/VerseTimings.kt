package app.rehla.quran

import android.content.Context
import app.rehla.data.model.ProviderId
import app.rehla.data.model.Recording
import app.rehla.data.provider.getString
import app.rehla.data.repo.CatalogRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** When verse [verse] is recited in a Surah recording. Verse 0 is the opening (isti'adha / basmala). */
@Serializable
data class VerseTiming(val verse: Int, val startMs: Long, val endMs: Long)

fun List<VerseTiming>.verseAt(positionMs: Long): Int? =
    lastOrNull { it.startMs <= positionMs }?.verse?.takeIf { it > 0 }

/**
 * Per-verse timings for recordings, from each provider's own timing data:
 * MP3Quran's ayat_timing API (115 recordings) and Quran.com's chapter-recitation
 * segments. Cached on disk so read-along also works with downloaded audio offline.
 */
@Singleton
class VerseTimingRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val http: OkHttpClient,
    private val json: Json,
    private val catalog: CatalogRepository,
) {
    private val dir = File(context.filesDir, "timings")
    private val memory = mutableMapOf<String, List<VerseTiming>?>()
    private var mp3Reads: Map<String, Int>? = null
    private val lock = Mutex()

    suspend fun timings(recordingId: String, surah: Int): List<VerseTiming>? = withContext(Dispatchers.IO) {
        val key = "${recordingId.replace(':', '_')}_$surah"
        lock.withLock {
            if (memory.containsKey(key)) return@withContext memory[key]
        }
        val file = File(dir, "$key.json")
        val result = if (file.exists()) runCatching { json.decodeFromString<List<VerseTiming>>(file.readText()) }.getOrNull()
        else {
            val rec = catalog.recording(recordingId)
            val fetched = rec?.let { runCatching { fetch(it, surah) }.getOrNull() }
            if (!fetched.isNullOrEmpty()) { dir.mkdirs(); file.writeText(json.encodeToString(fetched)) }
            fetched
        }
        lock.withLock { memory[key] = result }
        result
    }

    private suspend fun fetch(rec: Recording, surah: Int): List<VerseTiming>? = when (rec.provider) {
        ProviderId.Mp3Quran -> {
            val read = mp3ReadId(rec.server) ?: return null
            json.decodeFromString<List<Mp3Timing>>(http.getString("$MP3/ayat_timing?surah=$surah&read=$read"))
                .map { VerseTiming(it.ayah, it.startTime, it.endTime) }
        }
        ProviderId.QuranCom -> {
            json.decodeFromString<QcResponse>(http.getString("https://api.quran.com/api/v4/chapter_recitations/${rec.providerRecordingId}/$surah?segments=true"))
                .audioFile.timestamps.mapNotNull { t ->
                    t.verseKey.substringAfter(':').toIntOrNull()?.let { VerseTiming(it, t.from, t.to) }
                }
        }
    }.takeIf { !it.isNullOrEmpty() }

    /** MP3Quran identifies timed recordings by their audio folder, which equals the moshaf server URL. */
    private suspend fun mp3ReadId(server: String): Int? {
        val reads = mp3Reads ?: json.decodeFromString<List<Mp3Read>>(http.getString("$MP3/ayat_timing/reads"))
            .associate { it.folderUrl.trimEnd('/') + "/" to it.id }.also { mp3Reads = it }
        return reads[server.trimEnd('/') + "/"]
    }

    @Serializable private data class Mp3Read(val id: Int, @SerialName("folder_url") val folderUrl: String)
    @Serializable private data class Mp3Timing(
        val ayah: Int,
        @SerialName("start_time") val startTime: Long,
        @SerialName("end_time") val endTime: Long,
    )
    @Serializable private data class QcTimestamp(
        @SerialName("verse_key") val verseKey: String,
        @SerialName("timestamp_from") val from: Long,
        @SerialName("timestamp_to") val to: Long,
    )
    @Serializable private data class QcAudioFile(val timestamps: List<QcTimestamp> = emptyList())
    @Serializable private data class QcResponse(@SerialName("audio_file") val audioFile: QcAudioFile)

    private companion object { const val MP3 = "https://www.mp3quran.net/api/v3" }
}
