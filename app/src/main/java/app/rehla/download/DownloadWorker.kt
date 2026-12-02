package app.rehla.download

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.rehla.data.local.DownloadDao
import app.rehla.data.local.DownloadStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Downloads one Surah into app-private storage.
 *
 * - Resumes from the `.part` file with an HTTP Range request (providers return 206).
 * - Verifies the byte count against Content-Length and checks for a valid MP3 header
 *   before atomically renaming `.part` to the final file.
 * - At most [MAX_PARALLEL] downloads run at once, whatever WorkManager schedules.
 */
@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val dao: DownloadDao,
    private val http: OkHttpClient,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = gate.withPermit { download() }

    private suspend fun download(): Result = withContext(Dispatchers.IO) {
        val rec = inputData.getString(KEY_RECORDING) ?: return@withContext Result.failure()
        val surah = inputData.getInt(KEY_SURAH, -1)
        val entity = dao.get(rec, surah) ?: return@withContext Result.failure() // cancelled meanwhile
        if (entity.status == DownloadStatus.Completed) return@withContext Result.success()

        val target = File(entity.filePath)
        val part = File(entity.filePath + DownloadRepository.PART)
        target.parentFile?.mkdirs()

        fun now() = System.currentTimeMillis()
        try {
            var offset = if (part.exists()) part.length() else 0L
            dao.update(rec, surah, offset, entity.totalBytes, DownloadStatus.Running, null, now())

            val req = Request.Builder().url(entity.url).apply {
                if (offset > 0) header("Range", "bytes=$offset-")
            }.build()
            http.newCall(req).execute().use { resp ->
                if (resp.code == 416) { // already have every byte
                    return@use
                }
                if (!resp.isSuccessful) throw HttpError(resp.code)
                val append = resp.code == 206 && offset > 0
                if (!append) offset = 0L
                val body = resp.body ?: throw IOException("Empty response")
                val total = if (body.contentLength() > 0) offset + body.contentLength() else entity.totalBytes
                FileOutputStream(part, append).use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = offset
                    var lastReport = 0L
                    body.byteStream().use { input ->
                        while (true) {
                            if (isStopped) return@withContext Result.failure()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (now() - lastReport > 400) {
                                lastReport = now()
                                if (!isStopped) dao.update(rec, surah, done, total, DownloadStatus.Running, null, lastReport)
                                setProgress(workDataOf(PROGRESS to done, TOTAL to total))
                            }
                        }
                    }
                    out.fd.sync()
                    if (total > 0 && done != total) throw IOException("Incomplete file: $done of $total bytes")
                    dao.update(rec, surah, done, total, DownloadStatus.Running, null, now())
                }
            }

            if (!looksLikeMp3(part)) {
                part.delete()
                dao.update(rec, surah, 0, 0, DownloadStatus.Failed, "The file received is not valid audio", now())
                return@withContext Result.failure()
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) throw IOException("Could not save the file")
            dao.update(rec, surah, target.length(), target.length(), DownloadStatus.Completed, null, now())
            Result.success()
        } catch (e: HttpError) {
            if (e.code in 500..599 && runAttemptCount < MAX_ATTEMPTS) {
                dao.setStatus(rec, surah, DownloadStatus.Queued, now()); Result.retry()
            } else {
                part.delete()
                dao.update(rec, surah, 0, 0, DownloadStatus.Failed, "Server responded ${e.code}", now())
                Result.failure()
            }
        } catch (e: IOException) {
            if (isStopped) return@withContext Result.failure()
            // Network dropped: keep the partial file and let WorkManager retry with a Range request.
            if (runAttemptCount < MAX_ATTEMPTS) {
                dao.update(rec, surah, part.length(), entity.totalBytes, DownloadStatus.Queued, null, now())
                Result.retry()
            } else {
                dao.update(rec, surah, part.length(), entity.totalBytes, DownloadStatus.Failed, e.message ?: "Network error", now())
                Result.failure()
            }
        }
    }

    private class HttpError(val code: Int) : Exception("HTTP $code")

    companion object {
        const val KEY_RECORDING = "recording"
        const val KEY_SURAH = "surah"
        const val PROGRESS = "progress"
        const val TOTAL = "total"
        const val MAX_PARALLEL = 3
        const val MAX_ATTEMPTS = 6
        private val gate = Semaphore(MAX_PARALLEL)

        /** ID3v2 tag or an MPEG audio frame sync at the start of the file. */
        fun looksLikeMp3(f: File): Boolean {
            if (!f.exists() || f.length() < 4) return false
            val h = ByteArray(3)
            f.inputStream().use { if (it.read(h) < 3) return false }
            val id3 = h[0] == 'I'.code.toByte() && h[1] == 'D'.code.toByte() && h[2] == '3'.code.toByte()
            val sync = (h[0].toInt() and 0xFF) == 0xFF && (h[1].toInt() and 0xE0) == 0xE0
            return id3 || sync
        }
    }
}
