package app.rehla.playback

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.rehla.data.model.Track
import app.rehla.data.repo.LibraryRepository
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

enum class RepeatMode { Off, All, One }

@Immutable
data class QueueEntry(val key: String, val track: Track)

/** Live playback position, published separately so screens that don't show progress never recompose for it. */
@Immutable
data class PlaybackPosition(val positionMs: Long = 0L, val bufferedMs: Long = 0L, val durationMs: Long = 0L) {
    val progress: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

@Immutable
data class PlayerState(
    val connected: Boolean = false,
    val current: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val durationMs: Long = 0L,
    val queue: List<QueueEntry> = emptyList(),
    val currentIndex: Int = -1,
    val repeat: RepeatMode = RepeatMode.Off,
    val shuffle: Boolean = false,
    val speed: Float = 1f,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    /** Epoch millis when the sleep timer pauses playback, or null. */
    val sleepAt: Long? = null,
    val sleepAtEndOfSurah: Boolean = false,
) {
    val hasMedia: Boolean get() = current != null
    val progress: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

enum class PlayerError { Offline, SourceUnavailable, Unknown }

/**
 * The single entry point for UI code to control playback. Wraps a
 * [MediaController] connected to [PlaybackService] and exposes its state as a flow.
 */
@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val resolver: TrackResolver,
    private val library: LibraryRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlayerState())
    /** Changes only on meaningful events (track, play/pause, queue, modes), never on position ticks. */
    val state: StateFlow<PlayerState> = _state.asStateFlow()
    private val _position = MutableStateFlow(PlaybackPosition())
    /** Ticks four times a second while playing. Collect only where progress is drawn. */
    val position: StateFlow<PlaybackPosition> = _position.asStateFlow()
    private val _errors = MutableSharedFlow<PlayerError>(extraBufferCapacity = 4)
    val errors: SharedFlow<PlayerError> = _errors.asSharedFlow()

    private var controller: MediaController? = null
    private val connectLock = Mutex()
    private var ticker: Job? = null
    private var sleepJob: Job? = null
    private var sleepAt: Long? = null
    private var sleepEndOfItem = false

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            // The service clears its one-shot "pause at end" itself; mirror that here.
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM && sleepEndOfItem) {
                sleepEndOfItem = false
                _state.update { it.copy(sleepAtEndOfSurah = false) }
            }
        }
        override fun onPlayerError(error: PlaybackException) {
            val offline = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
            val missing = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND
            _errors.tryEmit(when { offline -> PlayerError.Offline; missing -> PlayerError.SourceUnavailable; else -> PlayerError.Unknown })
        }
    }

    /** Screenshot tests switch this off: Robolectric cannot bind the media service. */
    @androidx.annotation.VisibleForTesting
    internal var connectEnabled = true

    /** Connects lazily; safe to call repeatedly. */
    suspend fun connect(): MediaController = connectLock.withLock {
        check(connectEnabled) { "Playback service disabled" }
        controller?.takeIf { it.isConnected }?.let { return it }
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val c = MediaController.Builder(context, token).buildAsync().await()
        c.addListener(listener)
        controller = c
        sync(c)
        c
    }

    /** Lets screenshot tests render the player without a running media service. */
    @androidx.annotation.VisibleForTesting
    internal fun setStateForTest(s: PlayerState) { _state.value = s }

    fun warmUp() { scope.launch { runCatching { connect() } } }

    private fun sync(p: Player) {
        val items = (0 until p.mediaItemCount).map { p.getMediaItemAt(it) }
        // Key = id + occurrence, so list rows keep their identity when the queue is reordered.
        val seen = mutableMapOf<String, Int>()
        val queue = items.map { item ->
            val n = seen.merge(item.mediaId, 1, Int::plus)!!
            QueueEntry("${item.mediaId}#$n", Track.fromKey(item.mediaId) ?: Track("", 0))
        }
        val duration = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
        _state.value = PlayerState(
            connected = true,
            current = p.currentMediaItem?.mediaId?.let(Track::fromKey),
            isPlaying = p.isPlaying,
            isBuffering = p.playbackState == Player.STATE_BUFFERING,
            positionMs = p.currentPosition.coerceAtLeast(0),
            bufferedMs = p.bufferedPosition.coerceAtLeast(0),
            durationMs = duration,
            queue = queue,
            currentIndex = p.currentMediaItemIndex,
            repeat = when (p.repeatMode) { Player.REPEAT_MODE_ONE -> RepeatMode.One; Player.REPEAT_MODE_ALL -> RepeatMode.All; else -> RepeatMode.Off },
            shuffle = p.shuffleModeEnabled,
            speed = p.playbackParameters.speed,
            hasNext = p.hasNextMediaItem(),
            hasPrevious = p.hasPreviousMediaItem(),
            sleepAt = sleepAt,
            sleepAtEndOfSurah = sleepEndOfItem,
        )
        _position.value = PlaybackPosition(p.currentPosition.coerceAtLeast(0), p.bufferedPosition.coerceAtLeast(0), duration)
        if (p.isPlaying) startTicker(p) else ticker?.cancel()
    }

    private fun startTicker(p: Player) {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                delay(250)
                _position.value = PlaybackPosition(p.currentPosition.coerceAtLeast(0), p.bufferedPosition.coerceAtLeast(0),
                    p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L)
            }
        }
    }

    private fun launchWith(block: suspend (MediaController) -> Unit) {
        scope.launch {
            val c = runCatching { connect() }.getOrNull() ?: return@launch
            try { block(c) } catch (e: Exception) { _errors.tryEmit(PlayerError.SourceUnavailable) }
        }
    }

    private suspend fun resolveAll(tracks: List<Track>): List<MediaItem> =
        tracks.mapNotNull { runCatching { resolver.resolve(it) }.getOrNull() }

    /**
     * Replaces the queue with [tracks] and starts at [startIndex].
     * With [resume], continues the start track from its saved position.
     */
    fun play(tracks: List<Track>, startIndex: Int = 0, resume: Boolean = false) = launchWith { c ->
        if (tracks.isEmpty()) return@launchWith
        val start = tracks[startIndex.coerceIn(tracks.indices)]
        val startPos = if (resume) library.progress(start)?.let { p ->
            if (p.durationMs > 0 && p.positionMs > p.durationMs - 5_000) 0L else p.positionMs
        } ?: 0L else 0L
        // Resolve the first item before the rest so playback starts without waiting on the whole list.
        val first = runCatching { resolver.resolve(start) }.getOrElse { _errors.tryEmit(PlayerError.SourceUnavailable); return@launchWith }
        c.setMediaItem(first, startPos)
        c.prepare()
        c.play()
        val before = resolveAll(tracks.subList(0, startIndex.coerceIn(tracks.indices)))
        val after = resolveAll(tracks.drop(startIndex.coerceIn(tracks.indices) + 1))
        if (before.isNotEmpty()) c.addMediaItems(0, before)
        if (after.isNotEmpty()) c.addMediaItems(after)
    }

    fun playNext(tracks: List<Track>) = launchWith { c ->
        val items = resolveAll(tracks)
        if (c.mediaItemCount == 0) { c.setMediaItems(items); c.prepare(); c.play() }
        else c.addMediaItems(c.currentMediaItemIndex + 1, items)
    }

    fun addToQueue(tracks: List<Track>) = launchWith { c ->
        val items = resolveAll(tracks)
        if (c.mediaItemCount == 0) { c.setMediaItems(items); c.prepare() } else c.addMediaItems(items)
    }

    fun togglePlay() = launchWith { c ->
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition()
            c.play()
        }
    }

    fun pause() = launchWith { it.pause() }
    fun next() = launchWith { it.seekToNextMediaItem() }
    /** Restarts the current Surah if more than 3 s in, otherwise goes to the previous one. */
    fun previous() = launchWith { it.seekToPrevious() }
    fun seekTo(ms: Long) = launchWith { it.seekTo(ms); _position.update { p -> p.copy(positionMs = ms) } }
    fun seekBack() = launchWith { it.seekBack() }
    fun seekForward() = launchWith { it.seekForward() }
    fun skipTo(index: Int) = launchWith { it.seekToDefaultPosition(index); it.play() }
    fun setSpeed(speed: Float) = launchWith { it.playbackParameters = PlaybackParameters(speed) }
    fun setShuffle(on: Boolean) = launchWith { it.shuffleModeEnabled = on }
    fun cycleRepeat() = launchWith {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
    fun removeAt(index: Int) = launchWith { if (index in 0 until it.mediaItemCount) it.removeMediaItem(index) }
    fun move(from: Int, to: Int) = launchWith { if (from != to) it.moveMediaItem(from, to) }
    /** Removes everything after the current item. */
    fun clearUpcoming() = launchWith { c ->
        val from = c.currentMediaItemIndex + 1
        if (from < c.mediaItemCount) c.removeMediaItems(from, c.mediaItemCount)
    }
    fun stop() = launchWith { it.stop(); it.clearMediaItems() }

    /** Pauses after [minutes]; 0 pauses at the end of the current Surah; null cancels. */
    fun setSleepTimer(minutes: Int?) = launchWith { c ->
        sleepJob?.cancel()
        sleepAt = null
        if (sleepEndOfItem) { c.sendCustomCommand(PlaybackService.SLEEP_AT_END, PlaybackService.args(false)); sleepEndOfItem = false }
        when {
            minutes == null -> Unit
            minutes == 0 -> {
                sleepEndOfItem = true
                c.sendCustomCommand(PlaybackService.SLEEP_AT_END, PlaybackService.args(true))
            }
            else -> {
                val at = System.currentTimeMillis() + minutes * 60_000L
                sleepAt = at
                sleepJob = scope.launch {
                    delay(at - System.currentTimeMillis())
                    controller?.pause()
                    sleepAt = null
                    _state.update { it.copy(sleepAt = null) }
                }
            }
        }
        _state.update { it.copy(sleepAt = sleepAt, sleepAtEndOfSurah = sleepEndOfItem) }
    }
}
