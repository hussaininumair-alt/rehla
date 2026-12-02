package app.rehla.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import android.os.Bundle
import app.rehla.MainActivity
import app.rehla.data.model.Track
import app.rehla.data.repo.SurahRepository
import app.rehla.widget.NowPlayingSnapshot
import app.rehla.widget.NowPlayingStore
import app.rehla.widget.Widgets
import app.rehla.data.prefs.RepeatSetting
import app.rehla.data.prefs.SettingsRepository
import app.rehla.data.repo.LibraryRepository
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Named

/**
 * Owns the ExoPlayer instance and the MediaSession. Runs as a foreground media
 * service while playing, which gives lock-screen and notification controls,
 * Bluetooth/wired headset buttons, and Android Auto/Wear visibility for free.
 *
 * Audio focus: handled by ExoPlayer (pauses for calls and transient loss, resumes
 * afterwards). Unplugging headphones pauses playback.
 */
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {

    @Inject lateinit var http: OkHttpClient
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var library: LibraryRepository
    @Inject lateinit var resolver: TrackResolver
    @Inject lateinit var surahs: SurahRepository
    /** Outlives the service so a final progress save is not cancelled with it. */
    @Inject @field:Named("app") lateinit var appScope: CoroutineScope

    private var session: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null
    /** User preference: pause after each Surah instead of continuing. */
    private var autoplayNext = true
    /** One-shot sleep timer: pause when the current Surah ends. */
    private var sleepAtEnd = false

    override fun onCreate() {
        super.onCreate()
        val dataSource = DefaultDataSource.Factory(this, OkHttpDataSource.Factory(http))
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    // Speech: on transient focus loss the system pauses instead of ducking,
                    // so recitation is never played quietly underneath something else.
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(SEEK_MS)
            .setSeekForwardIncrementMs(SEEK_MS)
            .build()

        // Apply saved preferences before the first controller connects.
        runBlocking {
            val s = settings.current()
            player.playbackParameters = PlaybackParameters(s.playbackSpeed)
            player.repeatMode = s.repeat.toPlayer()
            autoplayNext = s.autoplayNext
            player.pauseAtEndOfMediaItems = !autoplayNext
        }
        scope.launch {
            settings.settings.collect { s ->
                autoplayNext = s.autoplayNext
                player.pauseAtEndOfMediaItems = !autoplayNext || sleepAtEnd
            }
        }

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val t = mediaItem?.mediaId?.let(Track::fromKey) ?: return
                appScope.launch { library.recordPlay(t) }
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM && sleepAtEnd) {
                    sleepAtEnd = false
                    player.pauseAtEndOfMediaItems = !autoplayNext
                }
            }
            override fun onEvents(p: Player, events: Player.Events) {
                if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_MEDIA_METADATA_CHANGED)) {
                    publishWidget(p)
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) startProgressSaver(player) else { progressJob?.cancel(); saveProgress(player) }
            }
            override fun onRepeatModeChanged(repeatMode: Int) {
                scope.launch {
                    settings.setRepeat(when (repeatMode) {
                        Player.REPEAT_MODE_ONE -> RepeatSetting.One
                        Player.REPEAT_MODE_ALL -> RepeatSetting.All
                        else -> RepeatSetting.Off
                    })
                }
            }
            override fun onPlaybackParametersChanged(p: PlaybackParameters) {
                scope.launch { settings.setPlaybackSpeed(p.speed) }
            }
        })

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
                    val result = super.onConnect(session, controller)
                    // Only Rehla's own UI may use the custom sleep command.
                    if (controller.packageName != packageName) return result
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(result.availableSessionCommands.buildUpon().add(SLEEP_AT_END).build())
                        .setAvailablePlayerCommands(result.availablePlayerCommands)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession, controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand, args: Bundle,
                ): ListenableFuture<SessionResult> {
                    if (customCommand.customAction == SLEEP_AT_END.customAction) {
                        sleepAtEnd = args.getBoolean(KEY_ENABLED)
                        player.pauseAtEndOfMediaItems = !autoplayNext || sleepAtEnd
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    return super.onCustomCommand(session, controller, customCommand, args)
                }

                // Items from external controllers (e.g. a car or watch resuming) carry only an id: resolve them.
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> {
                    if (mediaItems.all { it.localConfiguration != null }) return Futures.immediateFuture(mediaItems)
                    return Futures.immediateFuture(runBlocking {
                        mediaItems.mapNotNull { item ->
                            if (item.localConfiguration != null) item
                            else Track.fromKey(item.mediaId)?.let { runCatching { resolver.resolve(it) }.getOrNull() }
                        }.toMutableList()
                    })
                }
            })
            .build()
    }

    /** Keeps the home-screen widget in step with playback. */
    private fun publishWidget(p: Player) {
        val item = p.currentMediaItem
        val t = item?.mediaId?.let(Track::fromKey)
        val snap = if (t == null) null else {
            val surah = surahs.get(t.surahId)
            NowPlayingSnapshot(t.surahId, item.mediaMetadata.title?.toString() ?: surah?.nameSimple.orEmpty(),
                surah?.nameArabic.orEmpty(), item.mediaMetadata.artist?.toString().orEmpty(), p.isPlaying)
        }
        NowPlayingStore.write(this, snap)
        appScope.launch { Widgets.updateNowPlaying(this@PlaybackService) }
    }

    private fun startProgressSaver(player: Player) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                delay(5_000)
                saveProgress(player)
            }
        }
    }

    private fun saveProgress(player: Player) {
        val t = player.currentMediaItem?.mediaId?.let(Track::fromKey) ?: return
        val pos = player.currentPosition
        val dur = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
        if (pos <= 0) return
        appScope.launch { library.saveProgress(t, pos, dur) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Stop the service when the user swipes the app away while nothing is playing. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        session?.run {
            saveProgress(player)
            player.release()
            release()
        }
        session = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val SEEK_MS = 10_000L
        private const val KEY_ENABLED = "enabled"
        val SLEEP_AT_END = SessionCommand("app.rehla.SLEEP_AT_END", Bundle.EMPTY)
        fun args(enabled: Boolean) = Bundle().apply { putBoolean(KEY_ENABLED, enabled) }
    }
}

fun RepeatSetting.toPlayer() = when (this) {
    RepeatSetting.Off -> Player.REPEAT_MODE_OFF
    RepeatSetting.All -> Player.REPEAT_MODE_ALL
    RepeatSetting.One -> Player.REPEAT_MODE_ONE
}
