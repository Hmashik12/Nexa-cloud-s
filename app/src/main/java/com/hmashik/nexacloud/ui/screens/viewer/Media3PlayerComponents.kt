package com.hmashik.nexacloud.ui.screens.viewer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.hmashik.nexacloud.media.getMusicPlaybackController
import com.hmashik.nexacloud.ui.components.NexaErrorBanner
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.screens.tools.shareLocalPathOrUri
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.utils.FileUtils
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private val SPEED_OPTIONS = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)

private enum class GestureAxis { NONE, HORIZONTAL, VERTICAL_LEFT, VERTICAL_RIGHT }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(UnstableApi::class)
@Composable
fun Media3VideoPlayer(
    file: File,
    onSaveToPhone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Media3VideoPlayer(
        filePath = file.absolutePath,
        onSaveToPhone = onSaveToPhone,
        modifier = modifier
    )
}

@OptIn(UnstableApi::class)
@Composable
fun Media3VideoPlayer(
    filePath: String,
    onSaveToPhone: () -> Unit,
    modifier: Modifier = Modifier,
    onPreviousMedia: (() -> Unit)? = null,
    onNextMedia: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val styleTokens = LocalAppStyleTokens.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    val mediaUri = remember(filePath) {
        if (filePath.startsWith("content://")) Uri.parse(filePath) else Uri.fromFile(File(filePath))
    }
    val exoPlayer = remember(filePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            prepare()
            playWhenReady = true
        }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectMode by remember { mutableStateOf(VideoAspectMode.FIT) }
    var isLandscape by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var showOverlay by remember { mutableStateOf(true) }
    var playerError by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = isLocked || isLandscape) {
        if (isLocked) {
            isLocked = false
            showOverlay = true
        } else if (isLandscape) {
            isLandscape = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    var abLoopA by remember { mutableStateOf<Long?>(null) }
    var abLoopB by remember { mutableStateOf<Long?>(null) }
    var sleepTimerRemainingSec by remember { mutableStateOf<Int?>(null) }
    var sleepAtEndOfVideo by remember { mutableStateOf(false) }

    var showMoreSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showMediaInfo by remember { mutableStateOf(false) }

    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var videoCodec by remember { mutableStateOf("Auto") }
    var audioSessionId by remember { mutableIntStateOf(exoPlayer.audioSessionId) }

    var hudMessage by remember { mutableStateOf<String?>(null) }
    var scrubTargetMs by remember { mutableStateOf<Long?>(null) }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { subUri ->
        if (subUri != null) {
            val subName = FileUtils.queryDisplayName(context, subUri).ifBlank { "subtitle.srt" }
            val mime = if (subName.endsWith(".vtt", ignoreCase = true)) {
                MimeTypes.TEXT_VTT
            } else {
                MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mime)
                .setLanguage("en")
                .setLabel(subName)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val wasPlaying = exoPlayer.isPlaying
            val updatedItem = MediaItem.Builder()
                .setUri(mediaUri)
                .setSubtitleConfigurations(listOf(subConfig))
                .build()
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
            exoPlayer.setMediaItem(updatedItem, resumePos)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = wasPlaying
            hudMessage = "Loaded: $subName"
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = exoPlayer.duration
                if (dur > 0L) durationMs = dur
                if (playbackState == Player.STATE_ENDED && sleepAtEndOfVideo) {
                    exoPlayer.pause()
                    sleepAtEndOfVideo = false
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
                tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.length > 0 }?.let { vg ->
                    vg.getTrackFormat(0).codecs?.takeIf { it.isNotBlank() }?.let { videoCodec = it }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoWidth = videoSize.width
                videoHeight = videoSize.height
            }

            override fun onAudioSessionIdChanged(newSessionId: Int) {
                audioSessionId = newSessionId
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = error.localizedMessage ?: "Playback failed for this video stream."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(exoPlayer, abLoopA, abLoopB) {
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            positionMs = pos
            val dur = exoPlayer.duration
            if (dur > 0L) durationMs = dur
            val a = abLoopA
            val b = abLoopB
            if (a != null && b != null && b > a && pos >= b && exoPlayer.isPlaying) {
                exoPlayer.seekTo(a)
            }
            delay(250L)
        }
    }

    LaunchedEffect(sleepTimerRemainingSec) {
        val start = sleepTimerRemainingSec ?: return@LaunchedEffect
        if (start <= 0) {
            exoPlayer.pause()
            sleepTimerRemainingSec = null
            return@LaunchedEffect
        }
        delay(1000L)
        sleepTimerRemainingSec = (start - 1).coerceAtLeast(0)
    }

    LaunchedEffect(hudMessage) {
        if (hudMessage != null) {
            delay(1400L)
            hudMessage = null
        }
    }

    LaunchedEffect(showOverlay, isPlaying, isLocked) {
        if (showOverlay && isPlaying && !isLocked) {
            delay(4000L)
            showOverlay = false
        }
    }

    val videoTracks = remember(currentTracks) { extractTrackChoices(currentTracks, C.TRACK_TYPE_VIDEO) }
    val audioTracks = remember(currentTracks) { extractTrackChoices(currentTracks, C.TRACK_TYPE_AUDIO) }
    val subtitleTracks = remember(currentTracks) { extractTrackChoices(currentTracks, C.TRACK_TYPE_TEXT) }
    val subtitlesDisabled = remember(currentTracks, exoPlayer.trackSelectionParameters) {
        exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) ||
            subtitleTracks.none { it.isSelected }
    }

    val resolvedTitle = remember(filePath) {
        if (filePath.startsWith("content://")) FileUtils.queryDisplayName(context, Uri.parse(filePath))
        else File(filePath).name
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        playerError?.let { msg ->
            NexaErrorBanner(
                message = msg,
                actionLabel = "External",
                onAction = { openExternalMediaIntent(context, filePath, "video/*") }
            )
        }

        // Rectangular Video Frame (never circular)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            val boxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val boxHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val videoBoxModifier = when (aspectMode) {
                VideoAspectMode.RATIO_16_9 -> Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                VideoAspectMode.RATIO_4_3 -> Modifier.fillMaxWidth().aspectRatio(4f / 3f)
                else -> Modifier.fillMaxSize()
            }

            Box(
                modifier = videoBoxModifier
                    .pointerInput(isLocked) {
                        detectTapGestures(
                            onTap = { showOverlay = !showOverlay },
                            onDoubleTap = { offset ->
                                if (isLocked) {
                                    showOverlay = true
                                    return@detectTapGestures
                                }
                                when {
                                    offset.x < boxWidthPx * 0.38f -> {
                                        val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                        hudMessage = "-10s"
                                    }
                                    offset.x > boxWidthPx * 0.62f -> {
                                        val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                        hudMessage = "+10s"
                                    }
                                    else -> {
                                        if (exoPlayer.isPlaying) {
                                            exoPlayer.pause()
                                            hudMessage = "Paused"
                                        } else {
                                            exoPlayer.play()
                                            hudMessage = "Playing"
                                        }
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(isLocked, durationMs) {
                        if (isLocked) return@pointerInput
                        var axis = GestureAxis.NONE
                        var dragStartX = 0f
                        var totalDx = 0f
                        var totalDy = 0f
                        var basePosMs = 0L
                        var baseBrightness = 0.5f
                        var baseVolume = 0

                        detectDragGestures(
                            onDragStart = { start ->
                                axis = GestureAxis.NONE
                                dragStartX = start.x
                                totalDx = 0f
                                totalDy = 0f
                                basePosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                baseBrightness = activity?.window?.attributes?.screenBrightness
                                    ?.takeIf { it >= 0f } ?: 0.5f
                                baseVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            },
                            onDragEnd = {
                                if (axis == GestureAxis.HORIZONTAL) {
                                    scrubTargetMs?.let { target ->
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                    }
                                }
                                scrubTargetMs = null
                                axis = GestureAxis.NONE
                            },
                            onDragCancel = {
                                scrubTargetMs = null
                                axis = GestureAxis.NONE
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                totalDx += dragAmount.x
                                totalDy += dragAmount.y
                                if (axis == GestureAxis.NONE && (abs(totalDx) > 14f || abs(totalDy) > 14f)) {
                                    axis = if (abs(totalDx) > abs(totalDy)) {
                                        GestureAxis.HORIZONTAL
                                    } else if (dragStartX < boxWidthPx * 0.5f) {
                                        GestureAxis.VERTICAL_LEFT
                                    } else {
                                        GestureAxis.VERTICAL_RIGHT
                                    }
                                }
                                when (axis) {
                                    GestureAxis.HORIZONTAL -> {
                                        val deltaMs = ((totalDx / boxWidthPx) * 90_000f).toLong()
                                        val target = (basePosMs + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(1L))
                                        scrubTargetMs = target
                                        val diffSec = ((target - basePosMs) / 1000L)
                                        val sign = if (diffSec >= 0) "+" else ""
                                        hudMessage = "${formatPlayerTimeMs(target)} / ${formatPlayerTimeMs(durationMs)} (${sign}${diffSec}s)"
                                    }
                                    GestureAxis.VERTICAL_LEFT -> {
                                        val nextBrightness = (baseBrightness - (totalDy / boxHeightPx) * 1.1f).coerceIn(0.05f, 1.0f)
                                        activity?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = nextBrightness
                                            win.attributes = lp
                                        }
                                        hudMessage = "Brightness ${(nextBrightness * 100f).roundToInt()}%"
                                    }
                                    GestureAxis.VERTICAL_RIGHT -> {
                                        val deltaVol = (-(totalDy / boxHeightPx) * maxVolume * 1.2f).roundToInt()
                                        val nextVol = (baseVolume + deltaVol).coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                        val pct = ((nextVol.toFloat() / maxVolume.toFloat()) * 100f).roundToInt()
                                        hudMessage = "Volume $pct%"
                                    }
                                    GestureAxis.NONE -> Unit
                                }
                            }
                        )
                    }
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            player = exoPlayer
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { view ->
                        view.resizeMode = when (aspectMode) {
                            VideoAspectMode.FIT, VideoAspectMode.RATIO_16_9, VideoAspectMode.RATIO_4_3 ->
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            VideoAspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            VideoAspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Gesture / Scrub HUD pill
            androidx.compose.animation.AnimatedVisibility(
                visible = hudMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val msg = hudMessage.orEmpty()
                        if (msg.startsWith("Brightness")) {
                            Icon(Icons.Outlined.BrightnessMedium, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        } else if (msg.startsWith("Volume")) {
                            Icon(Icons.Outlined.VolumeUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // Overlay Top Action Pills
            androidx.compose.animation.AnimatedVisibility(
                visible = showOverlay || isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isLocked) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.60f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val entries = VideoAspectMode.entries
                                    val nextIdx = (entries.indexOf(aspectMode) + 1) % entries.size
                                    aspectMode = entries[nextIdx]
                                    hudMessage = "Ratio: ${aspectMode.label}"
                                }
                                .testTag("video_aspect_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.AspectRatio, contentDescription = "Aspect ratio", tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(aspectMode.label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.60f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    isLandscape = !isLandscape
                                    activity?.requestedOrientation = if (isLandscape) {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    }
                                }
                                .testTag("video_rotate_toggle")
                        ) {
                            Box(modifier = Modifier.padding(7.dp)) {
                                Icon(Icons.Outlined.ScreenRotation, contentDescription = "Rotate screen", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.60f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showMoreSheet = true }
                                .testTag("video_more_options")
                        ) {
                            Box(modifier = Modifier.padding(7.dp)) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "More video options", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isLocked) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.60f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                isLocked = !isLocked
                                showOverlay = !isLocked
                            }
                            .testTag("video_lock_toggle")
                    ) {
                        Box(modifier = Modifier.padding(7.dp)) {
                            Icon(
                                imageVector = if (isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                contentDescription = if (isLocked) "Unlock controls" else "Lock controls",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom Transport Card (hidden when Screen Locked)
        if (!isLocked) {
            NexaGlassCard(
                shape = RoundedCornerShape(styleTokens.cardCornerRadius),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Slider(
                        value = (scrubTargetMs ?: positionMs).toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                        onValueChange = { target ->
                            positionMs = target.toLong()
                            exoPlayer.seekTo(positionMs)
                        },
                        valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(formatPlayerTimeMs(positionMs), style = MaterialTheme.typography.labelSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onPreviousMedia != null) {
                                IconButton(
                                    onClick = onPreviousMedia,
                                    modifier = Modifier.testTag("video_prev_media")
                                ) {
                                    Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous video")
                                }
                            }
                            IconButton(
                                onClick = { exoPlayer.seekTo((positionMs - 10_000L).coerceAtLeast(0L)) },
                                modifier = Modifier.testTag("video_rewind_10s")
                            ) {
                                Icon(Icons.Outlined.Replay10, contentDescription = "Rewind 10s")
                            }
                            Button(
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                                shape = CircleShape,
                                modifier = Modifier.testTag("video_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play"
                                )
                            }
                            IconButton(
                                onClick = { exoPlayer.seekTo((positionMs + 10_000L).coerceAtMost(durationMs)) },
                                modifier = Modifier.testTag("video_forward_10s")
                            ) {
                                Icon(Icons.Outlined.Forward10, contentDescription = "Forward 10s")
                            }
                            if (onNextMedia != null) {
                                IconButton(
                                    onClick = onNextMedia,
                                    modifier = Modifier.testTag("video_next_media")
                                ) {
                                    Icon(Icons.Outlined.SkipNext, contentDescription = "Next video")
                                }
                            }
                        }
                        Text(formatPlayerTimeMs(durationMs), style = MaterialTheme.typography.labelSmall)
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SPEED_OPTIONS.forEach { spd ->
                            val active = playbackSpeed == spd
                            Surface(
                                shape = CircleShape,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        playbackSpeed = spd
                                        exoPlayer.playbackParameters = PlaybackParameters(spd)
                                    }
                            ) {
                                Text(
                                    text = "${spd}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showEqualizerSheet = true },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("EQ", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onSaveToPhone,
                            shape = CircleShape
                        ) {
                            Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    if (showMoreSheet) {
        Media3VideoOptionsSheet(
            currentSpeed = playbackSpeed,
            aspectMode = aspectMode,
            isLandscape = isLandscape,
            abLoopA = abLoopA,
            abLoopB = abLoopB,
            sleepTimerRemainingSec = sleepTimerRemainingSec,
            sleepAtEndOfVideo = sleepAtEndOfVideo,
            videoTracks = videoTracks,
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks,
            subtitlesDisabled = subtitlesDisabled,
            onSelectSpeed = { spd ->
                playbackSpeed = spd
                exoPlayer.playbackParameters = PlaybackParameters(spd)
            },
            onSelectAspectMode = { aspectMode = it },
            onToggleOrientation = {
                isLandscape = !isLandscape
                activity?.requestedOrientation = if (isLandscape) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            },
            onSetLoopA = {
                abLoopA = positionMs
                if (abLoopB != null && abLoopB!! <= positionMs) abLoopB = null
                hudMessage = "Loop A: ${formatPlayerTimeMs(positionMs)}"
            },
            onSetLoopB = {
                if (abLoopA == null) abLoopA = 0L
                if (positionMs > (abLoopA ?: 0L)) {
                    abLoopB = positionMs
                    hudMessage = "Loop A-B Active"
                }
            },
            onClearLoop = {
                abLoopA = null
                abLoopB = null
            },
            onSetSleepTimerMinutes = { mins ->
                sleepAtEndOfVideo = false
                sleepTimerRemainingSec = mins?.let { it * 60 }
            },
            onToggleSleepEndOfVideo = {
                sleepTimerRemainingSec = null
                sleepAtEndOfVideo = !sleepAtEndOfVideo
            },
            onSelectVideoTrack = { choice ->
                applyTrackChoice(exoPlayer, currentTracks, C.TRACK_TYPE_VIDEO, choice)
            },
            onSelectAudioTrack = { choice ->
                applyTrackChoice(exoPlayer, currentTracks, C.TRACK_TYPE_AUDIO, choice)
            },
            onSelectSubtitleTrack = { choice ->
                applyTrackChoice(exoPlayer, currentTracks, C.TRACK_TYPE_TEXT, choice)
            },
            onLoadExternalSubtitle = {
                subtitlePicker.launch(arrayOf("application/x-subrip", "text/vtt", "text/*", "*/*"))
            },
            onOpenEqualizer = { showEqualizerSheet = true },
            onSaveToPhone = onSaveToPhone,
            onShare = { shareLocalPathOrUri(context, filePath, "video/*", resolvedTitle) },
            onOpenWithExternal = { openExternalMediaIntent(context, filePath, "video/*") },
            onShowMediaInfo = { showMediaInfo = true },
            onDismiss = { showMoreSheet = false }
        )
    }

    if (showEqualizerSheet) {
        Media3EqualizerSheet(
            audioSessionId = audioSessionId,
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showMediaInfo) {
        MediaInfoDialog(
            title = resolvedTitle,
            resolution = if (videoWidth > 0 && videoHeight > 0) "${videoWidth} × ${videoHeight}" else "Unknown",
            codec = videoCodec,
            durationMs = durationMs,
            pathOrUri = filePath,
            onDismiss = { showMediaInfo = false }
        )
    }
}

@Composable
fun Media3AudioPlayer(
    file: File,
    title: String,
    onSaveToPhone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Media3AudioPlayer(
        filePath = file.absolutePath,
        title = title,
        onSaveToPhone = onSaveToPhone,
        modifier = modifier
    )
}

@Composable
fun Media3AudioPlayer(
    filePath: String,
    title: String,
    onSaveToPhone: () -> Unit,
    modifier: Modifier = Modifier,
    onPreviousMedia: (() -> Unit)? = null,
    onNextMedia: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val styleTokens = LocalAppStyleTokens.current
    val musicController = remember(context) { getMusicPlaybackController(context) }
    val state by musicController.state.collectAsStateWithLifecycle()
    var showEqualizerSheet by remember { mutableStateOf(false) }

    LaunchedEffect(filePath, title) {
        if (state.currentMediaId != filePath) {
            musicController.playSingle(pathOrUri = filePath, title = title, mediaId = filePath)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        NexaGlassCard(
            shape = RoundedCornerShape(styleTokens.cardCornerRadius),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                state.errorMessage?.let { msg ->
                    NexaErrorBanner(
                        message = msg,
                        actionLabel = "External",
                        onAction = { openExternalMediaIntent(context, filePath, "audio/*") }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AudioFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = state.currentTitle.ifBlank { title },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(title.substringAfterLast('.', "").uppercase().ifBlank { "AUDIO" })
                        if (state.queueSize > 1) {
                            append(" • Track ${state.currentIndex + 1} of ${state.queueSize}")
                        }
                        if (state.isPlaying) append(" • Background Ready")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Slider(
                    value = state.positionMs.toFloat().coerceIn(0f, state.durationMs.toFloat().coerceAtLeast(1f)),
                    onValueChange = { pos -> musicController.seekTo(pos.toLong()) },
                    valueRange = 0f..state.durationMs.toFloat().coerceAtLeast(1f)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatPlayerTimeMs(state.positionMs), style = MaterialTheme.typography.labelSmall)
                    Text(formatPlayerTimeMs(state.durationMs), style = MaterialTheme.typography.labelSmall)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { musicController.toggleShuffle() }) {
                        Icon(
                            Icons.Outlined.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.queueSize > 1 || onPreviousMedia != null) {
                        IconButton(
                            onClick = {
                                if (state.queueSize > 1) musicController.skipPrevious()
                                else onPreviousMedia?.invoke()
                            },
                            modifier = Modifier.testTag("audio_prev_track")
                        ) {
                            Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous track")
                        }
                    } else {
                        IconButton(
                            onClick = { musicController.rewind10s() },
                            modifier = Modifier.testTag("audio_rewind_10s")
                        ) {
                            Icon(Icons.Outlined.Replay10, contentDescription = "Rewind 10s")
                        }
                    }
                    Button(
                        onClick = { musicController.togglePlayPause() },
                        shape = CircleShape,
                        modifier = Modifier
                            .size(62.dp)
                            .testTag("audio_play_pause")
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play"
                        )
                    }
                    if (state.queueSize > 1 || onNextMedia != null) {
                        IconButton(
                            onClick = {
                                if (state.queueSize > 1) musicController.skipNext()
                                else onNextMedia?.invoke()
                            },
                            modifier = Modifier.testTag("audio_next_track")
                        ) {
                            Icon(Icons.Outlined.SkipNext, contentDescription = "Next track")
                        }
                    } else {
                        IconButton(
                            onClick = { musicController.forward10s() },
                            modifier = Modifier.testTag("audio_forward_10s")
                        ) {
                            Icon(Icons.Outlined.Forward10, contentDescription = "Forward 10s")
                        }
                    }
                    IconButton(onClick = { musicController.cycleRepeatMode() }) {
                        Icon(
                            imageVector = if (state.repeatMode == Player.REPEAT_MODE_ONE) {
                                Icons.Outlined.RepeatOne
                            } else {
                                Icons.Outlined.Repeat
                            },
                            contentDescription = "Repeat mode",
                            tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SPEED_OPTIONS.forEach { spd ->
                        val active = state.playbackSpeed == spd
                        Surface(
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { musicController.setSpeed(spd) }
                        ) {
                            Text(
                                text = "${spd}x",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showEqualizerSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("EQ", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (state.sleepTimerRemainingSec != null || state.stopAfterCurrentTrack) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                when {
                                    state.sleepTimerRemainingSec != null -> musicController.setStopAfterCurrentTrack(true)
                                    state.stopAfterCurrentTrack -> musicController.setSleepTimerMinutes(null)
                                    else -> musicController.setSleepTimerMinutes(20)
                                }
                            }
                    ) {
                        val timerText = when {
                            state.sleepTimerRemainingSec != null -> "Sleep ${(state.sleepTimerRemainingSec!! / 60) + 1}m"
                            state.stopAfterCurrentTrack -> "Stop after track"
                            else -> "Timer"
                        }
                        Text(
                            text = timerText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (state.sleepTimerRemainingSec != null || state.stopAfterCurrentTrack) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveToPhone,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.SaveAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save to Audio", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { musicController.stopPlayback() },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Outlined.Stop, contentDescription = "Stop background audio")
                    }
                }
            }
        }
    }

    if (showEqualizerSheet) {
        Media3EqualizerSheet(
            audioSessionId = state.audioSessionId,
            onDismiss = { showEqualizerSheet = false }
        )
    }
}

private fun extractTrackChoices(tracks: Tracks, trackType: Int): List<MediaTrackChoice> {
    val result = mutableListOf<MediaTrackChoice>()
    tracks.groups.forEachIndexed { gIdx, group ->
        if (group.type != trackType) return@forEachIndexed
        for (tIdx in 0 until group.length) {
            if (!group.isTrackSupported(tIdx)) continue
            val fmt = group.getTrackFormat(tIdx)
            val label = when (trackType) {
                C.TRACK_TYPE_VIDEO -> if (fmt.height > 0) "${fmt.height}p" else "Video ${result.size + 1}"
                C.TRACK_TYPE_AUDIO -> fmt.label ?: fmt.language?.uppercase() ?: "Audio ${result.size + 1}"
                C.TRACK_TYPE_TEXT -> fmt.label ?: fmt.language?.uppercase() ?: "Subtitle ${result.size + 1}"
                else -> "Track ${result.size + 1}"
            }
            result += MediaTrackChoice(
                id = "${trackType}_${gIdx}_$tIdx",
                label = label,
                groupIndex = gIdx,
                trackIndex = tIdx,
                isSelected = group.isTrackSelected(tIdx)
            )
        }
    }
    return result
}

private fun applyTrackChoice(
    exoPlayer: ExoPlayer,
    tracks: Tracks,
    trackType: Int,
    choice: MediaTrackChoice?
) {
    val builder = exoPlayer.trackSelectionParameters.buildUpon()
    if (choice == null) {
        builder.clearOverridesOfType(trackType)
        if (trackType == C.TRACK_TYPE_TEXT) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        }
    } else {
        val group = tracks.groups.getOrNull(choice.groupIndex) ?: return
        builder.setTrackTypeDisabled(trackType, false)
        builder.clearOverridesOfType(trackType)
        builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
    }
    exoPlayer.trackSelectionParameters = builder.build()
}

private fun openExternalMediaIntent(context: Context, pathOrUri: String, mimeType: String) {
    runCatching {
        val uri = if (pathOrUri.startsWith("content://")) {
            Uri.parse(pathOrUri)
        } else {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(pathOrUri))
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Open with"))
    }
}
