package com.hmashik.nexacloud.ui.screens.viewer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class VideoAspectMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

data class MediaTrackChoice(
    val id: String,
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Media3VideoOptionsSheet(
    currentSpeed: Float,
    aspectMode: VideoAspectMode,
    isLandscape: Boolean,
    abLoopA: Long?,
    abLoopB: Long?,
    sleepTimerRemainingSec: Int?,
    sleepAtEndOfVideo: Boolean,
    videoTracks: List<MediaTrackChoice>,
    audioTracks: List<MediaTrackChoice>,
    subtitleTracks: List<MediaTrackChoice>,
    subtitlesDisabled: Boolean,
    onSelectSpeed: (Float) -> Unit,
    onSelectAspectMode: (VideoAspectMode) -> Unit,
    onToggleOrientation: () -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoop: () -> Unit,
    onSetSleepTimerMinutes: (Int?) -> Unit,
    onToggleSleepEndOfVideo: () -> Unit,
    onSelectVideoTrack: (MediaTrackChoice?) -> Unit,
    onSelectAudioTrack: (MediaTrackChoice) -> Unit,
    onSelectSubtitleTrack: (MediaTrackChoice?) -> Unit,
    onLoadExternalSubtitle: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onSaveToPhone: () -> Unit,
    onShare: () -> Unit,
    onOpenWithExternal: () -> Unit,
    onShowMediaInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Playback Controls", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            // Playback Speed
            SheetSectionHeader(Icons.Outlined.Speed, "Playback Speed")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speeds.forEach { spd ->
                    SheetOptionChip(
                        label = "${spd}x",
                        selected = currentSpeed == spd,
                        onClick = { onSelectSpeed(spd) }
                    )
                }
            }

            // Aspect Ratio & Orientation
            SheetSectionHeader(Icons.Outlined.AspectRatio, "Display & Orientation")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoAspectMode.entries.forEach { mode ->
                    SheetOptionChip(
                        label = mode.label,
                        selected = aspectMode == mode,
                        onClick = { onSelectAspectMode(mode) }
                    )
                }
                SheetOptionChip(
                    label = if (isLandscape) "Landscape" else "Portrait",
                    selected = isLandscape,
                    onClick = onToggleOrientation
                )
            }

            // Video Quality Tracks
            if (videoTracks.isNotEmpty()) {
                SheetSectionHeader(Icons.Outlined.HighQuality, "Video Quality")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val anyExplicit = videoTracks.any { it.isSelected }
                    SheetOptionChip(
                        label = "Auto",
                        selected = !anyExplicit,
                        onClick = { onSelectVideoTrack(null) }
                    )
                    videoTracks.forEach { track ->
                        SheetOptionChip(
                            label = track.label,
                            selected = track.isSelected,
                            onClick = { onSelectVideoTrack(track) }
                        )
                    }
                }
            }

            // Audio Tracks
            if (audioTracks.isNotEmpty()) {
                SheetSectionHeader(Icons.Outlined.GraphicEq, "Audio Track")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    audioTracks.forEach { track ->
                        SheetOptionChip(
                            label = track.label,
                            selected = track.isSelected,
                            onClick = { onSelectAudioTrack(track) }
                        )
                    }
                }
            }

            // Subtitles
            SheetSectionHeader(Icons.Outlined.ClosedCaption, "Subtitles")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SheetOptionChip(
                    label = "Off",
                    selected = subtitlesDisabled,
                    onClick = { onSelectSubtitleTrack(null) }
                )
                subtitleTracks.forEach { track ->
                    SheetOptionChip(
                        label = track.label,
                        selected = !subtitlesDisabled && track.isSelected,
                        onClick = { onSelectSubtitleTrack(track) }
                    )
                }
                OutlinedButton(
                    onClick = onLoadExternalSubtitle,
                    shape = CircleShape
                ) {
                    Icon(Icons.Outlined.Subtitles, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Load .srt / .vtt")
                }
            }

            // A-B Repeat
            SheetSectionHeader(Icons.Outlined.Repeat, "A-B Loop Repeat")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SheetOptionChip(
                    label = if (abLoopA != null) "A: ${formatPlayerTimeMs(abLoopA)}" else "Set A",
                    selected = abLoopA != null,
                    onClick = onSetLoopA
                )
                SheetOptionChip(
                    label = if (abLoopB != null) "B: ${formatPlayerTimeMs(abLoopB)}" else "Set B",
                    selected = abLoopB != null,
                    onClick = onSetLoopB
                )
                if (abLoopA != null || abLoopB != null) {
                    SheetOptionChip(
                        label = "Clear Loop",
                        selected = false,
                        onClick = onClearLoop
                    )
                }
            }

            // Sleep Timer
            SheetSectionHeader(Icons.Outlined.Timer, "Sleep Timer")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SheetOptionChip(
                    label = "Off",
                    selected = sleepTimerRemainingSec == null && !sleepAtEndOfVideo,
                    onClick = { onSetSleepTimerMinutes(null) }
                )
                listOf(15, 30, 60).forEach { mins ->
                    SheetOptionChip(
                        label = "${mins}m",
                        selected = false,
                        onClick = { onSetSleepTimerMinutes(mins) }
                    )
                }
                SheetOptionChip(
                    label = "End of video",
                    selected = sleepAtEndOfVideo,
                    onClick = onToggleSleepEndOfVideo
                )
            }
            if (sleepTimerRemainingSec != null) {
                val m = sleepTimerRemainingSec / 60
                val s = sleepTimerRemainingSec % 60
                Text(
                    text = "Pausing in %d:%02d".format(m, s),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Quick Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SheetActionPill(Icons.Outlined.GraphicEq, "Equalizer") {
                    onDismiss()
                    onOpenEqualizer()
                }
                SheetActionPill(Icons.Outlined.ScreenRotation, "Rotate") {
                    onToggleOrientation()
                }
                SheetActionPill(Icons.Outlined.SaveAlt, "Save") {
                    onDismiss()
                    onSaveToPhone()
                }
                SheetActionPill(Icons.Outlined.Share, "Share") {
                    onDismiss()
                    onShare()
                }
                SheetActionPill(Icons.Outlined.OpenInNew, "Open With") {
                    onDismiss()
                    onOpenWithExternal()
                }
                SheetActionPill(Icons.Outlined.Info, "Info") {
                    onDismiss()
                    onShowMediaInfo()
                }
            }
        }
    }
}

@Composable
private fun SheetSectionHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SheetOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun SheetActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun MediaInfoDialog(
    title: String,
    resolution: String,
    codec: String,
    durationMs: Long,
    pathOrUri: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Media Details", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("File: $title", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("Resolution: $resolution", style = MaterialTheme.typography.bodySmall)
                Text("Codec: $codec", style = MaterialTheme.typography.bodySmall)
                Text("Duration: ${formatPlayerTimeMs(durationMs)}", style = MaterialTheme.typography.bodySmall)
                Text("Source: $pathOrUri", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

internal fun formatPlayerTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}
