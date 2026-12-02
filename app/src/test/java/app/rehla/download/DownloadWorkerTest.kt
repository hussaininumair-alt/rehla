package app.rehla.download

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import app.rehla.data.local.DownloadEntity
import app.rehla.data.local.DownloadStatus
import app.rehla.data.local.RehlaDatabase
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class DownloadWorkerTest {
    private lateinit var context: Context
    private lateinit var db: RehlaDatabase
    private lateinit var server: MockWebServer
    private val http = OkHttpClient()
    private lateinit var target: File

    /** 200 KB that starts like a real MP3 (ID3 tag). */
    private val audio = "ID3".toByteArray() + Random(7).nextBytes(200_000)

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RehlaDatabase::class.java).allowMainThreadQueries().build()
        server = MockWebServer().apply { start() }
        target = File(context.filesDir, "audio/test/001.mp3").also { it.parentFile!!.mkdirs(); it.delete(); File(it.path + ".part").delete() }
    }

    @After fun tearDown() { server.shutdown(); db.close() }

    private suspend fun seed() = db.downloadDao().upsert(DownloadEntity(
        recordingId = "mp3quran:1:1", surahId = 1, reciterId = "mp3quran:1", url = server.url("/001.mp3").toString(),
        filePath = target.path, totalBytes = 0, downloadedBytes = 0, status = DownloadStatus.Queued, error = null, createdAt = 0, updatedAt = 0,
    ))

    private suspend fun run(attempt: Int = 0): ListenableWorker.Result {
        val factory = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                DownloadWorker(appContext, workerParameters, db.downloadDao(), http)
        }
        return TestListenableWorkerBuilder<DownloadWorker>(context)
            .setWorkerFactory(factory)
            .setRunAttemptCount(attempt)
            .setInputData(workDataOf(DownloadWorker.KEY_RECORDING to "mp3quran:1:1", DownloadWorker.KEY_SURAH to 1))
            .build().doWork()
    }

    @Test fun `downloads, verifies and finalises the file`() = runTest {
        seed()
        server.enqueue(MockResponse().setBody(Buffer().write(audio)))
        assertEquals(ListenableWorker.Result.success(), run())
        assertArrayEquals(audio, target.readBytes())
        assertFalse(File(target.path + ".part").exists())
        val e = db.downloadDao().get("mp3quran:1:1", 1)!!
        assertEquals(DownloadStatus.Completed, e.status)
        assertEquals(audio.size.toLong(), e.totalBytes)
    }

    @Test fun `interrupted download resumes with a Range request`() = runTest {
        seed()
        // First attempt: the connection drops halfway through the body.
        server.enqueue(MockResponse().setBody(Buffer().write(audio)).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY))
        assertEquals(ListenableWorker.Result.retry(), run())
        val part = File(target.path + ".part")
        assertTrue("partial file kept", part.exists() && part.length() > 0)
        assertEquals(DownloadStatus.Queued, db.downloadDao().get("mp3quran:1:1", 1)!!.status)
        server.takeRequest()

        // Second attempt: server honours the Range header.
        val have = part.length().toInt()
        server.enqueue(MockResponse().setResponseCode(206)
            .setHeader("Content-Range", "bytes $have-${audio.size - 1}/${audio.size}")
            .setBody(Buffer().write(audio.copyOfRange(have, audio.size))))
        assertEquals(ListenableWorker.Result.success(), run(attempt = 1))
        assertEquals("bytes=$have-", server.takeRequest().getHeader("Range"))
        assertArrayEquals(audio, target.readBytes())
    }

    @Test fun `non-audio responses are rejected`() = runTest {
        seed()
        server.enqueue(MockResponse().setBody("<html>Not found</html>"))
        assertEquals(ListenableWorker.Result.failure(), run())
        assertFalse(target.exists())
        assertEquals(DownloadStatus.Failed, db.downloadDao().get("mp3quran:1:1", 1)!!.status)
    }

    @Test fun `client errors fail without retrying`() = runTest {
        seed()
        server.enqueue(MockResponse().setResponseCode(404))
        assertEquals(ListenableWorker.Result.failure(), run())
        assertEquals(DownloadStatus.Failed, db.downloadDao().get("mp3quran:1:1", 1)!!.status)
    }
}
