package app.rehla.data

import app.rehla.data.model.Reciter
import app.rehla.data.model.Revelation
import app.rehla.data.model.Surah
import app.rehla.data.model.Track
import app.rehla.data.repo.normalizedForSearch
import app.rehla.ui.explore.matches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private val fatiha = Surah(1, "الفاتحة", "Al-Fatihah", "The Opener", Revelation.Makkah, 5, 7)
    private val kahf = Surah(18, "الكهف", "Al-Kahf", "The Cave", Revelation.Makkah, 69, 110)
    private val ikhlas = Surah(112, "الإخلاص", "Al-Ikhlas", "The Sincerity", Revelation.Makkah, 22, 4)

    @Test fun `surah search tolerates spelling and script`() {
        assertTrue(fatiha.matches("fatiha"))
        assertTrue(fatiha.matches("Al Fatihah"))
        assertTrue(fatiha.matches("الفاتحه"))       // taa marbuta written as haa
        assertTrue(fatiha.matches("opener"))
        assertTrue(kahf.matches("18"))
        assertTrue(kahf.matches("cave"))
        assertTrue(ikhlas.matches("اخلاص"))         // without hamza or article
        assertTrue(ikhlas.matches("ikhlaas"))
        assertFalse(kahf.matches("fatiha"))
    }

    @Test fun `reciter search works in both languages`() {
        val r = Reciter("mp3quran:123", "Mishary Alafasi", "مشاري العفاسي", emptyList())
        assertTrue(r.matches("alafasy"))
        assertTrue(r.matches("mishari"))
        assertTrue(r.matches("العفاسى"))           // alif maqsura variant
        assertFalse(r.matches("sudais"))
    }

    @Test fun `normalisation strips harakat and tatweel`() {
        assertEquals("الرحمن", "الرَّحْمَٰن".normalizedForSearch())
        assertEquals("الله", "اللـــه".normalizedForSearch())
    }

    @Test fun `track keys round-trip even with colons in ids`() {
        val t = Track("mp3quran:123:5", 18)
        assertEquals(t, Track.fromKey(t.key))
    }
}
