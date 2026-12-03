package com.hmashik.nexacloud.media

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class MusicTrackItem(
    val id: String,
    val title: String,
    val pathOrUri: String,
    val artist: String = "NexaCloud Audio"
)

data class MusicPlayerState(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val currentTitle: String = "",
    val currentArtist: String = "",
    val currentMediaId: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 1L,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false,
    val queueSize: Int = 0,
    val currentIndex: Int = 0,
    val audioSessionId: Int = 0,
    val sleepTimerRemainingSec: Int? = null,
    val stopAfterCurrentTrack: Boolean = false,
    val errorMessage: String? = null
) {
    val hasActiveTrack: Boolean
        get() = queueSize > 0 && currentTitle.isNotBlank()
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MusicPlaybackEntryPoint {
    fun musicPlaybackController(): MusicPlaybackController
}

fun getMusicPlaybackController(context: Context): MusicPlaybackController {
    return EntryPointAccessors.fromApplication(
        context.applicationContext,
        MusicPlaybackEntryPoint::class.java
    ).musicPlaybackController()
}

@Singleton
class MusicPlaybackController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var positionJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var pendingAction: ((MediaController) -> Unit)? = null

    init {
        scope.launch {
            MusicSessionBridge.audioSessionId.collect { sid ->
                _state.update { it.copy(audioSessionId = sid) }
            }
        }
    }

    private fun ensureConnected(onReady: (MediaController) -> Unit) {
        val current = controller
        if (current != null && current.isConnected) {
            onReady(current)
            return
        }
        pendingAction = onReady
        if (controllerFuture != null) return

        val token = SessionToken(context, ComponentName(context, NexaMusicService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    mc.addListener(playerListener)
                    _state.update {
                        it.copy(
                            isConnected = true,
                            isPlaying = mc.isPlaying,
                            playbackSpeed = mc.playbackParameters.speed,
                            repeatMode = mc.repeatMode,
                            shuffleEnabled = mc.shuffleModeEnabled
                        )
                    }
                    syncMetadataFromController(mc)
                    startPositionTicker()
                    pendingAction?.invoke(mc)
                    pendingAction = null
                }.onFailure { err ->
                    controllerFuture = null
                    _state.update { it.copy(errorMessage = err.localizedMessage ?: "Audio service unavailable.") }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            controller?.let { mc ->
                syncMetadataFromController(mc)
                if (playbackState == Player.STATE_ENDED && _state.value.stopAfterCurrentTrack) {
                    mc.pause()
                    _state.update { it.copy(stopAfterCurrentTrack = false) }
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (_state.value.stopAfterCurrentTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                controller?.pause()
                _state.update { it.copy(stopAfterCurrentTrack = false) }
            }
            controller?.let { syncMetadataFromController(it) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _state.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(errorMessage = error.localizedMessage ?: "Unable to play this audio stream.") }
        }
    }

    private fun syncMetadataFromController(mc: MediaController) {
        val currentItem = mc.currentMediaItem
        val metaTitle = currentItem?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() } ?: ""
        val metaArtist = currentItem?.mediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() } ?: "NexaCloud Audio"
        val dur = mc.duration.takeIf { it > 0L } ?: 1L
        _state.update {
            it.copy(
                currentTitle = metaTitle,
                currentArtist = metaArtist,
                currentMediaId = currentItem?.mediaId.orEmpty(),
                positionMs = mc.currentPosition.coerceAtLeast(0L),
                durationMs = dur,
                queueSize = mc.mediaItemCount,
                currentIndex = mc.currentMediaItemIndex.coerceAtLeast(0)
            )
        }
    }

    private fun startPositionTicker() {
        if (positionJob?.isActive == true) return
        positionJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && mc.isConnected) {
                    val dur = mc.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    _state.update {
                        it.copy(
                            positionMs = mc.currentPosition.coerceAtLeast(0L),
                            durationMs = dur.coerceAtLeast(1L),
                            isPlaying = mc.isPlaying,
                            queueSize = mc.mediaItemCount,
                            currentIndex = mc.currentMediaItemIndex.coerceAtLeast(0)
                        )
                    }
                }
                delay(300L)
            }
        }
    }

    fun playSingle(pathOrUri: String, title: String, mediaId: String = pathOrUri) {
        playQueue(
            items = listOf(MusicTrackItem(id = mediaId, title = title, pathOrUri = pathOrUri)),
            startIndex = 0
        )
    }

    fun playQueue(items: List<MusicTrackItem>, startIndex: Int = 0) {
        if (items.isEmpty()) return
        val safeStart = startIndex.coerceIn(0, items.lastIndex)
        ensureConnected { mc ->
            val mediaItems = items.map { item ->
                val uri = if (item.pathOrUri.startsWith("content://")) {
                    Uri.parse(item.pathOrUri)
                } else {
                    Uri.fromFile(File(item.pathOrUri))
                }
                MediaItem.Builder()
                    .setMediaId(item.id)
                    .setUri(uri)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(item.title)
                            .setArtist(item.artist)
                            .build()
                    )
                    .build()
            }
            _state.update { it.copy(errorMessage = null) }
            mc.setMediaItems(mediaItems, safeStart, 0L)
            mc.prepare()
            mc.play()
            syncMetadataFromController(mc)
        }
    }

    fun togglePlayPause() {
        ensureConnected { mc ->
            if (mc.isPlaying) mc.pause() else mc.play()
        }
    }

    fun seekTo(positionMs: Long) {
        ensureConnected { mc ->
            mc.seekTo(positionMs.coerceAtLeast(0L))
            _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
        }
    }

    fun rewind10s() {
        ensureConnected { mc ->
            val target = (mc.currentPosition - 10_000L).coerceAtLeast(0L)
            mc.seekTo(target)
        }
    }

    fun forward10s() {
        ensureConnected { mc ->
            val dur = mc.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
            val target = (mc.currentPosition + 10_000L).coerceAtMost(dur)
            mc.seekTo(target)
        }
    }

    fun skipNext() {
        ensureConnected { mc ->
            if (mc.hasNextMediaItem()) mc.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        ensureConnected { mc ->
            if (mc.currentPosition > 3_000L) {
                mc.seekTo(0L)
            } else if (mc.hasPreviousMediaItem()) {
                mc.seekToPreviousMediaItem()
            }
        }
    }

    fun setSpeed(speed: Float) {
        ensureConnected { mc ->
            mc.playbackParameters = PlaybackParameters(speed)
            _state.update { it.copy(playbackSpeed = speed) }
        }
    }

    fun toggleShuffle() {
        ensureConnected { mc ->
            mc.shuffleModeEnabled = !mc.shuffleModeEnabled
        }
    }

    fun cycleRepeatMode() {
        ensureConnected { mc ->
            val next = when (mc.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            mc.repeatMode = next
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes == null || minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = null, stopAfterCurrentTrack = false) }
            return
        }
        val totalSec = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = totalSec, stopAfterCurrentTrack = false) }
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (remaining <= 0) {
                controller?.pause()
                _state.update { it.copy(sleepTimerRemainingSec = null) }
            }
        }
    }

    fun setStopAfterCurrentTrack(enabled: Boolean) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _state.update { it.copy(sleepTimerRemainingSec = null, stopAfterCurrentTrack = enabled) }
    }

    fun stopPlayback() {
        sleepTimerJob?.cancel()
        controller?.let { mc ->
            mc.pause()
            mc.clearMediaItems()
        }
        _state.update {
            it.copy(
                isPlaying = false,
                currentTitle = "",
                currentMediaId = "",
                queueSize = 0,
                positionMs = 0L,
                durationMs = 1L,
                sleepTimerRemainingSec = null,
                stopAfterCurrentTrack = false
            )
        }
    }
}
