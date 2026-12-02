package app.rehla.data.repo

import android.content.Context
import app.rehla.data.model.Revelation
import app.rehla.data.model.Surah
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The 114 Surahs. Bundled from the Quran.com API v4 /chapters endpoint, so the
 * catalogue is available offline from the very first launch.
 */
@Singleton
class SurahRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {
    val all: List<Surah> by lazy {
        context.assets.open("surahs.json").bufferedReader().use { r ->
            json.decodeFromString<List<SurahDto>>(r.readText()).map { it.toModel() }
        }.also { check(it.size == 114) { "Surah metadata is incomplete" } }
    }

    fun get(id: Int): Surah? = all.getOrNull(id - 1)?.takeIf { it.id == id }

    /** The 30 ajzaʾ with their first verse, bundled from the Quran.com API. */
    val juz: List<Juz> by lazy {
        context.assets.open("juz.json").bufferedReader().use { json.decodeFromString<List<Juz>>(it.readText()) }
            .also { check(it.size == 30) }
    }

    @Serializable
    data class Juz(val juz: Int, val surah: Int, val verse: Int, val verses: Int)

    @Serializable
    private data class SurahDto(
        val id: Int,
        val nameArabic: String,
        val nameSimple: String,
        val nameTranslated: String,
        val revelationPlace: String,
        val revelationOrder: Int,
        val versesCount: Int,
    ) {
        fun toModel() = Surah(
            id = id, nameArabic = nameArabic, nameSimple = nameSimple, nameTranslated = nameTranslated,
            revelation = if (revelationPlace.equals("madinah", true)) Revelation.Madinah else Revelation.Makkah,
            revelationOrder = revelationOrder, versesCount = versesCount,
        )
    }
}

/** Arabic-insensitive normalisation for search: strips tashkeel/tatweel and unifies letter forms. */
fun String.normalizedForSearch(): String {
    val sb = StringBuilder(length)
    for (c in lowercase()) {
        when {
            c in 'ً'..'ٟ' || c == 'ٰ' || c == 'ـ' -> Unit // harakat, dagger alif, tatweel
            c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ' -> sb.append('ا')
            c == 'ة' -> sb.append('ه')
            c == 'ى' -> sb.append('ي')
            c == 'ؤ' -> sb.append('و')
            c == 'ئ' -> sb.append('ي')
            c == '\'' || c == '`' || c == '’' || c == '-' || c == 'ʿ' || c == 'ʾ' -> Unit
            c == 'ā' -> sb.append('a'); c == 'ī' -> sb.append('i'); c == 'ū' -> sb.append('u')
            else -> sb.append(c)
        }
    }
    return sb.toString().replace(Regex("\\s+"), " ").trim()
}

/** Loose Latin transliteration matching: "al ikhlas" ~ "Al-Ikhlas", "alafasy" ~ "Alafasi". */
fun String.looseLatin(): String = normalizedForSearch()
    .replace(" ", "")
    .replace("ee", "i").replace("oo", "u").replace("ou", "u")
    .replace('y', 'i').replace('e', 'i').replace('o', 'u')
    .replace("aa", "a").replace("ii", "i").replace("uu", "u")
    .replace("dh", "d").replace("th", "t").replace("kh", "k").replace("sh", "s").replace("gh", "g")
    .replace("q", "k").replace("ss", "s")
