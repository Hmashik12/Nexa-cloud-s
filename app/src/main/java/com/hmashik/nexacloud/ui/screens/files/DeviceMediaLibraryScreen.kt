package com.hmashik.nexacloud.ui.screens.files

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.data.repository.PeopleAlbumCluster
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.DeviceFileItem
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.media.MusicTrackItem
import com.hmashik.nexacloud.media.getMusicPlaybackController
import com.hmashik.nexacloud.ui.components.CloudFileCompactRow
import com.hmashik.nexacloud.ui.components.CloudFileDetailsRow
import com.hmashik.nexacloud.ui.components.CloudFileGridCard
import com.hmashik.nexacloud.ui.components.CloudFileListRow
import com.hmashik.nexacloud.ui.components.ConfirmDeleteDialog
import com.hmashik.nexacloud.ui.components.DownloadToViewDialog
import com.hmashik.nexacloud.ui.components.FilePreviewDialog
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.components.ViewModeSelectorButton
import com.hmashik.nexacloud.ui.screens.tools.shareLocalFile
import com.hmashik.nexacloud.utils.ApkInstallerHelper
import java.io.File

@Composable
fun DeviceMediaLibraryScreen(
    mode: String,
    onBack: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit,
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: FilesViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val musicController = remember(context) { getMusicPlaybackController(context) }
    val musicState by musicController.state.collectAsStateWithLifecycle()

    var deviceItems by remember { mutableStateOf<List<DeviceFileItem>>(emptyList()) }
    var peopleClusters by remember { mutableStateOf<List<PeopleAlbumCluster>>(emptyList()) }
    var selectedClusterId by remember { mutableStateOf<String?>(null) }
    var isScanningFaces by remember { mutableStateOf(false) }

    var downloadPromptFile by remember { mutableStateOf<CloudFile?>(null) }
    var previewFile by remember { mutableStateOf<CloudFile?>(null) }
    var deleteTarget by remember { mutableStateOf<DeviceFileItem?>(null) }

    LaunchedEffect(mode, state.favoritePaths) {
        deviceItems = viewModel.loadMediaLibrary(mode)
    }

    LaunchedEffect(mode, state.peopleAlbumsEnabled, deviceItems) {
        if (mode == "PHOTOS_VIDEOS" && state.peopleAlbumsEnabled && deviceItems.isNotEmpty()) {
            isScanningFaces = true
            peopleClusters = viewModel.scanPeopleAlbums(deviceItems)
            isScanningFaces = false
        } else if (!state.peopleAlbumsEnabled) {
            selectedClusterId = null
            peopleClusters = emptyList()
        }
    }

    val visibleDeviceItems = remember(deviceItems, selectedClusterId, peopleClusters) {
        val cid = selectedClusterId ?: return@remember deviceItems
        val bucket = peopleClusters.firstOrNull { it.id == cid } ?: return@remember deviceItems
        deviceItems.filter { it.path in bucket.matchingPaths }
    }

    val musicTracks = remember(deviceItems, mode) {
        if (mode != "MUSIC") emptyList()
        else deviceItems.map { item ->
            val target = if (File(item.path).exists()) item.path else (item.contentUri ?: item.path)
            MusicTrackItem(
                id = target,
                title = item.name.substringBeforeLast('.'),
                pathOrUri = target
            )
        }
    }

    val title = when (mode) {
        "PHOTOS_VIDEOS" -> "Photos & videos"
        "MUSIC" -> "Music"
        "STARRED" -> "Starred"
        else -> "Library"
    }
    val emptyIcon = when (mode) {
        "MUSIC" -> Icons.Outlined.LibraryMusic
        "STARRED" -> Icons.Outlined.Star
        else -> Icons.Outlined.PhotoLibrary
    }

    val columns = if (state.viewMode == ViewMode.GRID) 3 else 1

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onBack() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    val subtitle = if (mode == "STARRED") {
                        "${state.starredCloudFiles.size} cloud • ${deviceItems.size} device"
                    } else {
                        "${visibleDeviceItems.size} items on this device"
                    }
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ViewModeSelectorButton(
                    currentMode = state.viewMode,
                    onSelectMode = { viewModel.setViewMode(it) },
                    containerColor = MaterialTheme.colorScheme.surface
                )
            }

            if (mode == "MUSIC" && musicTracks.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { musicController.playQueue(musicTracks, startIndex = 0) },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("music_play_all")
                    ) {
                        Icon(Icons.Outlined.PlaylistPlay, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play All (${musicTracks.size})", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            musicController.playQueue(musicTracks.shuffled(), startIndex = 0)
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("music_shuffle_all")
                    ) {
                        Icon(Icons.Outlined.Shuffle, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle")
                    }
                }
            }

            if (mode == "PHOTOS_VIDEOS" && deviceItems.isNotEmpty()) {
                if (!state.peopleAlbumsEnabled) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Face, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("People Albums (On-Device)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "Find portraits & group photos locally. Never uploaded.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { viewModel.setPeopleAlbumsEnabled(true) },
                                modifier = Modifier.testTag("enable_people_albums")
                            ) {
                                Text("Enable", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isScanningFaces && peopleClusters.isEmpty()) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Scanning faces locally…", style = MaterialTheme.typography.labelMedium)
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (selectedClusterId == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { selectedClusterId = null }
                        ) {
                            Text(
                                text = "All (${deviceItems.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedClusterId == null) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        peopleClusters.forEach { cluster ->
                            val selected = selectedClusterId == cluster.id
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        selectedClusterId = if (selected) null else cluster.id
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (cluster.previewThumbnail != null) {
                                        Image(
                                            bitmap = cluster.previewThumbnail.asImageBitmap(),
                                            contentDescription = cluster.label,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = cluster.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        TextButton(onClick = { viewModel.setPeopleAlbumsEnabled(false) }) {
                            Text("Turn off", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (visibleDeviceItems.isEmpty() && (mode != "STARRED" || state.starredCloudFiles.isEmpty())) {
                NexaEmptyState(
                    icon = emptyIcon,
                    title = "Nothing in $title",
                    subtitle = if (mode == "STARRED") "Tap the Star icon on any cloud or device file to pin it here." else "No media found on this device yet."
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(if (state.viewMode == ViewMode.COMPACT) 8.dp else 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (mode == "STARRED" && state.starredCloudFiles.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = "Starred in Cloud",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        items(state.starredCloudFiles, key = { "cf_${it.uuid}" }) { file ->
                            val openCloud: () -> Unit = {
                                val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                                val isApk = ApkInstallerHelper.isApkFile(file.displayName, file.mimeType)
                                if (cached != null) {
                                    if (isApk) {
                                        ApkInstallerHelper.installApkWithFeedback(context, cached)
                                    } else if (file.category == FileCategory.IMAGES) {
                                        onOpenImageViewer(cached.absolutePath, file.displayName, file.uuid)
                                    } else {
                                        onOpenInAppFileViewer(cached.absolutePath, file.displayName, file.mimeType, file.uuid)
                                    }
                                } else if (file.category == FileCategory.IMAGES || isApk) {
                                    downloadPromptFile = file
                                } else {
                                    previewFile = file
                                }
                            }
                            val shareCloud: () -> Unit = {
                                val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                                if (cached != null) {
                                    shareLocalFile(context, cached, file.mimeType)
                                } else {
                                    downloadPromptFile = file
                                }
                            }
                            when (state.viewMode) {
                                ViewMode.GRID -> CloudFileGridCard(
                                    file = file,
                                    isSelected = false,
                                    selectionMode = false,
                                    onClick = openCloud,
                                    onPreview = openCloud,
                                    onDetails = { previewFile = file },
                                    onRename = {},
                                    onMove = {},
                                    onDownload = { viewModel.downloadCloudFile(file) },
                                    onShare = shareCloud,
                                    onToggleFavorite = { viewModel.toggleCloudFavorite(file) },
                                    onToggleHidden = {},
                                    onDelete = {}
                                )
                                ViewMode.COMPACT -> CloudFileCompactRow(
                                    file = file,
                                    onClick = openCloud,
                                    onToggleFavorite = { viewModel.toggleCloudFavorite(file) },
                                    onPreview = openCloud,
                                    onDetails = { previewFile = file },
                                    onDownload = { viewModel.downloadCloudFile(file) },
                                    onShare = shareCloud
                                )
                                ViewMode.DETAILS -> CloudFileDetailsRow(
                                    file = file,
                                    onClick = openCloud,
                                    onPreview = openCloud,
                                    onDetails = { previewFile = file },
                                    onRename = {},
                                    onMove = {},
                                    onDownload = { viewModel.downloadCloudFile(file) },
                                    onShare = shareCloud,
                                    onToggleFavorite = { viewModel.toggleCloudFavorite(file) },
                                    onToggleHidden = {},
                                    onDelete = {}
                                )
                                ViewMode.LIST -> CloudFileListRow(
                                    file = file,
                                    onClick = openCloud,
                                    onPreview = openCloud,
                                    onDetails = { previewFile = file },
                                    onRename = {},
                                    onMove = {},
                                    onDownload = { viewModel.downloadCloudFile(file) },
                                    onShare = shareCloud,
                                    onToggleFavorite = { viewModel.toggleCloudFavorite(file) },
                                    onToggleHidden = {},
                                    onDelete = {}
                                )
                            }
                        }
                    }

                    if (visibleDeviceItems.isNotEmpty()) {
                        if (mode == "STARRED") {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Starred on Device",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                        items(visibleDeviceItems, key = { "df_${it.path}" }) { item ->
                            DeviceFileCardOrRow(
                                item = item,
                                viewMode = state.viewMode,
                                showFileExtensions = state.showFileExtensions,
                                isFavorite = item.path in state.favoritePaths,
                                useRecycleBin = state.useRecycleBin,
                                onClick = {
                                    if (mode == "MUSIC" && musicTracks.isNotEmpty()) {
                                        val idx = visibleDeviceItems.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                                        musicController.playQueue(musicTracks, startIndex = idx)
                                    }
                                    viewModel.resolveLocalPathForViewing(item) { playablePath ->
                                        if (ApkInstallerHelper.isApkFile(item.name, item.mimeType)) {
                                            viewModel.installDeviceApk(File(playablePath))
                                        } else if (item.category == FileCategory.IMAGES) {
                                            onOpenImageViewer(playablePath, item.name, "")
                                        } else {
                                            onOpenInAppFileViewer(playablePath, item.name, item.mimeType, "")
                                        }
                                    }
                                },
                                onToggleFavorite = { viewModel.toggleDeviceFavorite(item.path) },
                                onUploadToCloud = { viewModel.uploadDeviceFileToCloud(item) },
                                onSaveToNexaCloud = { viewModel.saveDeviceFileToNexaCloud(item) },
                                onCompress = { viewModel.compressDeviceFile(item) },
                                onRename = {},
                                onShare = { shareDeviceFile(context, item) },
                                onDelete = {
                                    if (state.confirmBeforeDeleting) {
                                        deleteTarget = item
                                    } else {
                                        viewModel.deleteDeviceFile(item)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            if (mode == "MUSIC" && musicState.hasActiveTrack) {
                NexaGlassCard(
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (musicState.currentMediaId.isNotBlank()) {
                                onOpenInAppFileViewer(musicState.currentMediaId, musicState.currentTitle, "audio/*", "")
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = musicState.currentTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (musicState.queueSize > 1) {
                                    "Track ${musicState.currentIndex + 1} of ${musicState.queueSize}"
                                } else {
                                    musicState.currentArtist
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { musicController.skipPrevious() }) {
                            Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous")
                        }
                        IconButton(onClick = { musicController.togglePlayPause() }) {
                            Icon(
                                imageVector = if (musicState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = if (musicState.isPlaying) "Pause" else "Play"
                            )
                        }
                        IconButton(onClick = { musicController.skipNext() }) {
                            Icon(Icons.Outlined.SkipNext, contentDescription = "Next")
                        }
                        IconButton(onClick = { musicController.stopPlayback() }) {
                            Icon(Icons.Outlined.Stop, contentDescription = "Stop")
                        }
                    }
                }
            }
        }
    }

    downloadPromptFile?.let { file ->
        DownloadToViewDialog(
            file = file,
            onDismiss = { downloadPromptFile = null },
            onDownload = { viewModel.downloadCloudFile(file) }
        )
    }

    previewFile?.let { file ->
        val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
        FilePreviewDialog(
            file = file,
            onDismiss = { previewFile = null },
            onDownload = { viewModel.downloadCloudFile(file) },
            onOpenInAppViewer = if (cached != null) {
                {
                    if (file.category == FileCategory.IMAGES) {
                        onOpenImageViewer(cached.absolutePath, file.displayName, file.uuid)
                    } else {
                        onOpenInAppFileViewer(cached.absolutePath, file.displayName, file.mimeType, file.uuid)
                    }
                }
            } else null
        )
    }

    deleteTarget?.let { item ->
        ConfirmDeleteDialog(
            title = if (state.useRecycleBin) "Move to Recycle Bin?" else "Delete file permanently?",
            message = "Remove \"${item.name}\"?",
            confirmLabel = if (state.useRecycleBin) "Move to Bin" else "Delete",
            onDismiss = { deleteTarget = null },
            onConfirm = { viewModel.deleteDeviceFile(item) }
        )
    }
}
