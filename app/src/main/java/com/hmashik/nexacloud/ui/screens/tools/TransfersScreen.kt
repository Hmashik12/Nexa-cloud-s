package com.hmashik.nexacloud.ui.screens.tools

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SignalWifiBad
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.DownloadTask
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadTask
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.i18n.AppStrings
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.theme.NexaObsidian
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.NexaWarning
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File

@Composable
fun TransfersScreen(
    initialTab: Int = 0,
    onBack: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit = { _, _, _ -> },
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: ToolsHubViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var statusFilter by remember { mutableStateOf("ALL") } // "ALL", "ACTIVE", "HISTORY"
    val uploads by viewModel.uploadTasks.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadTasks.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val activeUploadCount = remember(uploads) {
        uploads.count {
            it.status == TransferStatus.RUNNING ||
                it.status == TransferStatus.QUEUED ||
                it.status == TransferStatus.WAITING_FOR_NETWORK
        }
    }
    val activeDownloadCount = remember(downloads) {
        downloads.count {
            it.status == TransferStatus.RUNNING ||
                it.status == TransferStatus.QUEUED ||
                it.status == TransferStatus.WAITING_FOR_NETWORK
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Clean rounded header matching app aesthetics
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onBack() }
                        .testTag("transfers_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = strings.backLabel)
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.transfers,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$activeUploadCount ${strings.uploadingLabel.lowercase()} • $activeDownloadCount ${strings.downloadingLabel.lowercase()} • ${prefs.maxConcurrentUploads}/${prefs.maxConcurrentDownloads} parallel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = {
                        if (selectedTab == 0) viewModel.clearAllUploads()
                        else viewModel.clearAllDownloads()
                    },
                    modifier = Modifier.testTag("transfers_clear_all_btn")
                ) {
                    Text("Clear All", fontWeight = FontWeight.Bold)
                }
            }

            // Segmented Upload / Download Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    0 to "${strings.uploadingLabel} (${uploads.size})",
                    1 to "${strings.downloadingLabel} (${downloads.size})"
                ).forEach { (idx, label) ->
                    val selected = selectedTab == idx
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .clickable { selectedTab = idx }
                            .testTag("transfers_tab_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val hasFinished = if (selectedTab == 0) {
                uploads.any {
                    it.status == TransferStatus.COMPLETED ||
                        it.status == TransferStatus.FAILED ||
                        it.status == TransferStatus.CANCELLED
                }
            } else {
                downloads.any {
                    it.status == TransferStatus.COMPLETED ||
                        it.status == TransferStatus.FAILED ||
                        it.status == TransferStatus.CANCELLED
                }
            }

            // Smart Queue Status Filter + Wi-Fi Only chip + Clear Done
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("ALL" to "All", "ACTIVE" to "Active", "HISTORY" to "History").forEach { (key, label) ->
                    val chipSelected = statusFilter == key
                    FilterChip(
                        selected = chipSelected,
                        onClick = { statusFilter = key },
                        label = { Text(label, fontWeight = if (chipSelected) FontWeight.Bold else FontWeight.Medium) },
                        modifier = Modifier.testTag("transfer_filter_${key.lowercase()}")
                    )
                }
                FilterChip(
                    selected = prefs.wifiOnlyUploads,
                    onClick = { viewModel.setWifiOnlyUploads(!prefs.wifiOnlyUploads) },
                    leadingIcon = { Icon(Icons.Outlined.Wifi, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Wi-Fi Only", fontWeight = if (prefs.wifiOnlyUploads) FontWeight.Bold else FontWeight.Medium) },
                    modifier = Modifier.testTag("transfer_wifi_only_chip")
                )
                if (hasFinished) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            if (selectedTab == 0) viewModel.clearFinishedUploads()
                            else viewModel.clearFinishedDownloads()
                        },
                        label = { Text(strings.clearDone, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("transfer_clear_done_chip")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (selectedTab == 0) {
                val runningUploads = uploads.filter { it.status == TransferStatus.RUNNING }
                val queuedUploads = uploads.filter { it.status == TransferStatus.QUEUED }
                val waitingNetworkUploads = uploads.filter { it.status == TransferStatus.WAITING_FOR_NETWORK }
                val totalRunningSpeed = runningUploads.sumOf { it.bytesPerSecond }
                val totalRemainingBytes = runningUploads.sumOf { (it.totalBytes - it.uploadedBytes).coerceAtLeast(0L) }

                if (runningUploads.isNotEmpty() || queuedUploads.isNotEmpty() || waitingNetworkUploads.isNotEmpty()) {
                    ActiveTransfersLiveSummaryBanner(
                        runningCount = runningUploads.size,
                        queuedCount = queuedUploads.size,
                        waitingNetworkCount = waitingNetworkUploads.size,
                        maxSlots = prefs.maxConcurrentUploads,
                        totalSpeedBytesPerSec = totalRunningSpeed,
                        totalRemainingBytes = totalRemainingBytes,
                        isUpload = true
                    )
                }

                val hasActiveAll = uploads.any {
                    it.status == TransferStatus.RUNNING ||
                        it.status == TransferStatus.QUEUED ||
                        it.status == TransferStatus.WAITING_FOR_NETWORK
                }
                val hasPausedAll = uploads.any { it.status == TransferStatus.PAUSED }
                val hasActiveImages = uploads.any {
                    CloudFile.categorizeMimeAndName(it.mimeType, it.fileName) == FileCategory.IMAGES &&
                        (it.status == TransferStatus.RUNNING ||
                            it.status == TransferStatus.QUEUED ||
                            it.status == TransferStatus.WAITING_FOR_NETWORK)
                }
                val hasPausedImages = uploads.any {
                    CloudFile.categorizeMimeAndName(it.mimeType, it.fileName) == FileCategory.IMAGES &&
                        it.status == TransferStatus.PAUSED
                }
                val hasActiveVideos = uploads.any {
                    CloudFile.categorizeMimeAndName(it.mimeType, it.fileName) == FileCategory.VIDEOS &&
                        (it.status == TransferStatus.RUNNING ||
                            it.status == TransferStatus.QUEUED ||
                            it.status == TransferStatus.WAITING_FOR_NETWORK)
                }
                val hasPausedVideos = uploads.any {
                    CloudFile.categorizeMimeAndName(it.mimeType, it.fileName) == FileCategory.VIDEOS &&
                        it.status == TransferStatus.PAUSED
                }

                if (uploads.isNotEmpty()) {
                    TransferCategoryControlBar(
                        allPauseVisible = hasActiveAll || !hasPausedAll,
                        allEnabled = hasActiveAll || hasPausedAll,
                        imagesPauseVisible = hasActiveImages || !hasPausedImages,
                        imagesEnabled = hasActiveImages || hasPausedImages,
                        videosPauseVisible = hasActiveVideos || !hasPausedVideos,
                        videosEnabled = hasActiveVideos || hasPausedVideos,
                        onToggleAll = {
                            if (hasActiveAll) viewModel.pauseUploadsByCategory(null)
                            else viewModel.resumeUploadsByCategory(null)
                        },
                        onToggleImages = {
                            if (hasActiveImages) viewModel.pauseUploadsByCategory(FileCategory.IMAGES)
                            else viewModel.resumeUploadsByCategory(FileCategory.IMAGES)
                        },
                        onToggleVideos = {
                            if (hasActiveVideos) viewModel.pauseUploadsByCategory(FileCategory.VIDEOS)
                            else viewModel.resumeUploadsByCategory(FileCategory.VIDEOS)
                        }
                    )
                }

                if (uploads.isEmpty()) {
                    NexaEmptyState(
                        icon = Icons.Outlined.CloudUpload,
                        title = "No Upload Tasks",
                        subtitle = "Queued, paused, and completed Telegram Cloud uploads appear here."
                    )
                } else {
                    val activeOrPaused = remember(uploads) {
                        uploads.filter {
                            it.status == TransferStatus.RUNNING ||
                                it.status == TransferStatus.QUEUED ||
                                it.status == TransferStatus.WAITING_FOR_NETWORK ||
                                it.status == TransferStatus.PAUSED
                        }.sortedWith(
                            compareBy<UploadTask> { task ->
                                when (task.status) {
                                    TransferStatus.RUNNING -> 0
                                    TransferStatus.QUEUED -> 1
                                    TransferStatus.WAITING_FOR_NETWORK -> 2
                                    TransferStatus.PAUSED -> 3
                                    else -> 4
                                }
                            }.thenByDescending { it.updatedAt.takeIf { t -> t > 0 } ?: it.createdAt }
                        )
                    }
                    val finished = remember(uploads) {
                        uploads.filter {
                            it.status == TransferStatus.COMPLETED ||
                                it.status == TransferStatus.FAILED ||
                                it.status == TransferStatus.CANCELLED
                        }.sortedByDescending { it.updatedAt.takeIf { t -> t > 0 } ?: it.createdAt }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (activeOrPaused.isNotEmpty() && statusFilter != "HISTORY") {
                            item(key = "up_active_header") {
                                TransferSectionTitle("Uploading & Paused (${activeOrPaused.size})")
                            }
                            items(activeOrPaused, key = { it.id }) { task ->
                                UploadTaskCard(
                                    task = task,
                                    strings = strings,
                                    onPause = { viewModel.pauseUpload(task.id) },
                                    onResume = { viewModel.resumeUpload(task.id) },
                                    onRetry = { viewModel.retryUpload(task.id) },
                                    onCancel = { viewModel.cancelUpload(task.id) }
                                )
                            }
                        }
                        if (finished.isNotEmpty() && statusFilter != "ACTIVE") {
                            item(key = "up_done_header") {
                                TransferSectionTitle("Uploaded & History (${finished.size})")
                            }
                            items(finished, key = { it.id }) { task ->
                                UploadTaskCard(
                                    task = task,
                                    strings = strings,
                                    onPause = { viewModel.pauseUpload(task.id) },
                                    onResume = { viewModel.resumeUpload(task.id) },
                                    onRetry = { viewModel.retryUpload(task.id) },
                                    onCancel = { viewModel.cancelUpload(task.id) }
                                )
                            }
                        }
                    }
                }
            } else {
                val runningDownloads = downloads.filter { it.status == TransferStatus.RUNNING }
                val queuedDownloads = downloads.filter { it.status == TransferStatus.QUEUED }
                val waitingNetworkDownloads = downloads.filter { it.status == TransferStatus.WAITING_FOR_NETWORK }
                val totalRunningSpeed = runningDownloads.sumOf { it.bytesPerSecond }
                val totalRemainingBytes = runningDownloads.sumOf { (it.totalBytes - it.downloadedBytes).coerceAtLeast(0L) }

                if (runningDownloads.isNotEmpty() || queuedDownloads.isNotEmpty() || waitingNetworkDownloads.isNotEmpty()) {
                    ActiveTransfersLiveSummaryBanner(
                        runningCount = runningDownloads.size,
                        queuedCount = queuedDownloads.size,
                        waitingNetworkCount = waitingNetworkDownloads.size,
                        maxSlots = prefs.maxConcurrentDownloads,
                        totalSpeedBytesPerSec = totalRunningSpeed,
                        totalRemainingBytes = totalRemainingBytes,
                        isUpload = false
                    )
                }

                val hasActiveAll = downloads.any {
                    it.status == TransferStatus.RUNNING ||
                        it.status == TransferStatus.QUEUED ||
                        it.status == TransferStatus.WAITING_FOR_NETWORK
                }
                val hasPausedAll = downloads.any { it.status == TransferStatus.PAUSED }
                val hasActiveImages = downloads.any {
                    CloudFile.categorizeMimeAndName(it.mimeType, it.fileName) == FileCategory.IMAGES &&
                        (it.status == TransferStatus.RUNNING ||
                            it.status == TransferStatus.QUEUED ||
                            it.status == TransferStatus.WAITING_FOR_NETWORK)
                }
                val hasPausedImages = downloads.any {
                    CloudFile.categorizeMimeAndName(it.mimeType, it.fileName) == FileCategory.IMAGES &&
                        it.status == TransferStatus.PAUSED
                }
                val hasActiveVideos = downloads.any {
                    CloudFile.categorizeMimeAndName(it.mimeType, it.fileName) == FileCategory.VIDEOS &&
                        (it.status == TransferStatus.RUNNING ||
                            it.status == TransferStatus.QUEUED ||
                            it.status == TransferStatus.WAITING_FOR_NETWORK)
                }
                val hasPausedVideos = downloads.any {
                    CloudFile.categorizeMimeAndName(it.mimeType, it.fileName) == FileCategory.VIDEOS &&
                        it.status == TransferStatus.PAUSED
                }

                if (downloads.isNotEmpty()) {
                    TransferCategoryControlBar(
                        allPauseVisible = hasActiveAll || !hasPausedAll,
                        allEnabled = hasActiveAll || hasPausedAll,
                        imagesPauseVisible = hasActiveImages || !hasPausedImages,
                        imagesEnabled = hasActiveImages || hasPausedImages,
                        videosPauseVisible = hasActiveVideos || !hasPausedVideos,
                        videosEnabled = hasActiveVideos || hasPausedVideos,
                        onToggleAll = {
                            if (hasActiveAll) viewModel.pauseDownloadsByCategory(null)
                            else viewModel.resumeDownloadsByCategory(null)
                        },
                        onToggleImages = {
                            if (hasActiveImages) viewModel.pauseDownloadsByCategory(FileCategory.IMAGES)
                            else viewModel.resumeDownloadsByCategory(FileCategory.IMAGES)
                        },
                        onToggleVideos = {
                            if (hasActiveVideos) viewModel.pauseDownloadsByCategory(FileCategory.VIDEOS)
                            else viewModel.resumeDownloadsByCategory(FileCategory.VIDEOS)
                        }
                    )
                }

                if (downloads.isEmpty()) {
                    NexaEmptyState(
                        icon = Icons.Outlined.CloudDownload,
                        title = "No Downloads Yet",
                        subtitle = "Files downloaded from Telegram Cloud appear here with pause, resume, and in-app open controls."
                    )
                } else {
                    val activeOrPaused = remember(downloads) {
                        downloads.filter {
                            it.status == TransferStatus.RUNNING ||
                                it.status == TransferStatus.QUEUED ||
                                it.status == TransferStatus.WAITING_FOR_NETWORK ||
                                it.status == TransferStatus.PAUSED
                        }.sortedWith(
                            compareBy<DownloadTask> { task ->
                                when (task.status) {
                                    TransferStatus.RUNNING -> 0
                                    TransferStatus.QUEUED -> 1
                                    TransferStatus.WAITING_FOR_NETWORK -> 2
                                    TransferStatus.PAUSED -> 3
                                    else -> 4
                                }
                            }.thenByDescending { it.updatedAt.takeIf { t -> t > 0 } ?: it.createdAt }
                        )
                    }
                    val finished = remember(downloads) {
                        downloads.filter {
                            it.status == TransferStatus.COMPLETED ||
                                it.status == TransferStatus.FAILED ||
                                it.status == TransferStatus.CANCELLED
                        }.sortedByDescending { it.updatedAt.takeIf { t -> t > 0 } ?: it.createdAt }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (activeOrPaused.isNotEmpty() && statusFilter != "HISTORY") {
                            item(key = "dl_active_header") {
                                TransferSectionTitle("Downloading & Paused (${activeOrPaused.size})")
                            }
                            items(activeOrPaused, key = { it.id }) { task ->
                                DownloadTaskCard(
                                    task = task,
                                    strings = strings,
                                    onPause = { viewModel.pauseDownload(task.id) },
                                    onResume = { viewModel.resumeDownload(task.id) },
                                    onRetry = { viewModel.retryDownload(task.id) },
                                    onCancel = { viewModel.cancelDownload(task.id) },
                                    onOpenInApp = {},
                                    onShare = {}
                                )
                            }
                        }
                        if (finished.isNotEmpty() && statusFilter != "ACTIVE") {
                            item(key = "dl_done_header") {
                                TransferSectionTitle("Downloaded & History (${finished.size})")
                            }
                            items(finished, key = { it.id }) { task ->
                                val localFile = task.savedLocalPath?.let { File(it) }?.takeIf { it.exists() }
                                DownloadTaskCard(
                                    task = task,
                                    strings = strings,
                                    onPause = { viewModel.pauseDownload(task.id) },
                                    onResume = { viewModel.resumeDownload(task.id) },
                                    onRetry = { viewModel.retryDownload(task.id) },
                                    onCancel = { viewModel.cancelDownload(task.id) },
                                    onOpenInApp = {
                                        if (localFile != null) {
                                            val cat = CloudFile.categorizeMimeAndName(task.mimeType, task.fileName)
                                            if (cat == FileCategory.IMAGES) {
                                                onOpenImageViewer(localFile.absolutePath, task.fileName, task.fileUuid)
                                            } else {
                                                onOpenInAppFileViewer(
                                                    localFile.absolutePath,
                                                    task.fileName,
                                                    task.mimeType,
                                                    task.fileUuid
                                                )
                                            }
                                        }
                                    },
                                    onShare = {
                                        if (localFile != null) {
                                            shareLocalFile(context, localFile, task.mimeType)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun TransferCategoryControlBar(
    allPauseVisible: Boolean,
    allEnabled: Boolean,
    imagesPauseVisible: Boolean,
    imagesEnabled: Boolean,
    videosPauseVisible: Boolean,
    videosEnabled: Boolean,
    onToggleAll: () -> Unit,
    onToggleImages: () -> Unit,
    onToggleVideos: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CategoryControlChip(
            icon = if (allPauseVisible) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
            label = if (allPauseVisible) "Pause All" else "Resume All",
            enabled = allEnabled,
            accent = if (allPauseVisible) MaterialTheme.colorScheme.primary else NexaSuccess,
            onClick = onToggleAll,
            testTag = "transfer_toggle_all_btn"
        )
        CategoryControlChip(
            icon = Icons.Outlined.Image,
            label = if (imagesPauseVisible) "Pause Images" else "Resume Images",
            enabled = imagesEnabled,
            accent = if (imagesPauseVisible) MaterialTheme.colorScheme.secondary else NexaSuccess,
            onClick = onToggleImages,
            testTag = "transfer_toggle_images_btn"
        )
        CategoryControlChip(
            icon = Icons.Outlined.Videocam,
            label = if (videosPauseVisible) "Pause Videos" else "Resume Videos",
            enabled = videosEnabled,
            accent = if (videosPauseVisible) MaterialTheme.colorScheme.tertiary else NexaSuccess,
            onClick = onToggleVideos,
            testTag = "transfer_toggle_videos_btn"
        )
    }
}

@Composable
private fun CategoryControlChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (enabled) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (enabled) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(enabled = enabled) { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
private fun ActiveTransfersLiveSummaryBanner(
    runningCount: Int,
    queuedCount: Int,
    waitingNetworkCount: Int,
    maxSlots: Int,
    totalSpeedBytesPerSec: Long,
    totalRemainingBytes: Long,
    isUpload: Boolean
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp)
            .testTag("transfer_live_summary_banner")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isUpload) Icons.Outlined.CloudUpload else Icons.Outlined.CloudDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (runningCount > 0) {
                                if (isUpload) "Uploading to Telegram Cloud" else "Downloading Offline"
                            } else if (waitingNetworkCount > 0) {
                                "Waiting for Network Connection"
                            } else {
                                "Transfers Queued"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$runningCount of $maxSlots concurrent slots • $queuedCount queued",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = if (runningCount > 0) NexaSuccess.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Speed,
                            contentDescription = null,
                            tint = if (runningCount > 0) NexaSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = FileUtils.formatSpeed(totalSpeedBytesPerSec),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (runningCount > 0) NexaSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (runningCount > 0 && totalRemainingBytes > 0L && totalSpeedBytesPerSec > 0L) {
                val totalEta = totalRemainingBytes / totalSpeedBytesPerSec
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Remaining: ${FileUtils.formatBytes(totalRemainingBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Estimated ETA: ${FileUtils.formatEta(totalEta)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun UploadTaskCard(
    task: UploadTask,
    strings: AppStrings,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    val isRunning = task.status == TransferStatus.RUNNING
    val isQueued = task.status == TransferStatus.QUEUED
    val isWaitingNetwork = task.status == TransferStatus.WAITING_FOR_NETWORK
    val isPaused = task.status == TransferStatus.PAUSED
    val isCompleted = task.status == TransferStatus.COMPLETED
    val isFailed = task.status == TransferStatus.FAILED

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isRunning) 1.5.dp else 1.dp,
            color = when {
                isRunning -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                isPaused || isWaitingNetwork -> NexaWarning.copy(alpha = 0.4f)
                isCompleted -> NexaSuccess.copy(alpha = 0.35f)
                isFailed -> NexaError.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
            }
        ),
        shadowElevation = if (isRunning) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upload_task_${task.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileTypeBadge(mimeType = task.mimeType, fileName = task.fileName)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${FileUtils.formatBytes(task.uploadedBytes)} / ${FileUtils.formatBytes(task.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                when {
                    isRunning || isQueued || isWaitingNetwork -> {
                        IconButton(onClick = onPause, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Pause, contentDescription = "Pause", tint = NexaWarning, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Cancel, contentDescription = "Cancel", tint = NexaError, modifier = Modifier.size(20.dp))
                        }
                    }
                    isPaused -> {
                        IconButton(onClick = onResume, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = "Resume", tint = NexaSuccess, modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Cancel, contentDescription = "Cancel", tint = NexaError, modifier = Modifier.size(20.dp))
                        }
                    }
                    isFailed || task.status == TransferStatus.CANCELLED -> {
                        IconButton(onClick = onRetry, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Retry", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                    isCompleted -> {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = "Completed", tint = NexaSuccess, modifier = Modifier.size(24.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = { task.progress },
                    color = when {
                        isCompleted -> NexaSuccess
                        isFailed -> NexaError
                        isPaused || isWaitingNetwork -> NexaWarning
                        else -> MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${(task.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isCompleted -> NexaSuccess
                        isFailed -> NexaError
                        isPaused || isWaitingNetwork -> NexaWarning
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isRunning -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = FileUtils.formatSpeed(task.bytesPerSecond),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "ETA ${FileUtils.formatEta(task.etaSeconds)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Text(
                            text = strings.uploadingLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    isQueued -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.HourglassEmpty, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Queued • Waiting for transfer slot",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    isWaitingNetwork -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.SignalWifiBad, contentDescription = null, tint = NexaWarning, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Waiting for network • Will auto-resume",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaWarning,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    isPaused -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Pause, contentDescription = null, tint = NexaWarning, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Paused • Tap play to continue",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaWarning,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    isCompleted -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = NexaSuccess, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Uploaded to Telegram Cloud",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaSuccess,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    isFailed -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = NexaError, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = task.errorMessage ?: strings.failedStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaError,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = strings.cancelledStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTask,
    strings: AppStrings,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onOpenInApp: () -> Unit,
    onShare: () -> Unit
) {
    val isRunning = task.status == TransferStatus.RUNNING
    val isQueued = task.status == TransferStatus.QUEUED
    val isWaitingNetwork = task.status == TransferStatus.WAITING_FOR_NETWORK
    val isPaused = task.status == TransferStatus.PAUSED
    val isCompleted = task.status == TransferStatus.COMPLETED
    val isFailed = task.status == TransferStatus.FAILED
    val localFile = remember(task.savedLocalPath) {
        task.savedLocalPath?.let { File(it) }?.takeIf { it.exists() }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isRunning) 1.5.dp else 1.dp,
            color = when {
                isRunning -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                isPaused || isWaitingNetwork -> NexaWarning.copy(alpha = 0.4f)
                isCompleted -> NexaSuccess.copy(alpha = 0.35f)
                isFailed -> NexaError.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
            }
        ),
        shadowElevation = if (isRunning) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = isCompleted && localFile != null) { onOpenInApp() }
            .testTag("download_task_${task.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileTypeBadge(mimeType = task.mimeType, fileName = task.fileName)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${FileUtils.formatBytes(task.downloadedBytes)} / ${FileUtils.formatBytes(task.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                when {
                    isRunning || isQueued || isWaitingNetwork -> {
                        IconButton(onClick = onPause, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Pause, contentDescription = "Pause", tint = NexaWarning, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Cancel, contentDescription = "Cancel", tint = NexaError, modifier = Modifier.size(20.dp))
                        }
                    }
                    isPaused -> {
                        IconButton(onClick = onResume, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = "Resume", tint = NexaSuccess, modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Cancel, contentDescription = "Cancel", tint = NexaError, modifier = Modifier.size(20.dp))
                        }
                    }
                    isFailed || task.status == TransferStatus.CANCELLED -> {
                        IconButton(onClick = onRetry, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Retry", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                    isCompleted && localFile != null -> {
                        IconButton(onClick = onOpenInApp, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = "Open in NexaCloud", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                    }
                    isCompleted -> {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = "Completed", tint = NexaSuccess, modifier = Modifier.size(24.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = { task.progress },
                    color = when {
                        isCompleted -> NexaSuccess
                        isFailed -> NexaError
                        isPaused || isWaitingNetwork -> NexaWarning
                        else -> MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${(task.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isCompleted -> NexaSuccess
                        isFailed -> NexaError
                        isPaused || isWaitingNetwork -> NexaWarning
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isRunning -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = FileUtils.formatSpeed(task.bytesPerSecond),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "ETA ${FileUtils.formatEta(task.etaSeconds)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Text(
                            text = strings.downloadingLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    isQueued -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.HourglassEmpty, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Queued • Waiting for transfer slot",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    isWaitingNetwork -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.SignalWifiBad, contentDescription = null, tint = NexaWarning, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Waiting for network • Will auto-resume",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaWarning,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    isPaused -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Pause, contentDescription = null, tint = NexaWarning, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Paused • Tap play to continue",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaWarning,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    isCompleted -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = NexaSuccess, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Downloaded to device storage",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaSuccess,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    isFailed -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = NexaError, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = task.errorMessage ?: strings.failedStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaError,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = strings.cancelledStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

