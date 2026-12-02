package app.rehla.quran

import android.content.Context
import app.rehla.data.provider.getString
import app.rehla.data.repo.SurahRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class TranslationLanguage(val tag: String) { English("en"), Urdu("ur") }

/** A translation edition published by the Quran.com API (resource id). */
data class TranslationInfo(
    val id: Int,
    val language: TranslationLanguage,
    val name: String,
    val bundled: Boolean,
)

data class Verse(val surah: Int, val number: Int, val arabic: String) {
    val key get() = "$surah:$number"
}

/**
 * Quran text and translations.
 *
 * The Uthmani text and two translations (Saheeh International, Fatah Muhammad
 * Jalandhari) ship inside the app so reading works offline from the first launch.
 * Other editions are downloaded from the Quran.com API on request and kept in
 * app-private storage.
 */
@Singleton
class QuranRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val surahs: SurahRepository,
    private val http: OkHttpClient,
    private val json: Json,
) {
    private val strings = ListSerializer(String.serializer())
    private val dir = File(context.filesDir, "translations")
    private val cache = mutableMapOf<Int, List<String>>()
    private val lock = Mutex()

    private val _downloaded = MutableStateFlow(downloadedIds())
    /** Ids of translations available offline (bundled or downloaded). */
    val available: StateFlow<Set<Int>> = _downloaded.asStateFlow()

    private val arabic: List<String> by lazy { readAsset("quran/uthmani.json") }

    /** Index of the first verse of each Surah in the 6,236-verse array. */
    private val offsets: IntArray by lazy {
        IntArray(115).also { o -> for (s in 1..114) o[s] = (if (s == 1) 0 else o[s - 1] + surahs.get(s - 1)!!.versesCount) }
    }

    suspend fun verses(surah: Int): List<Verse> = withContext(Dispatchers.IO) {
        val count = surahs.get(surah)?.versesCount ?: return@withContext emptyList()
        val start = offsets[surah]
        (0 until count).map { Verse(surah, it + 1, arabic[start + it]) }
    }

    suspend fun verse(surah: Int, number: Int): Verse? = verses(surah).getOrNull(number - 1)

    /** Translation lines for [surah], or null if the edition is not on the device. */
    suspend fun translation(id: Int, surah: Int): List<String>? = withContext(Dispatchers.IO) {
        val all = load(id) ?: return@withContext null
        val count = surahs.get(surah)?.versesCount ?: return@withContext null
        all.subList(offsets[surah], offsets[surah] + count)
    }

    private suspend fun load(id: Int): List<String>? = lock.withLock {
        cache[id]?.let { return it }
        val info = CATALOG.firstOrNull { it.id == id } ?: return null
        val text = when {
            info.bundled -> readAsset("quran/tr_$id.json")
            File(dir, "$id.json").exists() -> json.decodeFromString(strings, File(dir, "$id.json").readText())
            else -> return null
        }
        if (text.size != TOTAL_VERSES) return null
        cache[id] = text
        text
    }

    /** Downloads an edition from Quran.com. Returns false on network or format failure. */
    suspend fun download(id: Int): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val res = json.decodeFromString<TranslationResponse>(http.getString("https://api.quran.com/api/v4/quran/translations/$id"))
            val lines = res.translations.map { cleanTranslation(it.text) }
            require(lines.size == TOTAL_VERSES && lines.all { it.isNotBlank() })
            dir.mkdirs()
            val tmp = File(dir, "$id.json.tmp")
            tmp.writeText(json.encodeToString(strings, lines))
            check(tmp.renameTo(File(dir, "$id.json")))
            _downloaded.update { it + id }
            true
        }.getOrDefault(false)
    }

    suspend fun delete(id: Int) = withContext(Dispatchers.IO) {
        if (CATALOG.firstOrNull { it.id == id }?.bundled == true) return@withContext
        File(dir, "$id.json").delete()
        lock.withLock { cache.remove(id) }
        _downloaded.update { it - id }
    }

    private fun downloadedIds(): Set<Int> =
        CATALOG.filter { it.bundled || File(dir, "${it.id}.json").exists() }.map { it.id }.toSet()

    private fun readAsset(name: String): List<String> =
        context.assets.open(name).bufferedReader().use { json.decodeFromString(strings, it.readText()) }

    @Serializable private data class TranslationDto(val text: String)
    @Serializable private data class TranslationResponse(val translations: List<TranslationDto>)

    companion object {
        const val TOTAL_VERSES = 6236
        const val SAHEEH = 20
        const val JALANDHARI = 234

        val CATALOG = listOf(
            TranslationInfo(SAHEEH, TranslationLanguage.English, "Saheeh International", bundled = true),
            TranslationInfo(85, TranslationLanguage.English, "M.A.S. Abdel Haleem", bundled = false),
            TranslationInfo(84, TranslationLanguage.English, "Mufti Taqi Usmani", bundled = false),
            TranslationInfo(19, TranslationLanguage.English, "M. Pickthall", bundled = false),
            TranslationInfo(JALANDHARI, TranslationLanguage.Urdu, "فتح محمد جالندھری", bundled = true),
            TranslationInfo(54, TranslationLanguage.Urdu, "مولانا محمد جوناگڑھی", bundled = false),
            TranslationInfo(97, TranslationLanguage.Urdu, "سید ابوالاعلیٰ مودودی", bundled = false),
        )

        /** Removes footnote markers and any markup from an API translation line. */
        fun cleanTranslation(t: String): String = t
            .replace(Regex("<sup[^>]*>.*?</sup>"), "")
            .replace(Regex("<[^>]+>"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"
        fun arabicNumber(n: Int) = n.toString().map { ARABIC_DIGITS[it - '0'] }.joinToString("")

        /**
         * The source separates pause marks (U+06D6–U+06DC, e.g. the saktah sign) from their word with
         * a space. With no letter to sit on, fonts misplace them, so attach each mark to the end of the
         * preceding word, where the printed mushaf shows it. Display only: no letter or mark changes.
         */
        fun forDisplay(arabic: String): String = arabic.replace(Regex(" (?=[\u06D6-\u06DC])"), "")

        /** End-of-ayah sign with the verse number, rendered as one ornament by Quran fonts. */
        fun ayahMarker(n: Int) = "۝" + arabicNumber(n)
    }
}
