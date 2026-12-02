package app.rehla.download

import android.content.Context
import android.os.StatFs
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import app.rehla.data.local.DownloadDao
import app.rehla.data.local.DownloadEntity
import app.rehla.data.local.DownloadStatus
import app.rehla.data.model.DownloadPolicy
import app.rehla.data.model.Track
import app.rehla.data.prefs.SettingsRepository
import app.rehla.data.repo.CatalogRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed interface EnqueueResult {
    data class Queued(val count: Int) : EnqueueResult
    data object NotAllowed : EnqueueResult
    data object NothingToDo : EnqueueResult
    data class Failed(val message: String) : EnqueueResult
}

@Singleton
class DownloadRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: DownloadDao,
    private val catalog: CatalogRepository,
    private val settings: SettingsRepository,
) {
    private val workManager get() = WorkManager.getInstance(context)
    private val root = File(context.filesDir, "audio")

    val all: Flow<List<DownloadEntity>> = dao.all()
    val byKey: Flow<Map<String, DownloadEntity>> = all.map { l -> l.associateBy { Track(it.recordingId, it.surahId).key } }

    fun observe(t: Track) = dao.observe(t.recordingId, t.surahId)

    fun canDownload(recordingId: String): Boolean =
        catalog.recording(recordingId)?.downloadPolicy == DownloadPolicy.PersonalOffline

    /** App-private destination: no storage permission needed, removed with the app. */
    fun fileFor(t: Track): File {
        val rec = catalog.recording(t.recordingId)
        val dir = File(root, (rec?.provider?.key ?: "x") + "/" + (rec?.providerRecordingId ?: t.recordingId.replace(':', '_')))
        return File(dir, t.surahId.toString().padStart(3, '0') + ".mp3")
    }

    /** Returns the local file only if the download completed and the file is still there. */
    suspend fun localFile(t: Track): File? = withContext(Dispatchers.IO) {
        val e = dao.get(t.recordingId, t.surahId) ?: return@withContext null
        if (e.status != DownloadStatus.Completed) return@withContext null
        val f = File(e.filePath)
        if (f.exists() && f.length() > 0) f else {
            // File was removed outside the app: forget it so the UI offers a fresh download.
            dao.delete(t.recordingId, t.surahId); null
        }
    }

    suspend fun enqueue(tracks: List<Track>): EnqueueResult {
        if (tracks.isEmpty()) return EnqueueResult.NothingToDo
        catalog.awaitCatalog()
        val s = settings.current()
        var queued = 0
        var blocked = 0
        for (t in tracks.distinct()) {
            val rec = catalog.recording(t.recordingId) ?: continue
            if (rec.downloadPolicy != DownloadPolicy.PersonalOffline) { blocked++; continue }
            if (!rec.has(t.surahId)) continue
            val existing = dao.get(t.recordingId, t.surahId)
            if (existing?.status == DownloadStatus.Completed && File(existing.filePath).exists()) continue
            val url = try {
                catalog.provider(rec.provider).audioUrl(rec, t.surahId)
            } catch (e: Exception) {
                return EnqueueResult.Failed(e.message ?: "Could not reach the provider")
            }
            val now = System.currentTimeMillis()
            dao.upsert(DownloadEntity(
                recordingId = t.recordingId, surahId = t.surahId, reciterId = rec.reciterId,
                url = url, filePath = fileFor(t).absolutePath,
                totalBytes = existing?.totalBytes ?: 0L, downloadedBytes = existing?.downloadedBytes ?: 0L,
                status = DownloadStatus.Queued, error = null,
                createdAt = existing?.createdAt ?: now, updatedAt = now,
            ))
            schedule(t, s.wifiOnlyDownloads)
            queued++
        }
        return when {
            queued > 0 -> EnqueueResult.Queued(queued)
            blocked > 0 -> EnqueueResult.NotAllowed
            else -> EnqueueResult.NothingToDo
        }
    }

    private fun schedule(t: Track, wifiOnly: Boolean) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_RECORDING to t.recordingId, DownloadWorker.KEY_SURAH to t.surahId))
            .setConstraints(Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresStorageNotLow(true)
                .build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork(workName(t), ExistingWorkPolicy.KEEP, request)
    }

    suspend fun pause(t: Track) {
        workManager.cancelUniqueWork(workName(t))
        dao.setStatus(t.recordingId, t.surahId, DownloadStatus.Paused, System.currentTimeMillis())
    }

    suspend fun resume(t: Track) {
        val e = dao.get(t.recordingId, t.surahId) ?: return
        dao.update(t.recordingId, t.surahId, e.downloadedBytes, e.totalBytes, DownloadStatus.Queued, null, System.currentTimeMillis())
        schedule(t, settings.current().wifiOnlyDownloads)
    }

    /** Cancels an in-progress download or deletes a finished one. */
    suspend fun remove(tracks: List<Track>) = withContext(Dispatchers.IO) {
        for (t in tracks) {
            workManager.cancelUniqueWork(workName(t))
            dao.get(t.recordingId, t.surahId)?.let { e ->
                File(e.filePath).delete()
                File(e.filePath + PART).delete()
                File(e.filePath).parentFile?.takeIf { it.list()?.isEmpty() == true }?.delete()
            }
            dao.delete(t.recordingId, t.surahId)
        }
    }

    /** Re-applies the network constraint to queued work after the Wi-Fi-only setting changes. */
    suspend fun rescheduleQueued() {
        val wifiOnly = settings.current().wifiOnlyDownloads
        for (e in dao.pending()) {
            val t = Track(e.recordingId, e.surahId)
            workManager.cancelUniqueWork(workName(t))
            dao.setStatus(e.recordingId, e.surahId, DownloadStatus.Queued, System.currentTimeMillis())
            schedule(t, wifiOnly)
        }
    }

    fun freeBytes(): Long = runCatching { StatFs(context.filesDir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)

    companion object {
        const val TAG = "rehla-download"
        const val PART = ".part"
        /** Below this, the UI warns before starting more downloads. */
        const val LOW_STORAGE_BYTES = 500L * 1024 * 1024
        fun workName(t: Track) = "download:${t.key}"
    }
}
