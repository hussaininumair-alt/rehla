package app.rehla.quran

import androidx.test.core.app.ApplicationProvider
import app.rehla.Fixtures
import app.rehla.data.repo.SurahRepository
import app.rehla.data.repo.normalizedForSearch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.int
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuranTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val quran = QuranRepository(context, SurahRepository(context, Fixtures.json), OkHttpClient(), Fixtures.json)

    @Test fun `bundled text has every verse in the right place`() = runTest {
        var total = 0
        for (s in 1..114) total += quran.verses(s).size
        assertEquals(6236, total)
        assertEquals(app.rehla.ui.reader.BISMILLAH, quran.verse(1, 1)!!.arabic)
        assertEquals("قل هو الله احد", quran.verse(112, 1)!!.arabic.normalizedForSearch())
        assertEquals(110, quran.verses(18).size)
        assertEquals(6, quran.verses(114).size)
    }

    @Test fun `bundled translations line up with the Arabic`() = runTest {
        val en = quran.translation(QuranRepository.SAHEEH, 112)!!
        assertEquals(4, en.size)
        assertTrue(en[0], en[0].startsWith("Say,"))
        val ur = quran.translation(QuranRepository.JALANDHARI, 1)!!
        assertEquals("شروع الله کا نام لے کر جو بڑا مہربان نہایت رحم والا ہے", ur[0])
        // Every line in both editions is clean text, without footnote markup.
        for (s in 1..114) quran.translation(QuranRepository.SAHEEH, s)!!.forEach { assertTrue(it, '<' !in it && it.isNotBlank()) }
    }

    @Test fun `footnote markers are stripped`() {
        assertEquals("In the name of Allāh, the Entirely Merciful, the Especially Merciful.",
            QuranRepository.cleanTranslation("In the name of Allāh,<sup foot_note=195932>1</sup> the Entirely Merciful, the Especially Merciful.<sup foot_note=195931>2</sup>"))
    }

    @Test fun `pause marks stay with their word`() = runTest {
        val shown = QuranRepository.forDisplay(quran.verse(18, 1)!!.arabic)
        assertTrue("saktah sign sits on the last letter of its word", shown.endsWith("عِوَجَا\u06DC"))
        assertEquals(quran.verse(18, 1)!!.arabic.replace(" ", ""), shown.replace(" ", ""))
    }

    @Test fun `ayah marker uses Arabic-Indic digits`() {
        assertEquals("۝١١٠", QuranRepository.ayahMarker(110))
    }

    @Test fun `verse lookup by playback position`() {
        // Real MP3Quran timings for Al-Kahf (captured), and Quran.com's for Alafasy.
        val mp3 = Json.parseToJsonElement(Fixtures.read("mp3quran_timing_18.json")).jsonArray.map {
            val o = it.jsonObject
            VerseTiming(o["ayah"]!!.jsonPrimitive.int, o["start_time"]!!.jsonPrimitive.long, o["end_time"]!!.jsonPrimitive.long)
        }
        assertEquals(110, mp3.size)            // this recording starts directly at verse 1
        assertEquals(1, mp3.verseAt(mp3[0].startMs))
        assertEquals(null, listOf(VerseTiming(0, 0, 5000), VerseTiming(1, 5000, 9000)).verseAt(100)) // an opening is not a verse
        assertEquals(110, mp3.verseAt(mp3.last().startMs + 1))
        assertEquals(11, mp3.verseAt((mp3[10].startMs + mp3[10].endMs) / 2))

        val qc = Json.parseToJsonElement(Fixtures.read("qurancom_timing_7_18.json")).jsonObject["audio_file"]!!.jsonObject["timestamps"]!!.jsonArray
        assertEquals(110, qc.size)
        assertEquals("18:1", qc[0].jsonObject["verse_key"]!!.jsonPrimitive.content)
    }
}
