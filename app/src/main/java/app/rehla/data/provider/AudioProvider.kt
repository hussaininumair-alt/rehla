package app.rehla.data.provider

import app.rehla.data.model.ProviderId
import app.rehla.data.model.Reciter
import app.rehla.data.model.Recording

/**
 * A Quran audio source. Each implementation maps its own API into Rehla's
 * normalised [Reciter]/[Recording] model so the rest of the app never sees
 * provider-specific shapes.
 */
interface AudioProvider {
    val id: ProviderId

    /** Fetches the provider's full catalogue. Throws on network or parse failure. */
    suspend fun fetchCatalogue(): List<Reciter>

    /** Resolves the remote URL for one Surah of [recording]. */
    suspend fun audioUrl(recording: Recording, surahId: Int): String
}

class ProviderException(message: String, cause: Throwable? = null) : Exception(message, cause)
