package app.rehla.data.provider

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) = cont.resume(response)
        override fun onFailure(call: Call, e: IOException) = cont.resumeWithException(e)
    })
    cont.invokeOnCancellation { runCatching { cancel() } }
}

suspend fun OkHttpClient.getString(url: String): String = withContext(Dispatchers.IO) {
    newCall(Request.Builder().url(url).header("Accept", "application/json").build()).await().use { r ->
        if (!r.isSuccessful) throw ProviderException("HTTP ${r.code} for $url")
        r.body?.string() ?: throw ProviderException("Empty body for $url")
    }
}
