package app.rehla.data.repo

import android.util.Log
import app.rehla.data.local.CatalogDao
import app.rehla.data.local.ReciterEntity
import app.rehla.data.local.RecordingEntity
import app.rehla.data.model.DownloadPolicy
import app.rehla.data.model.ProviderId
import app.rehla.data.model.RecitationStyle
import app.rehla.data.model.Reciter
import app.rehla.data.model.Recording
import app.rehla.data.prefs.SettingsRepository
import app.rehla.data.provider.AudioProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

sealed interface CatalogStatus {
    data object Idle : CatalogStatus
    data object Refreshing : CatalogStatus
    data class Failed(val message: String) : CatalogStatus
}

data class Catalog(
    val reciters: List<Reciter>,
    val byId: Map<String, Reciter>,
    val recordings: Map<String, Recording>,
) {
    companion object { val Empty = Catalog(emptyList(), emptyMap(), emptyMap()) }
}

/**
 * The reciter catalogue: cached in Room, refreshed from every provider.
 * Reads never wait on the network; a failed refresh leaves the cache intact.
 */
@Singleton
class CatalogRepository @Inject constructor(
    private val dao: CatalogDao,
    private val providers: Set<@JvmSuppressWildcards AudioProvider>,
    private val settings: SettingsRepository,
    @Named("app") private val appScope: CoroutineScope,
) {
    private val _status = MutableStateFlow<CatalogStatus>(CatalogStatus.Idle)
    val status: StateFlow<CatalogStatus> = _status.asStateFlow()
    private val refreshLock = Mutex()

    /** null until the first database read completes. */
    val catalog: StateFlow<Catalog?> = combine(dao.reciters(), dao.recordings()) { rs, recs ->
        val recordings = recs.map { it.toModel() }
        val byReciter = recordings.groupBy { it.reciterId }
        val reciters = rs.mapNotNull { r ->
            val list = byReciter[r.id].orEmpty().sortedWith(recordingOrder)
            if (list.isEmpty()) null else Reciter(r.id, r.nameEn, r.nameAr, list)
        }.sortedBy { it.nameEn.lowercase() }
        Catalog(reciters, reciters.associateBy { it.id }, recordings.associateBy { it.id })
    }.stateIn(appScope, SharingStarted.Eagerly, null)

    suspend fun awaitCatalog(): Catalog = catalog.first { it != null }!!

    fun recording(id: String): Recording? = catalog.value?.recordings?.get(id)

    fun provider(id: ProviderId): AudioProvider = providers.first { it.id == id }

    /** Refreshes when the cache is empty or older than [maxAgeMs]. */
    suspend fun refreshIfStale(maxAgeMs: Long = 3L * 24 * 60 * 60 * 1000) {
        val last = settings.current().catalogRefreshedAt
        if (dao.reciterCount() == 0 || System.currentTimeMillis() - last > maxAgeMs) refresh()
    }

    suspend fun refresh() = refreshLock.withLock {
        _status.value = CatalogStatus.Refreshing
        var anySuccess = false
        var lastError: Throwable? = null
        // MP3Quran first: it owns reciter names; Quran.com attaches to them.
        for (p in providers.sortedBy { it.id.ordinal }) {
            try {
                val reciters = p.fetchCatalogue()
                if (reciters.isEmpty()) continue
                dao.replaceProvider(
                    p.id.key,
                    reciters.map { ReciterEntity(it.id, it.nameEn, it.nameAr) },
                    reciters.flatMap { r -> r.recordings.map { it.toEntity() } },
                )
                anySuccess = true
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                Log.w(TAG, "Provider ${p.id} failed", t)
                lastError = t
            }
        }
        if (anySuccess) settings.setCatalogRefreshedAt(System.currentTimeMillis())
        _status.value = if (anySuccess || lastError == null) CatalogStatus.Idle
        else CatalogStatus.Failed(lastError.message ?: "Network error")
    }

    companion object {
        private const val TAG = "CatalogRepository"

        /** Hafs Murattal first, then other Hafs, then other riwayat; MP3Quran before Quran.com. */
        val recordingOrder = compareBy<Recording>(
            { if (it.riwayahKey == "mp3quran-rw-1") 0 else 1 },
            { it.style.ordinal },
            { it.provider.ordinal },
            { -it.surahs.size },
        )
    }
}

fun RecordingEntity.toModel() = Recording(
    id = id, reciterId = reciterId, provider = ProviderId.fromKey(provider),
    providerRecordingId = providerRecordingId, riwayahKey = riwayahKey,
    riwayahEn = riwayahEn, riwayahAr = riwayahAr,
    style = RecitationStyle.entries.firstOrNull { it.name == style } ?: RecitationStyle.Other,
    labelEn = labelEn, labelAr = labelAr,
    surahs = surahs.split(',').mapNotNull { it.toIntOrNull() },
    server = server,
    downloadPolicy = DownloadPolicy.entries.firstOrNull { it.name == downloadPolicy } ?: DownloadPolicy.StreamOnly,
)

fun Recording.toEntity() = RecordingEntity(
    id = id, reciterId = reciterId, provider = provider.key, providerRecordingId = providerRecordingId,
    riwayahKey = riwayahKey, riwayahEn = riwayahEn, riwayahAr = riwayahAr, style = style.name,
    labelEn = labelEn, labelAr = labelAr, surahs = surahs.joinToString(","), server = server,
    downloadPolicy = downloadPolicy.name,
)
