package app.rehla.playback

import android.net.Uri
import android.os.Bundle
import androidx.core.os.LocaleListCompat
import androidx.appcompat.app.AppCompatDelegate
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import app.rehla.data.model.Track
import app.rehla.data.repo.CatalogRepository
import app.rehla.data.repo.SurahRepository
import app.rehla.download.DownloadRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Turns a [Track] into a playable [MediaItem], preferring a downloaded file over the network. */
@Singleton
class TrackResolver @Inject constructor(
    private val catalog: CatalogRepository,
    private val surahs: SurahRepository,
    private val downloads: DownloadRepository,
) {
    private fun arabicUi(): Boolean {
        val app = AppCompatDelegate.getApplicationLocales()
        val tag = (if (app.isEmpty) LocaleListCompat.getAdjustedDefault() else app)[0]?.language
        return tag == "ar"
    }

    suspend fun resolve(t: Track): MediaItem {
        catalog.awaitCatalog()
        val rec = catalog.recording(t.recordingId) ?: throw IllegalStateException("Unknown recording ${t.recordingId}")
        require(rec.has(t.surahId)) { "Surah ${t.surahId} is not in ${rec.id}" }
        val local = downloads.localFile(t)
        val uri = local?.let { Uri.fromFile(it) }
            ?: Uri.parse(catalog.provider(rec.provider).audioUrl(rec, t.surahId))
        return MediaItem.Builder()
            .setMediaId(t.key)
            .setUri(uri)
            .setMediaMetadata(metadata(t))
            .build()
    }

    fun metadata(t: Track): MediaMetadata {
        val ar = arabicUi()
        val surah = surahs.get(t.surahId)
        val rec = catalog.recording(t.recordingId)
        val reciter = rec?.let { catalog.catalog.value?.byId?.get(it.reciterId) }
        return MediaMetadata.Builder()
            .setTitle(if (ar) surah?.nameArabic else surah?.nameSimple)
            .setArtist(reciter?.name(ar))
            .setAlbumTitle(rec?.let { if (ar) it.riwayahAr else it.riwayahEn })
            .setTrackNumber(t.surahId)
            .setTotalTrackCount(114)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setExtras(Bundle().apply {
                putString(EXTRA_RECORDING, t.recordingId)
                putInt(EXTRA_SURAH, t.surahId)
            })
            .build()
    }

    companion object {
        const val EXTRA_RECORDING = "rehla.recording"
        const val EXTRA_SURAH = "rehla.surah"
    }
}
