package app.rehla.data

import app.rehla.Fixtures
import app.rehla.data.model.DownloadPolicy
import app.rehla.data.model.ProviderId
import app.rehla.data.model.RecitationStyle
import app.rehla.data.model.Reciter
import app.rehla.data.provider.Mp3QuranProvider
import app.rehla.data.provider.QuranComProvider
import app.rehla.data.repo.Curation
import app.rehla.data.repo.normalizedForSearch
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs the provider mappers over real API responses captured on 2026-12-02. */
class ProviderMappingTest {
    private val mp3 = Mp3QuranProvider(OkHttpClient(), Fixtures.json)
    private val qc = QuranComProvider(OkHttpClient(), Fixtures.json)

    private val catalogue: List<Reciter> by lazy {
        mp3.map(
            Fixtures.json.decodeFromString(Fixtures.read("mp3quran_reciters_eng.json")),
            Fixtures.json.decodeFromString(Fixtures.read("mp3quran_reciters_ar.json")),
            Fixtures.json.decodeFromString(Fixtures.read("mp3quran_moshaf_eng.json")),
        )
    }
    private fun byId(id: Int) = catalogue.first { it.id == "mp3quran:$id" }

    @Test fun `whole catalogue is mapped`() {
        assertTrue("expected a large catalogue, got ${catalogue.size}", catalogue.size >= 240)
        val recordings = catalogue.flatMap { it.recordings }
        assertTrue(recordings.size >= 295)
        recordings.forEach { r ->
            assertTrue(r.id, r.surahs.isNotEmpty() && r.surahs.all { it in 1..114 })
            assertTrue(r.id, r.server.startsWith("https://") && r.server.endsWith("/"))
            assertTrue(r.id, r.riwayahEn.isNotBlank() && r.riwayahAr.isNotBlank())
        }
        // Every reciter has both names.
        assertTrue(catalogue.all { it.nameEn.isNotBlank() && it.nameAr.isNotBlank() })
    }

    @Test fun `riwayah and style come from the provider, not guesses`() {
        val husary = byId(118)
        assertEquals("محمود خليل الحصري", husary.nameAr)
        val riwayat = husary.recordings.map { it.riwayahEn }.toSet()
        assertTrue(riwayat.toString(), riwayat.containsAll(listOf("Hafs an Assem", "Warsh an Nafi'", "Qalon an Nafi'")))
        assertTrue(RecitationStyle.Mujawwad in husary.styles)

        val minshawi = byId(112)
        assertTrue(minshawi.styles.containsAll(listOf(RecitationStyle.Murattal, RecitationStyle.Mujawwad, RecitationStyle.Muallim)))
        // "Recorded in 1387 AH" is neither Murattal nor Mujawwad: kept as Other with the provider's own label.
        val dated = minshawi.recordings.single { it.labelEn.contains("1387") }
        assertEquals(RecitationStyle.Other, dated.style)
        assertEquals("Hafs an Assem", dated.riwayahEn)
    }

    @Test fun `audio url matches the live CDN layout`() = runTest {
        val alafasyHafs = byId(123).recordings.first { it.riwayahKey == "mp3quran-rw-1" }
        assertEquals("https://cdn.mp3quran.net/audio/mishary-alafasy/r1/001.mp3", mp3.audioUrl(alafasyHafs, 1))
        assertEquals("https://cdn.mp3quran.net/audio/mishary-alafasy/r1/018.mp3", mp3.audioUrl(alafasyHafs, 18))
    }

    @Test fun `quran com recordings attach to the right reciters`() {
        val mapped = qc.map(Fixtures.json.decodeFromString(Fixtures.read("qurancom_chapter_reciters.json")))
        val abdulBasit = mapped.single { it.id == "mp3quran:51" }
        assertEquals(setOf(RecitationStyle.Murattal, RecitationStyle.Mujawwad), abdulBasit.styles)
        assertFalse("children's repeat track excluded", mapped.flatMap { it.recordings }.any { it.providerRecordingId == "168" })
        assertFalse("duplicate streaming copy excluded", mapped.flatMap { it.recordings }.any { it.providerRecordingId == "173" })
        assertTrue(mapped.flatMap { it.recordings }.all { it.provider == ProviderId.QuranCom && it.downloadPolicy == DownloadPolicy.StreamOnly })
        // Every mapping target exists in the MP3Quran catalogue.
        QuranComProvider.SAME_RECITER.values.forEach { id -> assertTrue("mp3quran:$id", catalogue.any { it.id == "mp3quran:$id" }) }
    }

    @Test fun `featured list resolves against the live catalogue`() {
        val featured = Curation.match(catalogue, Curation.featured)
        val missing = Curation.featured.filter { name -> featured.none { it.nameAr.normalizedForSearch() == name.normalizedForSearch() } }
        // Documented gap: not published by any connected provider today.
        assertEquals(listOf("محمود الخالدي"), missing)
        assertEquals(27, featured.size)
        // The provider spells this name with a final haa; normalised matching still finds it.
        assertTrue(featured.any { it.nameAr == "بندر بليله" })
    }
}
