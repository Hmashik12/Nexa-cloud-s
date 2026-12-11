package com.hmashik.nexacloud.ui.screens.tools

import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.outlined.Description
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
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.DownloadTask
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadStage
import com.hmashik.nexacloud.domain.model.UploadTask
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.TransferSpeedChartCard
import com.hmashik.nexacloud.ui.i18n.AppStrings
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.theme.NexaObsidian
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.NexaWarning
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File
import java.util.Date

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
    var showConcurrencyDialog by remember { mutableStateOf(false) }
    var showExportLogsDialog by remember { mutableStateOf(false) }
    val uploads by viewModel.uploadTasks.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadTasks.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val throughputHistory by viewModel.throughputHistory.collectAsStateWithLifecycle()

    val exportDiagnosticsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.exportDiagnosticLogsToUri(uri)
        }
    }

    val activeUploadCount = remember(uploads) { TransferRepository.countActiveUploads(uploads) }
    val activeDownloadCount = remember(downloads) { TransferRepository.countActiveDownloads(downloads) }
    val failedUploadCount = remember(uploads) { uploads.count { it.status == TransferStatus.FAILED } }
    val failedDownloadCount = remember(downloads) { downloads.count { it.status == TransferStatus.FAILED } }
    val liveUploadSpeedBps = remember(uploads) {
        uploads.filter { it.status == TransferStatus.RUNNING }.sumOf { it.bytesPerSecond }
    }
    val liveDownloadSpeedBps = remember(downloads) {
        downloads.filter { it.status == TransferStatus.RUNNING }.sumOf { it.bytesPerSecond }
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
                    val totalFailedCount = failedUploadCount + failedDownloadCount
                    val summaryText = buildString {
                        append("$activeUploadCount ${strings.uploadingLabel.lowercase()}")
                        append(" • ")
                        append("$activeDownloadCount ${strings.downloadingLabel.lowercase()}")
                        if (totalFailedCount > 0) {
                            append(" • $totalFailedCount ${strings.failedStatus.lowercase()}")
                        }
                        append(" • ${prefs.maxConcurrentUploads}/${prefs.maxConcurrentDownloads} parallel")
                    }
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (totalFailedCount > 0 && activeUploadCount == 0 && activeDownloadCount == 0) {
                            NexaError
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("transfers_summary_subtitle")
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
                val uploadTabLabel = if (activeUploadCount > 0) {
                    "${strings.uploadingLabel} ($activeUploadCount/${uploads.size})"
                } else {
                    "Uploads (${uploads.size})"
                }
                val downloadTabLabel = if (activeDownloadCount > 0) {
                    "${strings.downloadingLabel} ($activeDownloadCount/${downloads.size})"
                } else {
                    "Downloads (${downloads.size})"
                }
                listOf(
                    0 to uploadTabLabel,
                    1 to downloadTabLabel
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
                FilterChip(
                    selected = false,
                    onClick = { showConcurrencyDialog = true },
                    leadingIcon = { Icon(Icons.Outlined.Speed, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = {
                        val currentLimit = if (selectedTab == 0) prefs.maxConcurrentUploads else prefs.maxConcurrentDownloads
                        Text("Limit: $currentLimit/30", fontWeight = FontWeight.Bold)
                    },
                    modifier = Modifier.testTag("transfer_concurrency_chip")
                )
                FilterChip(
                    selected = false,
                    onClick = { showExportLogsDialog = true },
                    leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Export Logs", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("transfers_export_logs_btn")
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
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TransferSpeedChartCard(
                            samples = throughputHistory,
                            currentUploadBps = liveUploadSpeedBps,
                            currentDownloadBps = liveDownloadSpeedBps
                        )
                        NexaEmptyState(
                            icon = Icons.Outlined.CloudUpload,
                            title = "No Upload Tasks",
                            subtitle = "Queued, paused, and completed Telegram Cloud uploads appear here."
                        )
                    }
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
                            }.thenBy { task ->
                                // Keep running transfers in stable order so progress updates don't reorder cards
                                if (task.status == TransferStatus.RUNNING) task.createdAt
                                else -(task.updatedAt.takeIf { t -> t > 0 } ?: task.createdAt)
                            }.thenBy { it.createdAt }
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
                        item(key = "up_live_speed_chart") {
                            TransferSpeedChartCard(
                                samples = throughputHistory,
                                currentUploadBps = liveUploadSpeedBps,
                                currentDownloadBps = liveDownloadSpeedBps
                            )
                        }
                        if (activeOrPaused.isNotEmpty() && statusFilter != "HISTORY") {
                            item(key = "up_active_header") {
                                TransferSectionTitle("Active & Paused (${activeOrPaused.size})")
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
                                val doneHeader = if (failedUploadCount > 0) {
                                    "History (${finished.size} • $failedUploadCount failed)"
                                } else {
                                    "Completed & History (${finished.size})"
                                }
                                TransferSectionTitle(doneHeader)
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
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TransferSpeedChartCard(
                            samples = throughputHistory,
                            currentUploadBps = liveUploadSpeedBps,
                            currentDownloadBps = liveDownloadSpeedBps
                        )
                        NexaEmptyState(
                            icon = Icons.Outlined.CloudDownload,
                            title = "No Downloads Yet",
                            subtitle = "Files downloaded from Telegram Cloud appear here with pause, resume, and in-app open controls."
                        )
                    }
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
                            }.thenBy { task ->
                                if (task.status == TransferStatus.RUNNING) task.createdAt
                                else -(task.updatedAt.takeIf { t -> t > 0 } ?: task.createdAt)
                            }.thenBy { it.createdAt }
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
                        item(key = "dl_live_speed_chart") {
                            TransferSpeedChartCard(
                                samples = throughputHistory,
                                currentUploadBps = liveUploadSpeedBps,
                                currentDownloadBps = liveDownloadSpeedBps
                            )
                        }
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

    if (showConcurrencyDialog) {
        TransferConcurrencyLimitDialog(
            initialUploads = prefs.maxConcurrentUploads,
            initialDownloads = prefs.maxConcurrentDownloads,
            onDismiss = { showConcurrencyDialog = false },
            onApply = { upLimit, dlLimit ->
                viewModel.setMaxConcurrentUploads(upLimit)
                viewModel.setMaxConcurrentDownloads(dlLimit)
                showConcurrencyDialog = false
            }
        )
    }

    if (showExportLogsDialog) {
        val stats = remember(uploads, downloads, showExportLogsDialog) {
            viewModel.getDiagnosticLogStats()
        }
        ExportDiagnosticsDialog(
            stats = stats,
            onDismiss = { showExportLogsDialog = false },
            onSaveTxt = {
                showExportLogsDialog = false
                val stamp = DateFormat.format("yyyyMMdd_HHmmss", Date())
                exportDiagnosticsLauncher.launch("nexacloud_diagnostics_$stamp.txt")
            },
            onShareTxt = {
                showExportLogsDialog = false
                viewModel.prepareDiagnosticLogsShareFile { file ->
                    shareLocalFile(context, file, "text/plain")
                }
            }
        )
    }
}

@Composable
private fun ExportDiagnosticsDialog(
    stats: DiagnosticLogStats,
    onDismiss: () -> Unit,
    onSaveTxt: () -> Unit,
    onShareTxt: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export Diagnostic Logs", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("export_diagnostics_dialog")
            ) {
                Text(
                    text = "Includes TDLib error codes/messages, state machine transitions, upload/download diagnostics, and internal TDLib logs in plain text (.txt).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Upload / Download tasks: ${stats.uploadTaskCount} / ${stats.downloadTaskCount}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "State transitions recorded: ${stats.transitionCount}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "Failure snapshots: ${stats.failureSnapshotCount}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "TDLib internal log lines: ${stats.tdlibLogCount}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onShareTxt,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_diagnostics_txt_btn")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share .txt")
                    }
                    Button(
                        onClick = onSaveTxt,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_diagnostics_txt_btn")
                    ) {
                        Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save .txt")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun TransferConcurrencyLimitDialog(
    initialUploads: Int,
    initialDownloads: Int,
    onDismiss: () -> Unit,
    onApply: (uploadsLimit: Int, downloadsLimit: Int) -> Unit
) {
    var uploadText by remember(initialUploads) { mutableStateOf(initialUploads.toString()) }
    var downloadText by remember(initialDownloads) { mutableStateOf(initialDownloads.toString()) }
    val parsedUp = uploadText.toIntOrNull()?.coerceIn(1, 30) ?: initialUploads.coerceIn(1, 30)
    val parsedDl = downloadText.toIntOrNull()?.coerceIn(1, 30) ?: initialDownloads.coerceIn(1, 30)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Parallel Transfer Limits", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Set custom simultaneous uploads and downloads (1 to 30).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Concurrent Uploads", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "$parsedUp / 30",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = parsedUp.toFloat(),
                        onValueChange = { uploadText = kotlin.math.round(it).toInt().coerceIn(1, 30).toString() },
                        valueRange = 1f..30f,
                        steps = 28
                    )
                    OutlinedTextField(
                        value = uploadText,
                        onValueChange = { uploadText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Custom Upload Limit (1–30)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Concurrent Downloads", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "$parsedDl / 30",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = parsedDl.toFloat(),
                        onValueChange = { downloadText = kotlin.math.round(it).toInt().coerceIn(1, 30).toString() },
                        valueRange = 1f..30f,
                        steps = 28
                    )
                    OutlinedTextField(
                        value = downloadText,
                        onValueChange = { downloadText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Custom Download Limit (1–30)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalUp = (uploadText.toIntOrNull() ?: initialUploads).coerceIn(1, 30)
                    val finalDl = (downloadText.toIntOrNull() ?: initialDownloads).coerceIn(1, 30)
                    onApply(finalUp, finalDl)
                }
            ) {
                Text("Save Limits")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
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

private enum class UploadVisualState {
    QUEUED,
    PREPARING,
    UPLOADING,
    CONFIRMING,
    CONFIRMED_SUCCESS,
    SYNC_PENDING,
    WAITING_NETWORK,
    PAUSED,
    FAILED,
    CANCELLED
}

private enum class DownloadVisualState {
    QUEUED,
    DOWNLOADING,
    WAITING_NETWORK,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Composable
private fun AnimatedUploadStatusIcon(
    visualState: UploadVisualState,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "upload_icon_loop")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "upload_spin"
    )
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = 1.5f,
        targetValue = -2.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "upload_pulse"
    )

    AnimatedContent(
        targetState = visualState,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(
                initialScale = 0.72f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            )) togetherWith (fadeOut(tween(150)) + scaleOut(targetScale = 0.8f))
        },
        label = "upload_status_icon_transition",
        modifier = modifier
    ) { state ->
        val (icon, desc) = when (state) {
            UploadVisualState.QUEUED -> Icons.Outlined.HourglassEmpty to "Queued"
            UploadVisualState.PREPARING -> Icons.Outlined.Sync to "Preparing"
            UploadVisualState.UPLOADING -> Icons.Outlined.CloudUpload to "Uploading"
            UploadVisualState.CONFIRMING -> Icons.Outlined.Sync to "Confirming on Telegram"
            UploadVisualState.CONFIRMED_SUCCESS -> Icons.Outlined.CheckCircle to "Confirmed on Telegram"
            UploadVisualState.SYNC_PENDING -> Icons.Outlined.CheckCircle to "Telegram confirmed, sync pending"
            UploadVisualState.WAITING_NETWORK -> Icons.Outlined.SignalWifiBad to "Waiting for network"
            UploadVisualState.PAUSED -> Icons.Outlined.Pause to "Paused"
            UploadVisualState.FAILED -> Icons.Outlined.ErrorOutline to "Failed"
            UploadVisualState.CANCELLED -> Icons.Outlined.Cancel to "Cancelled"
        }
        val iconModifier = when (state) {
            UploadVisualState.PREPARING,
            UploadVisualState.CONFIRMING -> Modifier.graphicsLayer { rotationZ = spinAngle }
            UploadVisualState.UPLOADING -> Modifier.offset(y = floatOffset.dp)
            else -> Modifier
        }
        Surface(
            shape = CircleShape,
            color = accentColor.copy(alpha = 0.14f),
            modifier = Modifier.size(26.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = desc,
                    tint = accentColor,
                    modifier = iconModifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun AnimatedDownloadStatusIcon(
    visualState: DownloadVisualState,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "download_icon_loop")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -1.5f,
        targetValue = 2.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "download_pulse"
    )

    AnimatedContent(
        targetState = visualState,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(
                initialScale = 0.72f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            )) togetherWith (fadeOut(tween(150)) + scaleOut(targetScale = 0.8f))
        },
        label = "download_status_icon_transition",
        modifier = modifier
    ) { state ->
        val (icon, desc) = when (state) {
            DownloadVisualState.QUEUED -> Icons.Outlined.HourglassEmpty to "Queued"
            DownloadVisualState.DOWNLOADING -> Icons.Outlined.CloudDownload to "Downloading"
            DownloadVisualState.WAITING_NETWORK -> Icons.Outlined.SignalWifiBad to "Waiting for network"
            DownloadVisualState.PAUSED -> Icons.Outlined.Pause to "Paused"
            DownloadVisualState.COMPLETED -> Icons.Outlined.CheckCircle to "Completed"
            DownloadVisualState.FAILED -> Icons.Outlined.ErrorOutline to "Failed"
            DownloadVisualState.CANCELLED -> Icons.Outlined.Cancel to "Cancelled"
        }
        val iconModifier = if (state == DownloadVisualState.DOWNLOADING) {
            Modifier.offset(y = floatOffset.dp)
        } else {
            Modifier
        }
        Surface(
            shape = CircleShape,
            color = accentColor.copy(alpha = 0.14f),
            modifier = Modifier.size(26.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = desc,
                    tint = accentColor,
                    modifier = iconModifier.size(15.dp)
                )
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
    val isConfirmedSuccess = isCompleted && task.isTelegramConfirmed && task.metadataSyncSucceeded
    val isSyncPendingAfterConfirm = isCompleted && task.isTelegramConfirmed && !task.metadataSyncSucceeded
    val isFailed = task.status == TransferStatus.FAILED
    val failedStage = task.failedStage
    val currentStage = task.uploadStage

    val visualState = when {
        isConfirmedSuccess -> UploadVisualState.CONFIRMED_SUCCESS
        isSyncPendingAfterConfirm -> UploadVisualState.SYNC_PENDING
        isFailed -> UploadVisualState.FAILED
        task.status == TransferStatus.CANCELLED -> UploadVisualState.CANCELLED
        isWaitingNetwork -> UploadVisualState.WAITING_NETWORK
        isPaused -> UploadVisualState.PAUSED
        isRunning && currentStage.ordinal >= UploadStage.UPLOAD_COMPLETE.ordinal -> UploadVisualState.CONFIRMING
        isRunning && currentStage == UploadStage.UPLOADING -> UploadVisualState.UPLOADING
        isRunning -> UploadVisualState.PREPARING
        else -> UploadVisualState.QUEUED
    }

    // Keep actual byte progress separate from Telegram confirmation status:
    // never display 100% as a successful result when failure occurred before/during message confirmation.
    val displayBytes = when {
        isConfirmedSuccess || isSyncPendingAfterConfirm -> task.totalBytes
        isFailed && !task.isUploadBytesComplete ->
            task.uploadedBytes.coerceIn(0L, (task.totalBytes - 1L).coerceAtLeast(0L))
        else -> task.uploadedBytes.coerceIn(0L, task.totalBytes.coerceAtLeast(0L))
    }
    val displayProgress = if (task.totalBytes > 0L) {
        (displayBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = displayProgress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "upload_progress_anim"
    )
    val displayPercentText = when {
        isConfirmedSuccess -> "100%"
        isSyncPendingAfterConfirm -> "Sync…"
        isFailed && task.isUploadBytesComplete -> "Msg Err"
        isFailed -> "${((displayProgress * 100).toInt()).coerceIn(0, 99)}%"
        isRunning && currentStage.ordinal >= UploadStage.UPLOAD_COMPLETE.ordinal -> "Confirming"
        else -> "${((displayProgress * 100).toInt()).coerceIn(0, if (isCompleted) 100 else 99)}%"
    }

    val targetStatusColor = when {
        isConfirmedSuccess -> NexaSuccess
        isSyncPendingAfterConfirm -> NexaWarning
        isFailed -> NexaError
        isPaused || isWaitingNetwork -> NexaWarning
        else -> MaterialTheme.colorScheme.primary
    }
    val animatedStatusColor by animateColorAsState(
        targetValue = targetStatusColor,
        animationSpec = tween(260),
        label = "upload_status_color"
    )
    val targetBorderColor = when {
        isRunning -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        isPaused || isWaitingNetwork || isSyncPendingAfterConfirm -> NexaWarning.copy(alpha = 0.45f)
        isConfirmedSuccess -> NexaSuccess.copy(alpha = 0.35f)
        isFailed -> NexaError.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    }
    val animatedBorderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(260),
        label = "upload_border_color"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isRunning) 1.5.dp else 1.dp,
            color = animatedBorderColor
        ),
        shadowElevation = if (isRunning) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upload_task_${task.id}")
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
        ) {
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
                    val sizeLine = buildString {
                        append("${FileUtils.formatBytes(displayBytes)} / ${FileUtils.formatBytes(task.totalBytes)}")
                        if (isFailed) {
                            append(" • Failed at ${(failedStage ?: currentStage).label}")
                        } else if (isSyncPendingAfterConfirm) {
                            append(" • Telegram Confirmed")
                        }
                    }
                    Text(
                        text = sizeLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isFailed) NexaError else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AnimatedUploadStatusIcon(
                    visualState = visualState,
                    accentColor = animatedStatusColor
                )
                Spacer(modifier = Modifier.width(4.dp))
                when {
                    isRunning || isQueued || isWaitingNetwork -> {
                        IconButton(
                            onClick = onPause,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pause_upload_btn_${task.id}")
                        ) {
                            Icon(Icons.Outlined.Pause, contentDescription = "Pause", tint = NexaWarning, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("cancel_upload_btn_${task.id}")
                        ) {
                            Icon(Icons.Outlined.Cancel, contentDescription = "Cancel", tint = NexaError, modifier = Modifier.size(20.dp))
                        }
                    }
                    isPaused -> {
                        IconButton(
                            onClick = onResume,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("resume_upload_btn_${task.id}")
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = "Resume", tint = NexaSuccess, modifier = Modifier.size(22.dp))
                        }
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("cancel_upload_btn_${task.id}")
                        ) {
                            Icon(Icons.Outlined.Cancel, contentDescription = "Cancel", tint = NexaError, modifier = Modifier.size(20.dp))
                        }
                    }
                    isSyncPendingAfterConfirm -> {
                        IconButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("retry_sync_btn_${task.id}")
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Retry metadata sync", tint = NexaWarning, modifier = Modifier.size(20.dp))
                        }
                    }
                    isFailed || task.status == TransferStatus.CANCELLED -> {
                        IconButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("retry_upload_btn_${task.id}")
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Retry", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                    isCompleted -> Unit
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = animatedStatusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = displayPercentText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = animatedStatusColor
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedContent(
                targetState = visualState,
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                },
                label = "upload_footer_state"
            ) { state ->
                when (state) {
                    UploadVisualState.UPLOADING,
                    UploadVisualState.PREPARING,
                    UploadVisualState.CONFIRMING -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentStage == UploadStage.UPLOADING) {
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
                            } else {
                                Text(
                                    text = when (currentStage) {
                                        UploadStage.PREPARING -> "Preparing file & checking limits…"
                                        UploadStage.UPLOAD_COMPLETE -> "Bytes transferred • Preparing Telegram message…"
                                        UploadStage.SENDING_TELEGRAM_MESSAGE -> "Submitting message to Telegram…"
                                        UploadStage.TELEGRAM_CONFIRMED -> "Telegram confirmed • Preparing metadata…"
                                        UploadStage.METADATA_SYNCING -> "Telegram confirmed • Syncing metadata…"
                                        else -> currentStage.label
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = currentStage.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    UploadVisualState.QUEUED -> {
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
                    UploadVisualState.WAITING_NETWORK -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.SignalWifiBad, contentDescription = null, tint = NexaWarning, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = task.errorMessage?.takeIf { it.isNotBlank() } ?: "Waiting for network • Will auto-resume",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaWarning,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    UploadVisualState.PAUSED -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Pause, contentDescription = null, tint = NexaWarning, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (currentStage.hasCompletedByteTransfer()) {
                                    "Paused after byte transfer • Tap play to confirm on Telegram"
                                } else {
                                    "Paused • Tap play to continue"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaWarning,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    UploadVisualState.CONFIRMED_SUCCESS -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = NexaSuccess, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Confirmed on Telegram (msg #${task.telegramMessageId}) • Metadata synced",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaSuccess,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    UploadVisualState.SYNC_PENDING -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = NexaWarning, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Confirmed on Telegram (msg #${task.telegramMessageId}) • Metadata sync pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexaWarning,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!task.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = "${task.errorMessage} — Tap retry to sync metadata without re-uploading.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    UploadVisualState.FAILED -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = NexaError,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                val errDetail = buildString {
                                    val raw = task.errorMessage?.takeIf { it.isNotBlank() }
                                        ?: task.tdlibErrorMessage?.takeIf { it.isNotBlank() }
                                        ?: strings.failedStatus
                                    if (task.tdlibErrorCode != null && !raw.contains("[${task.tdlibErrorCode}]")) {
                                        append('[').append(task.tdlibErrorCode).append("] ")
                                    }
                                    append(raw)
                                }
                                Text(
                                    text = errDetail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexaError,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val diagLine = buildString {
                                append("Stage: ${(failedStage ?: currentStage).label}")
                                if (task.telegramFileId > 0) append(" • fileId:${task.telegramFileId}")
                                if (task.telegramChatId != 0L) append(" • chat:${task.telegramChatId}")
                                append(" • msgSent:${task.messageSubmissionStarted}")
                                append(" • msgOk:${task.telegramMessageReturned}")
                            }
                            Text(
                                text = diagLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    UploadVisualState.CANCELLED -> {
                        Text(
                            text = task.errorMessage?.takeIf { it.isNotBlank() } ?: strings.cancelledStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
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

    val visualState = when {
        isCompleted -> DownloadVisualState.COMPLETED
        isFailed -> DownloadVisualState.FAILED
        task.status == TransferStatus.CANCELLED -> DownloadVisualState.CANCELLED
        isWaitingNetwork -> DownloadVisualState.WAITING_NETWORK
        isPaused -> DownloadVisualState.PAUSED
        isRunning -> DownloadVisualState.DOWNLOADING
        else -> DownloadVisualState.QUEUED
    }

    val animatedProgress by animateFloatAsState(
        targetValue = task.progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "download_progress_anim"
    )
    val targetStatusColor = when {
        isCompleted -> NexaSuccess
        isFailed -> NexaError
        isPaused || isWaitingNetwork -> NexaWarning
        else -> MaterialTheme.colorScheme.primary
    }
    val animatedStatusColor by animateColorAsState(
        targetValue = targetStatusColor,
        animationSpec = tween(260),
        label = "download_status_color"
    )
    val targetBorderColor = when {
        isRunning -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        isPaused || isWaitingNetwork -> NexaWarning.copy(alpha = 0.4f)
        isCompleted -> NexaSuccess.copy(alpha = 0.35f)
        isFailed -> NexaError.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    }
    val animatedBorderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(260),
        label = "download_border_color"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isRunning) 1.5.dp else 1.dp,
            color = animatedBorderColor
        ),
        shadowElevation = if (isRunning) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = isCompleted && localFile != null) { onOpenInApp() }
            .testTag("download_task_${task.id}")
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
        ) {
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
                AnimatedDownloadStatusIcon(
                    visualState = visualState,
                    accentColor = animatedStatusColor
                )
                Spacer(modifier = Modifier.width(4.dp))
                when {
                    isRunning || isQueued || isWaitingNetwork -> {
                        IconButton(onClick = onPause, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Outlined.Pause, contentDescription = "Pause", tint = NexaWarning, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Outlined.Cancel, contentDescription = "Cancel", tint = NexaError, modifier = Modifier.size(20.dp))
                        }
                    }
                    isPaused -> {
                        IconButton(onClick = onResume, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = "Resume", tint = NexaSuccess, modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Outlined.Cancel, contentDescription = "Cancel", tint = NexaError, modifier = Modifier.size(20.dp))
                        }
                    }
                    isFailed || task.status == TransferStatus.CANCELLED -> {
                        IconButton(onClick = onRetry, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Retry", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                    isCompleted && localFile != null -> {
                        IconButton(onClick = onOpenInApp, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = "Open in NexaCloud", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onShare, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                    }
                    isCompleted -> Unit
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = animatedStatusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${(animatedProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = animatedStatusColor
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedContent(
                targetState = visualState,
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                },
                label = "download_footer_state"
            ) { state ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (state) {
                        DownloadVisualState.DOWNLOADING -> {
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
                        DownloadVisualState.QUEUED -> {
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
                        DownloadVisualState.WAITING_NETWORK -> {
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
                        DownloadVisualState.PAUSED -> {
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
                        DownloadVisualState.COMPLETED -> {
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
                        DownloadVisualState.FAILED -> {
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
                        DownloadVisualState.CANCELLED -> {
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
}

