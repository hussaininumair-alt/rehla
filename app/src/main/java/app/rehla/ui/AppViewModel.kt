package app.rehla.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rehla.R
import app.rehla.data.local.DownloadEntity
import app.rehla.data.local.PlaylistEntity
import app.rehla.data.model.Recording
import app.rehla.data.model.Track
import app.rehla.data.prefs.Settings
import app.rehla.data.prefs.SettingsRepository
import app.rehla.data.repo.Catalog
import app.rehla.data.repo.CatalogRepository
import app.rehla.data.repo.CatalogStatus
import app.rehla.data.repo.Curation
import app.rehla.data.repo.LibraryRepository
import app.rehla.data.repo.SurahRepository
import app.rehla.download.DownloadRepository
import app.rehla.download.EnqueueResult
import app.rehla.playback.PlayerController
import app.rehla.playback.PlayerError
import app.rehla.playback.PlayerState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UiMessage(@StringRes val text: Int, val arg: Any? = null)

/**
 * Activity-scoped state and actions shared by every screen: playback, queue,
 * downloads, favourites and playlists. Exposed to composables via [LocalApp].
 */
@HiltViewModel
class AppViewModel @Inject constructor(
    val catalogRepo: CatalogRepository,
    val surahs: SurahRepository,
    private val settingsRepo: SettingsRepository,
    private val library: LibraryRepository,
    private val downloadsRepo: DownloadRepository,
    private val player: PlayerController,
) : ViewModel() {

    val settings: StateFlow<Settings?> = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val catalog: StateFlow<Catalog?> = catalogRepo.catalog
    val catalogStatus: StateFlow<CatalogStatus> = catalogRepo.status
    val playerState: StateFlow<PlayerState> = player.state
    val playbackPosition: StateFlow<app.rehla.playback.PlaybackPosition> = player.position
    val downloads: StateFlow<Map<String, DownloadEntity>> =
        downloadsRepo.byKey.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val favoriteReciters: StateFlow<Set<String>> =
        library.favoriteReciterIds.map { it.toSet() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val favoriteSurahs: StateFlow<Set<Int>> =
        library.favoriteSurahIds.map { it.toSet() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val favoriteTracks: StateFlow<Set<Track>> =
        library.favoriteTracks.map { it.toSet() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val playlists: StateFlow<List<PlaylistEntity>> =
        library.playlists.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    init {
        player.warmUp()
        viewModelScope.launch { catalogRepo.refreshIfStale() }
        viewModelScope.launch {
            player.errors.collect { e ->
                _messages.emit(UiMessage(when (e) {
                    PlayerError.Offline -> R.string.msg_offline_playback
                    PlayerError.SourceUnavailable -> R.string.msg_source_unavailable
                    PlayerError.Unknown -> R.string.msg_playback_error
                }))
            }
        }
    }

    fun message(@StringRes text: Int, arg: Any? = null) { _messages.tryEmit(UiMessage(text, arg)) }

    fun refreshCatalog() = viewModelScope.launch { catalogRepo.refresh() }

    // ---- Playback ----
    fun play(tracks: List<Track>, index: Int = 0, resume: Boolean = false) = player.play(tracks, index, resume)
    fun playNext(tracks: List<Track>) { player.playNext(tracks); message(R.string.msg_playing_next) }
    fun addToQueue(tracks: List<Track>) { player.addToQueue(tracks); message(R.string.msg_added_to_queue) }
    val controller: PlayerController get() = player

    /**
     * The recording to use when the user plays a Surah without choosing a reciter:
     * their default, then a favourite reciter, then the first featured reciter that has it.
     */
    fun preferredRecording(surahId: Int): Recording? {
        val c = catalog.value ?: return null
        val s = settings.value
        s?.defaultRecordingId?.let { c.recordings[it] }?.takeIf { it.has(surahId) }?.let { return it }
        favoriteReciters.value.asSequence().mapNotNull { c.byId[it] }
            .flatMap { it.recordings.asSequence() }.firstOrNull { it.has(surahId) }?.let { return it }
        return Curation.match(c.reciters, Curation.featured).asSequence()
            .flatMap { it.recordings.asSequence() }.firstOrNull { it.has(surahId) }
            ?: c.reciters.asSequence().flatMap { it.recordings.asSequence() }.firstOrNull { it.has(surahId) }
    }

    fun playSurah(surahId: Int) {
        val rec = preferredRecording(surahId) ?: return message(R.string.msg_catalog_unavailable)
        play(listOf(Track(rec.id, surahId)))
    }

    // ---- Downloads ----
    fun download(tracks: List<Track>) = viewModelScope.launch {
        if (downloadsRepo.freeBytes() < DownloadRepository.LOW_STORAGE_BYTES) message(R.string.msg_low_storage)
        when (val r = downloadsRepo.enqueue(tracks)) {
            is EnqueueResult.Queued -> {
                val wifi = settings.value?.wifiOnlyDownloads == true
                message(if (wifi) R.string.msg_download_queued_wifi else R.string.msg_download_queued, r.count)
            }
            EnqueueResult.NotAllowed -> message(R.string.msg_download_not_allowed)
            EnqueueResult.NothingToDo -> message(R.string.msg_already_downloaded)
            is EnqueueResult.Failed -> message(R.string.msg_download_failed_start)
        }
    }
    fun pauseDownload(t: Track) = viewModelScope.launch { downloadsRepo.pause(t) }
    fun resumeDownload(t: Track) = viewModelScope.launch { downloadsRepo.resume(t) }
    fun removeDownloads(tracks: List<Track>) = viewModelScope.launch {
        downloadsRepo.remove(tracks)
        message(R.string.msg_removed_downloads, tracks.size)
    }
    fun canDownload(recordingId: String) = downloadsRepo.canDownload(recordingId)
    fun freeBytes(): Long = downloadsRepo.freeBytes()

    // ---- Favourites ----
    fun toggleFavoriteReciter(id: String) = viewModelScope.launch {
        library.setFavoriteReciter(id, id !in favoriteReciters.value)
    }
    fun toggleFavoriteSurah(id: Int) = viewModelScope.launch {
        library.setFavoriteSurah(id, id !in favoriteSurahs.value)
    }
    fun toggleFavoriteTrack(t: Track) = viewModelScope.launch {
        val fav = t !in favoriteTracks.value
        library.setFavoriteTrack(t, fav)
        if (fav && settingsRepo.current().autoDownloadFavorites && canDownload(t.recordingId)) downloadsRepo.enqueue(listOf(t))
    }

    // ---- Playlists ----
    fun addToPlaylist(playlistId: Long, tracks: List<Track>) = viewModelScope.launch {
        library.addToPlaylist(playlistId, tracks)
        val name = playlists.value.firstOrNull { it.id == playlistId }?.name.orEmpty()
        message(R.string.msg_added_to_playlist, name)
    }
    fun createPlaylist(name: String, tracks: List<Track>) = viewModelScope.launch {
        val id = library.createPlaylist(name)
        if (tracks.isNotEmpty()) library.addToPlaylist(id, tracks)
        message(R.string.msg_playlist_created, name)
    }

    /** First Surahs of a playlist, for its cover mosaic. */
    fun playlistSurahs(id: Long) = library.playlistItems(id).map { l -> l.map { it.surahId }.distinct().take(4) }

    fun setUserName(name: String) = viewModelScope.launch { settingsRepo.setUserName(name) }

    fun setDefault(recordingId: String?) = viewModelScope.launch { settingsRepo.setDefaultRecording(recordingId) }

    suspend fun awaitSettings(): Settings = settingsRepo.settings.first()
}

val LocalApp = staticCompositionLocalOf<AppViewModel> { error("AppViewModel not provided") }
