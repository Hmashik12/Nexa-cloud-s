package com.hmashik.nexacloud.ui.screens.tools

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.DeviceDuplicateGroup
import com.hmashik.nexacloud.domain.model.DeviceFileItem
import com.hmashik.nexacloud.domain.model.DeviceRecycleItem
import com.hmashik.nexacloud.domain.model.DuplicateGroup
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.ui.components.ConfirmDeleteDialog
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.Nexa3DFolderIcon
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.components.ViewModeSelectorButton
import com.hmashik.nexacloud.ui.components.nexaSurfaceBorder
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.screens.files.formatDeviceDisplayName
import com.hmashik.nexacloud.ui.theme.NexaAudioOrange
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.theme.NexaImageGreen
import com.hmashik.nexacloud.ui.theme.NexaOtherSlate
import com.hmashik.nexacloud.ui.theme.NexaPrimaryBlue
import com.hmashik.nexacloud.ui.theme.NexaPurpleAccent
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.NexaSystemGray
import com.hmashik.nexacloud.ui.theme.NexaWarning
import com.hmashik.nexacloud.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun ToolDetailHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onRefresh: (() -> Unit)? = null,
    viewMode: ViewMode? = null,
    onSelectViewMode: ((ViewMode) -> Unit)? = null
) {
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
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (viewMode != null && onSelectViewMode != null) {
            ViewModeSelectorButton(
                currentMode = viewMode,
                onSelectMode = onSelectViewMode,
                containerColor = MaterialTheme.colorScheme.surface
            )
            if (onRefresh != null) {
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
        if (onRefresh != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { onRefresh() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                }
            }
        }
    }
}

private suspend fun resolveReadableItemPath(
    context: android.content.Context,
    item: DeviceFileItem
): String? = withContext(Dispatchers.IO) {
    val direct = File(item.path)
    if (direct.exists() && direct.canRead()) return@withContext direct.absolutePath
    val uriStr = item.contentUri ?: item.path
    if (uriStr.startsWith("content://")) {
        val isApk = com.hmashik.nexacloud.utils.ApkInstallerHelper.isApkFile(item.name, item.mimeType)
        if (!isApk) return@withContext uriStr
        return@withContext runCatching {
            FileUtils.stageUriToCacheSubdir(
                context,
                Uri.parse(uriStr),
                "viewer_temp",
                "tool_${System.currentTimeMillis()}"
            ).stagedFile.absolutePath
        }.getOrNull()
    }
    null
}

@Composable
fun StorageAnalyzerScreen(
    onBack: () -> Unit,
    onOpenDeviceFolder: (String) -> Unit = {},
    onOpenAppStorageManager: () -> Unit = {},
    viewModel: ToolsHubViewModel = hiltViewModel()
) {
    val breakdown by viewModel.deviceBreakdown.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.refreshStorageBreakdown() }

    val total = breakdown.totalBytes.coerceAtLeast(1L).toFloat()

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            ToolDetailHeader(
                title = "Storage",
                subtitle = "${FileUtils.formatBytes(breakdown.freeBytes)} free of ${FileUtils.formatBytes(breakdown.totalBytes)}",
                onBack = onBack,
                onRefresh = { viewModel.refreshStorageBreakdown() }
            )

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = FileUtils.formatBytes(breakdown.usedBytes),
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "used • ${breakdown.usedPercent}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                val segments = listOf(
                                    breakdown.audioBytes to NexaAudioOrange,
                                    breakdown.videoBytes to NexaPurpleAccent,
                                    breakdown.imageBytes to NexaImageGreen,
                                    breakdown.otherBytes to NexaOtherSlate,
                                    breakdown.systemAndAppsBytes to NexaSystemGray
                                )
                                segments.forEach { (bytes, color) ->
                                    val w = (bytes / total).coerceAtLeast(0f)
                                    if (w > 0.004f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .weight(w)
                                                .background(color)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                LegendDot(NexaAudioOrange, "Audio", Modifier.weight(1f))
                                LegendDot(NexaPurpleAccent, "Videos", Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                LegendDot(NexaImageGreen, "Images", Modifier.weight(1f))
                                LegendDot(NexaOtherSlate, "Other files", Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LegendDot(NexaSystemGray, "System & apps", Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = onOpenAppStorageManager,
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("analyzer_open_app_storage_mgr")
                            ) {
                                Text("Manage App Cache & Storage", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "By type",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                StorageTypeRow(Icons.Outlined.MusicNote, "Audio", "${breakdown.audioCount} files", FileUtils.formatBytes(breakdown.audioBytes))
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                StorageTypeRow(Icons.Outlined.Videocam, "Videos", "${breakdown.videoCount} files", FileUtils.formatBytes(breakdown.videoBytes))
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                StorageTypeRow(Icons.Outlined.Image, "Images", "${breakdown.imageCount} files", FileUtils.formatBytes(breakdown.imageBytes))
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                StorageTypeRow(Icons.Outlined.InsertDriveFile, "Other files", "${breakdown.otherCount} files", FileUtils.formatBytes(breakdown.otherBytes))
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                StorageTypeRow(Icons.Outlined.Apps, "System & apps", "System, apps and unindexed data", FileUtils.formatBytes(breakdown.systemAndAppsBytes))
                            }
                        }
                    }
                }

                if (breakdown.sizeBuckets.isNotEmpty()) {
                    item {
                        val maxBucketBytes = breakdown.sizeBuckets.maxOfOrNull { it.sizeBytes }.orZeroIfNull().coerceAtLeast(1L)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "By file size",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    breakdown.sizeBuckets.forEach { bucket ->
                                        StorageBucketProgressRow(
                                            label = bucket.label,
                                            fileCount = bucket.fileCount,
                                            totalBytes = bucket.sizeBytes,
                                            fraction = (bucket.sizeBytes.toFloat() / maxBucketBytes.toFloat()).coerceIn(0f, 1f),
                                            color = NexaPrimaryBlue
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (breakdown.ageBuckets.isNotEmpty()) {
                    item {
                        val maxAgeBytes = breakdown.ageBuckets.maxOfOrNull { it.sizeBytes }.orZeroIfNull().coerceAtLeast(1L)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "By age",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    breakdown.ageBuckets.forEach { bucket ->
                                        StorageBucketProgressRow(
                                            label = bucket.label,
                                            fileCount = bucket.fileCount,
                                            totalBytes = bucket.sizeBytes,
                                            fraction = (bucket.sizeBytes.toFloat() / maxAgeBytes.toFloat()).coerceIn(0f, 1f),
                                            color = NexaPurpleAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (breakdown.largestFolders.isNotEmpty()) {
                    item {
                        Text(
                            text = "Largest folders",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(breakdown.largestFolders, key = { it.path }) { folder ->
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { onOpenDeviceFolder(folder.path) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Nexa3DFolderIcon(color = NexaPrimaryBlue, size = 68.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(FileUtils.formatBytes(folder.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else if (isBusy) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StorageTypeRow(icon: ImageVector, title: String, subtitle: String, sizeLabel: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(sizeLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

private fun Long?.orZeroIfNull(): Long = this ?: 0L

@Composable
private fun StorageBucketProgressRow(
    label: String,
    fileCount: Int,
    totalBytes: Long,
    fraction: Float,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$fileCount files • ${FileUtils.formatBytes(totalBytes)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
        )
    }
}

@Composable
fun LargeFilesScreen(
    onBack: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit = { _, _, _ -> },
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: ToolsHubViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val largeFiles by viewModel.largeFiles.collectAsStateWithLifecycle()
    val favorites by viewModel.favoritePaths.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    var deleteTarget by remember { mutableStateOf<DeviceFileItem?>(null) }

    LaunchedEffect(Unit) { viewModel.loadLargeFiles() }

    val viewMode = prefs.defaultViewMode
    val columns = if (viewMode == ViewMode.GRID) 3 else 1

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            ToolDetailHeader(
                title = "Large files",
                subtitle = "${largeFiles.size} device files over 50 MB",
                onBack = onBack,
                onRefresh = { viewModel.loadLargeFiles() },
                viewMode = viewMode,
                onSelectViewMode = { viewModel.setDefaultViewMode(it) }
            )

            if (isBusy && largeFiles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (largeFiles.isEmpty()) {
                NexaEmptyState(
                    icon = Icons.Outlined.InsertDriveFile,
                    title = "No Files Over 50 MB",
                    subtitle = "No large files were found on your internal storage."
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(if (viewMode == ViewMode.COMPACT) 8.dp else 10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(largeFiles, key = { it.path }) { item ->
                        DeviceToolFileCard(
                            item = item,
                            viewMode = viewMode,
                            showFileExtensions = prefs.showFileExtensions,
                            isFavorite = item.path in favorites,
                            onClick = {
                                scope.launch {
                                    val path = resolveReadableItemPath(context, item) ?: return@launch
                                    if (item.category == FileCategory.IMAGES) {
                                        onOpenImageViewer(path, item.name, "")
                                    } else {
                                        onOpenInAppFileViewer(path, item.name, item.mimeType, "")
                                    }
                                }
                            },
                            onToggleFavorite = { viewModel.toggleDeviceFavorite(item.path) },
                            onDelete = if (File(item.path).exists()) {
                                {
                                    if (prefs.confirmBeforeDeleting) {
                                        deleteTarget = item
                                    } else {
                                        viewModel.moveDeviceFileToRecycleBin(item.path) { viewModel.loadLargeFiles() }
                                    }
                                }
                            } else null
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { item ->
        ConfirmDeleteDialog(
            title = if (prefs.useRecycleBin) "Move to Recycle Bin?" else "Delete file permanently?",
            message = "Remove \"${item.name}\" (${FileUtils.formatBytes(item.sizeBytes)})?",
            confirmLabel = if (prefs.useRecycleBin) "Move to Bin" else "Delete",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                viewModel.moveDeviceFileToRecycleBin(item.path) { viewModel.loadLargeFiles() }
            }
        )
    }
}

@Composable
fun DuplicateFinderScreen(
    onBack: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit = { _, _, _ -> },
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: ToolsHubViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val deviceGroups by viewModel.duplicateGroups.collectAsStateWithLifecycle()
    val cloudGroups by viewModel.cloudDuplicateGroups.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var confirmRemoveAll by remember { mutableStateOf(false) }
    var confirmGroupTarget by remember { mutableStateOf<DeviceDuplicateGroup?>(null) }
    var confirmSingleTarget by remember { mutableStateOf<DeviceFileItem?>(null) }
    var confirmCloudGroupTarget by remember { mutableStateOf<DuplicateGroup?>(null) }
    var confirmCloudSingleTarget by remember { mutableStateOf<CloudFile?>(null) }

    LaunchedEffect(Unit) { viewModel.loadDuplicates() }

    val totalDeviceReclaimable = remember(deviceGroups) { deviceGroups.sumOf { it.reclaimableBytes } }
    val totalCloudReclaimable = remember(cloudGroups) {
        cloudGroups.sumOf { g -> (g.files.size - 1).coerceAtLeast(0) * g.sizeBytes }
    }
    val viewMode = prefs.defaultViewMode

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            ToolDetailHeader(
                title = "Duplicates",
                subtitle = if (selectedTab == 0) {
                    "${deviceGroups.size} device sets • ${FileUtils.formatBytes(totalDeviceReclaimable)} reclaimable"
                } else {
                    "${cloudGroups.size} cloud sets • ${FileUtils.formatBytes(totalCloudReclaimable)} duplicated"
                },
                onBack = onBack,
                onRefresh = { viewModel.loadDuplicates() },
                viewMode = viewMode,
                onSelectViewMode = { viewModel.setDefaultViewMode(it) }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    0 to "Device SHA-256 (${deviceGroups.size})",
                    1 to "Cloud SHA-256 (${cloudGroups.size})"
                ).forEach { (idx, label) ->
                    val selected = selectedTab == idx
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .clickable { selectedTab = idx }
                            .testTag("dup_tab_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                if (isBusy && deviceGroups.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (deviceGroups.isEmpty()) {
                    NexaEmptyState(
                        icon = Icons.Outlined.ContentCopy,
                        title = "No Device Duplicates Found",
                        subtitle = "All scanned device files have unique SHA-256 content."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Button(
                                onClick = { confirmRemoveAll = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onSurface,
                                    contentColor = MaterialTheme.colorScheme.surface
                                ),
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Remove all extra copies • ${FileUtils.formatBytes(totalDeviceReclaimable)}",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        items(deviceGroups, key = { it.sha256 }) { group ->
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${group.files.size} copies • ${FileUtils.formatBytes(group.sizeBytes)} each",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${FileUtils.formatBytes(group.reclaimableBytes)} reclaimable",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        OutlinedButton(
                                            onClick = { confirmGroupTarget = group },
                                            shape = CircleShape
                                        ) {
                                            Text("Keep one", fontWeight = FontWeight.SemiBold)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    val thumbSize = when (viewMode) {
                                        ViewMode.COMPACT -> 44.dp
                                        ViewMode.GRID -> 76.dp
                                        ViewMode.DETAILS -> 72.dp
                                        ViewMode.LIST -> 64.dp
                                    }

                                    group.files.forEachIndexed { idx, file ->
                                        if (idx > 0) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant
                                            )
                                        }
                                        val isMediaThumb = file.category == FileCategory.IMAGES || file.category == FileCategory.VIDEOS
                                        val localFile = remember(file.path) { File(file.path).takeIf { it.exists() } }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    scope.launch {
                                                        val playable = resolveReadableItemPath(context, file) ?: return@launch
                                                        if (file.category == FileCategory.IMAGES) {
                                                            onOpenImageViewer(playable, file.name, "")
                                                        } else {
                                                            onOpenInAppFileViewer(playable, file.name, file.mimeType, "")
                                                        }
                                                    }
                                                }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (isMediaThumb && localFile != null) {
                                                Image(
                                                    painter = rememberAsyncImagePainter(model = localFile),
                                                    contentDescription = file.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(thumbSize)
                                                        .clip(RoundedCornerShape(14.dp))
                                                )
                                            } else {
                                                FileTypeBadge(mimeType = file.mimeType, fileName = file.name, size = thumbSize)
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = formatDeviceDisplayName(file.name, prefs.showFileExtensions),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (idx == 0) "Original • ${file.path}" else file.path,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (viewMode == ViewMode.DETAILS) {
                                                    Text(
                                                        text = "${FileUtils.formatBytes(file.sizeBytes)} • ${FileUtils.formatDateTime(file.lastModified)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { confirmSingleTarget = file }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete duplicate copy",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (cloudGroups.isEmpty()) {
                    NexaEmptyState(
                        icon = Icons.Outlined.ContentCopy,
                        title = "No Cloud Duplicates",
                        subtitle = "Every uploaded Telegram Cloud file has a unique SHA-256 hash."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Button(
                                onClick = { confirmRemoveAll = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onSurface,
                                    contentColor = MaterialTheme.colorScheme.surface
                                ),
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Clean all extra cloud copies • ${FileUtils.formatBytes(totalCloudReclaimable)}",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        items(cloudGroups, key = { it.sha256 }) { group ->
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${group.files.size} cloud copies • ${FileUtils.formatBytes(group.sizeBytes)}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "SHA-256: ${group.sha256.take(16)}…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { confirmCloudGroupTarget = group },
                                            shape = CircleShape
                                        ) {
                                            Text("Keep latest", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    group.files.forEachIndexed { idx, file ->
                                        if (idx > 0) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            FileTypeBadge(mimeType = file.mimeType, fileName = file.displayName, size = 44.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = file.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (idx == 0) "Newest • ${FileUtils.formatRelativeTime(file.uploadedAt)}"
                                                    else FileUtils.formatRelativeTime(file.uploadedAt),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(onClick = { confirmCloudSingleTarget = file }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Remove cloud copy",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmRemoveAll) {
        ConfirmDeleteDialog(
            title = if (selectedTab == 0) "Remove all extra device duplicates?" else "Remove all extra cloud duplicates?",
            message = if (selectedTab == 0) {
                "Keep one copy from each of the ${deviceGroups.size} sets and remove all extra copies?"
            } else {
                "Keep the newest copy from each of the ${cloudGroups.size} cloud sets and move extra copies to Recycle Bin?"
            },
            confirmLabel = "Clean Extras",
            onDismiss = { confirmRemoveAll = false },
            onConfirm = {
                if (selectedTab == 0) viewModel.deleteAllExtraDuplicates()
                else viewModel.deleteAllExtraCloudDuplicates()
            }
        )
    }

    confirmGroupTarget?.let { group ->
        ConfirmDeleteDialog(
            title = "Keep only one copy?",
            message = "Keep \"${group.files.firstOrNull()?.name ?: "original"}\" and remove ${group.files.size - 1} duplicate copy(ies)?",
            confirmLabel = "Keep One",
            onDismiss = { confirmGroupTarget = null },
            onConfirm = { viewModel.deleteExtraDuplicates(group) }
        )
    }

    confirmSingleTarget?.let { file ->
        ConfirmDeleteDialog(
            title = if (prefs.useRecycleBin) "Move copy to Recycle Bin?" else "Delete copy permanently?",
            message = "Remove \"${file.name}\" at ${file.path}?",
            confirmLabel = if (prefs.useRecycleBin) "Move to Bin" else "Delete",
            onDismiss = { confirmSingleTarget = null },
            onConfirm = { viewModel.deleteSingleDuplicateFile(file.path) }
        )
    }

    confirmCloudGroupTarget?.let { group ->
        ConfirmDeleteDialog(
            title = "Keep newest cloud copy?",
            message = "Keep \"${group.files.firstOrNull()?.displayName ?: "newest"}\" and remove ${group.files.size - 1} older duplicate(s)?",
            confirmLabel = "Keep Latest",
            onDismiss = { confirmCloudGroupTarget = null },
            onConfirm = { viewModel.deleteExtraCloudDuplicates(group) }
        )
    }

    confirmCloudSingleTarget?.let { file ->
        ConfirmDeleteDialog(
            title = "Remove cloud copy?",
            message = "Remove \"${file.displayName}\" from NexaCloud?",
            confirmLabel = "Remove",
            onDismiss = { confirmCloudSingleTarget = null },
            onConfirm = { viewModel.deleteSingleCloudDuplicate(file) }
        )
    }
}

@Composable
fun HiddenFilesScreen(
    onBack: () -> Unit,
    onOpenDeviceFolder: (String) -> Unit = {},
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit = { _, _, _ -> },
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: ToolsHubViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val hiddenFiles by viewModel.hiddenFiles.collectAsStateWithLifecycle()
    val favorites by viewModel.favoritePaths.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    var deleteTarget by remember { mutableStateOf<DeviceFileItem?>(null) }

    LaunchedEffect(Unit) { viewModel.loadHiddenFiles() }

    val viewMode = prefs.defaultViewMode
    val columns = if (viewMode == ViewMode.GRID) 3 else 1

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            ToolDetailHeader(
                title = "Hidden files",
                subtitle = "${hiddenFiles.size} dot-files & hidden folders on device",
                onBack = onBack,
                onRefresh = { viewModel.loadHiddenFiles() },
                viewMode = viewMode,
                onSelectViewMode = { viewModel.setDefaultViewMode(it) }
            )

            if (isBusy && hiddenFiles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (hiddenFiles.isEmpty()) {
                NexaEmptyState(
                    icon = Icons.Outlined.VisibilityOff,
                    title = if (viewModel.hasAllFilesAccess()) "No Hidden Dot-Files" else "All Files Access Needed",
                    subtitle = if (viewModel.hasAllFilesAccess()) {
                        "No hidden dot-files or folders were found in Internal Storage."
                    } else {
                        "Grant All Files Access in the Files tab to inspect hidden dot-files on your phone."
                    }
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(if (viewMode == ViewMode.COMPACT) 8.dp else 10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(hiddenFiles, key = { it.path }) { item ->
                        if (item.isDirectory) {
                            when (viewMode) {
                                ViewMode.GRID -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { onOpenDeviceFolder(item.path) },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = nexaSurfaceBorder(),
                                            modifier = Modifier.fillMaxWidth().aspectRatio(1.05f)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Nexa3DFolderIcon(color = NexaPrimaryBlue, size = 88.dp)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                else -> {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = nexaSurfaceBorder(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { onOpenDeviceFolder(item.path) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Nexa3DFolderIcon(color = NexaPrimaryBlue, size = 68.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${item.childCount} items • ${item.path}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            IconButton(onClick = {
                                                if (prefs.confirmBeforeDeleting) {
                                                    deleteTarget = item
                                                } else {
                                                    viewModel.moveDeviceFileToRecycleBin(item.path) { viewModel.loadHiddenFiles() }
                                                }
                                            }) {
                                                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = NexaError)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            DeviceToolFileCard(
                                item = item,
                                viewMode = viewMode,
                                showFileExtensions = prefs.showFileExtensions,
                                isFavorite = item.path in favorites,
                                onClick = {
                                    scope.launch {
                                        val path = resolveReadableItemPath(context, item) ?: return@launch
                                        if (item.category == FileCategory.IMAGES) {
                                            onOpenImageViewer(path, item.name, "")
                                        } else {
                                            onOpenInAppFileViewer(path, item.name, item.mimeType, "")
                                        }
                                    }
                                },
                                onToggleFavorite = { viewModel.toggleDeviceFavorite(item.path) },
                                onDelete = {
                                    if (prefs.confirmBeforeDeleting) {
                                        deleteTarget = item
                                    } else {
                                        viewModel.moveDeviceFileToRecycleBin(item.path) { viewModel.loadHiddenFiles() }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { item ->
        ConfirmDeleteDialog(
            title = if (prefs.useRecycleBin) "Move to Recycle Bin?" else "Delete hidden item?",
            message = "Remove \"${item.name}\"?",
            confirmLabel = if (prefs.useRecycleBin) "Move to Bin" else "Delete",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                viewModel.moveDeviceFileToRecycleBin(item.path) { viewModel.loadHiddenFiles() }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecycleBinScreen(
    onBack: () -> Unit,
    viewModel: ToolsHubViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val binItems by viewModel.recycleBinItems.collectAsStateWithLifecycle()
    val cloudBinFiles by viewModel.cloudRecycleBinFiles.collectAsStateWithLifecycle()
    val selectedBinKeys by viewModel.selectedBinKeys.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    var permanentDeleteTarget by remember { mutableStateOf<DeviceRecycleItem?>(null) }
    var permanentDeleteCloudTarget by remember { mutableStateOf<CloudFile?>(null) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var confirmEmptyBin by remember { mutableStateOf(false) }

    val tokens = LocalAppStyleTokens.current

    LaunchedEffect(Unit) { viewModel.loadRecycleBin() }

    BackHandler(enabled = selectedBinKeys.isNotEmpty()) {
        viewModel.clearBinSelection()
    }

    val currentTabKeys = remember(selectedTab, cloudBinFiles, binItems) {
        if (selectedTab == 0) cloudBinFiles.map { "c:${it.uuid}" }
        else binItems.map { "d:${it.trashedPath}" }
    }
    val allCurrentSelected = currentTabKeys.isNotEmpty() && selectedBinKeys.containsAll(currentTabKeys)
    val selectedInCurrentTabCount = currentTabKeys.count { it in selectedBinKeys }
    val hasSelection = selectedBinKeys.isNotEmpty()

    val viewMode = prefs.defaultViewMode
    val columns = if (viewMode == ViewMode.GRID) 2 else 1

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                ToolDetailHeader(
                    title = "Recycle bin",
                    subtitle = if (hasSelection) {
                        "${selectedBinKeys.size} selected (${selectedInCurrentTabCount} in tab)"
                    } else if (selectedTab == 0) {
                        "${cloudBinFiles.size} trashed cloud item(s)"
                    } else {
                        "${binItems.size} trashed device item(s)"
                    },
                    onBack = {
                        if (hasSelection) viewModel.clearBinSelection() else onBack()
                    },
                    onRefresh = { viewModel.loadRecycleBin() },
                    viewMode = viewMode,
                    onSelectViewMode = { viewModel.setDefaultViewMode(it) }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(
                        0 to "Cloud Bin (${cloudBinFiles.size})",
                        1 to "Device Bin (${binItems.size})"
                    ).forEach { (idx, label) ->
                        val selected = selectedTab == idx
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = if (selected) null else nexaSurfaceBorder(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable { selectedTab = idx }
                                .testTag("bin_tab_$idx")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (currentTabKeys.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (allCurrentSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = nexaSurfaceBorder(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.selectAllBinItems(currentTabKeys) }
                                .testTag("bin_select_all_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (allCurrentSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = if (allCurrentSelected) "Deselect All" else "Select All",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (allCurrentSelected) "Deselect All" else "Select All (${currentTabKeys.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = NexaError.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, NexaError.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !isBusy) { confirmEmptyBin = true }
                                .testTag("bin_empty_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteForever,
                                    contentDescription = "Empty Bin",
                                    tint = NexaError,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Empty Bin",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexaError
                                )
                            }
                        }
                    }
                }

                val listBottomPad = if (hasSelection) 104.dp else 20.dp

                if (selectedTab == 0) {
                    if (cloudBinFiles.isEmpty()) {
                        NexaEmptyState(
                            icon = Icons.Outlined.Delete,
                            title = "Cloud Recycle Bin is Empty",
                            subtitle = "Deleted Telegram Cloud files stay here until you restore or permanently erase them."
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = listBottomPad),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(if (viewMode == ViewMode.COMPACT) 8.dp else 10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(cloudBinFiles, key = { "cbin_${it.uuid}" }) { file ->
                                val key = "c:${file.uuid}"
                                val isSelected = key in selectedBinKeys
                                val displayName = formatDeviceDisplayName(file.displayName, prefs.showFileExtensions)
                                val cardShape = RoundedCornerShape(tokens.cardCornerRadius)
                                NexaGlassCard(
                                    shape = cardShape,
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, cardShape)
                                            else Modifier
                                        )
                                        .combinedClickable(
                                            onClick = { viewModel.toggleBinSelection(key) },
                                            onLongClick = { viewModel.toggleBinSelection(key) }
                                        )
                                        .testTag("cbin_card_${file.uuid}")
                                ) {
                                    if (viewMode == ViewMode.GRID) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1.1f)
                                                    .clip(RoundedCornerShape(tokens.tileCornerRadius))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                FileTypeBadge(mimeType = file.mimeType, fileName = file.displayName, size = 48.dp)
                                                Icon(
                                                    imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                                    contentDescription = if (isSelected) "Selected" else "Not selected",
                                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                        .size(22.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = displayName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = FileUtils.formatBytes(file.sizeBytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceEvenly
                                            ) {
                                                IconButton(onClick = { viewModel.restoreCloudFileFromRecycleBin(file) }) {
                                                    Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = NexaSuccess)
                                                }
                                                IconButton(onClick = { permanentDeleteCloudTarget = file }) {
                                                    Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete permanently", tint = NexaError)
                                                }
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                                contentDescription = if (isSelected) "Selected" else "Select item",
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            FileTypeBadge(mimeType = file.mimeType, fileName = file.displayName, size = 44.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${FileUtils.formatBytes(file.sizeBytes)} • ${FileUtils.formatShortDate(file.deletedAt ?: file.modifiedAt)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(onClick = { viewModel.restoreCloudFileFromRecycleBin(file) }) {
                                                Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = NexaSuccess)
                                            }
                                            IconButton(onClick = { permanentDeleteCloudTarget = file }) {
                                                Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete permanently", tint = NexaError)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (binItems.isEmpty()) {
                    NexaEmptyState(
                        icon = Icons.Outlined.Delete,
                        title = "Recycle Bin is Empty",
                        subtitle = "Deleted device files stay here so you can restore or permanently remove them."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = listBottomPad),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(if (viewMode == ViewMode.COMPACT) 8.dp else 10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(binItems, key = { it.trashedPath }) { item ->
                            val key = "d:${item.trashedPath}"
                            val isSelected = key in selectedBinKeys
                            val isImage = remember(item.name) {
                                CloudFile.categorizeMimeAndName("", item.name) == FileCategory.IMAGES
                            }
                            val trashedFile = remember(item.trashedPath) {
                                File(item.trashedPath).takeIf { it.exists() }
                            }
                            val displayName = formatDeviceDisplayName(item.name, prefs.showFileExtensions)
                            val cardShape = RoundedCornerShape(if (viewMode == ViewMode.COMPACT) 14.dp else tokens.cardCornerRadius)
                            val selectionHighlightColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                null
                            }

                            NexaGlassCard(
                                shape = cardShape,
                                containerColor = selectionHighlightColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, cardShape)
                                        else Modifier
                                    )
                                    .combinedClickable(
                                        onClick = { viewModel.toggleBinSelection(key) },
                                        onLongClick = { viewModel.toggleBinSelection(key) }
                                    )
                                    .testTag("dbin_card_${item.name}")
                            ) {
                                when (viewMode) {
                                    ViewMode.GRID -> {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1.1f)
                                                    .clip(RoundedCornerShape(tokens.tileCornerRadius))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isImage && trashedFile != null) {
                                                    Image(
                                                        painter = rememberAsyncImagePainter(model = trashedFile),
                                                        contentDescription = item.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    FileTypeBadge(mimeType = "application/octet-stream", fileName = item.name, size = 48.dp)
                                                }
                                                Icon(
                                                    imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                                    contentDescription = if (isSelected) "Selected" else "Select item",
                                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                        .size(22.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = displayName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = FileUtils.formatBytes(item.sizeBytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceEvenly
                                            ) {
                                                IconButton(onClick = { viewModel.restoreFromRecycleBin(item) }) {
                                                    Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = NexaSuccess)
                                                }
                                                IconButton(onClick = { permanentDeleteTarget = item }) {
                                                    Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete permanently", tint = NexaError)
                                                }
                                            }
                                        }
                                    }
                                    ViewMode.COMPACT -> {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                                contentDescription = if (isSelected) "Selected" else "Select item",
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            if (isImage && trashedFile != null) {
                                                Image(
                                                    painter = rememberAsyncImagePainter(model = trashedFile),
                                                    contentDescription = item.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                                                )
                                            } else {
                                                FileTypeBadge(mimeType = "application/octet-stream", fileName = item.name, size = 30.dp)
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = { viewModel.restoreFromRecycleBin(item) }, modifier = Modifier.size(34.dp)) {
                                                Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = NexaSuccess, modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = { permanentDeleteTarget = item }, modifier = Modifier.size(34.dp)) {
                                                Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete permanently", tint = NexaError, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    else -> {
                                        val thumbSize = if (viewMode == ViewMode.DETAILS) 56.dp else 44.dp
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                                contentDescription = if (isSelected) "Selected" else "Select item",
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            if (isImage && trashedFile != null) {
                                                Image(
                                                    painter = rememberAsyncImagePainter(model = trashedFile),
                                                    contentDescription = item.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(thumbSize).clip(RoundedCornerShape(12.dp))
                                                )
                                            } else {
                                                FileTypeBadge(mimeType = "application/octet-stream", fileName = item.name, size = thumbSize)
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${FileUtils.formatBytes(item.sizeBytes)} • ${FileUtils.formatShortDate(item.trashedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                if (viewMode == ViewMode.DETAILS && item.originalPath.isNotBlank()) {
                                                    Text(
                                                        text = "From: ${item.originalPath}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { viewModel.restoreFromRecycleBin(item) }) {
                                                Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = NexaSuccess)
                                            }
                                            IconButton(onClick = { permanentDeleteTarget = item }) {
                                                Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete permanently", tint = NexaError)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = hasSelection,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 12.dp,
                    border = nexaSurfaceBorder(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedBinKeys.size} selected",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = { viewModel.clearBinSelection() },
                            enabled = !isBusy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("bin_batch_clear_btn")
                        ) {
                            Text("Clear")
                        }
                        Button(
                            onClick = { viewModel.restoreSelectedBinItems() },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = NexaSuccess, contentColor = Color.White),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("bin_batch_restore_btn")
                        ) {
                            Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Restore")
                        }
                        Button(
                            onClick = { confirmBatchDelete = true },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = NexaError, contentColor = Color.White),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("bin_batch_delete_btn")
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }

    permanentDeleteTarget?.let { item ->
        ConfirmDeleteDialog(
            title = "Delete permanently?",
            message = "Permanently erase \"${item.name}\" from your Recycle Bin? This cannot be undone.",
            confirmLabel = "Erase",
            onDismiss = { permanentDeleteTarget = null },
            onConfirm = { viewModel.deletePermanently(item) }
        )
    }

    permanentDeleteCloudTarget?.let { file ->
        ConfirmDeleteDialog(
            title = "Delete forever from Telegram?",
            message = "Permanently delete \"${file.displayName}\" from Telegram Cloud and NexaCloud? This cannot be undone.",
            confirmLabel = "Delete Forever",
            onDismiss = { permanentDeleteCloudTarget = null },
            onConfirm = { viewModel.deleteCloudFilePermanently(file) }
        )
    }

    if (confirmBatchDelete) {
        ConfirmDeleteDialog(
            title = "Delete ${selectedBinKeys.size} item(s) forever?",
            message = "Selected Cloud items will be deleted permanently from Telegram Cloud, and device items will be erased. This cannot be undone.",
            confirmLabel = "Delete Forever",
            onDismiss = { confirmBatchDelete = false },
            onConfirm = {
                confirmBatchDelete = false
                viewModel.deleteSelectedBinItemsPermanently()
            }
        )
    }

    if (confirmEmptyBin) {
        val count = currentTabKeys.size
        val scopeLabel = if (selectedTab == 0) "Cloud Recycle Bin" else "Device Recycle Bin"
        ConfirmDeleteDialog(
            title = "Empty $scopeLabel?",
            message = "Permanently erase all $count item(s) in $scopeLabel? This cannot be undone.",
            confirmLabel = "Empty Bin",
            onDismiss = { confirmEmptyBin = false },
            onConfirm = {
                confirmEmptyBin = false
                viewModel.emptyCurrentBin(isCloudTab = selectedTab == 0)
            }
        )
    }
}

@Composable
fun RecentFilesScreen(
    onBack: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit = { _, _, _ -> },
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: ToolsHubViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadsList.collectAsStateWithLifecycle()
    val favorites by viewModel.favoritePaths.collectAsStateWithLifecycle()
    var deleteTarget by remember { mutableStateOf<DeviceFileItem?>(null) }

    LaunchedEffect(Unit) { viewModel.loadDownloads() }

    val viewMode = prefs.defaultViewMode
    val columns = if (viewMode == ViewMode.GRID) 3 else 1

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            ToolDetailHeader(
                title = "Downloads",
                subtitle = "${downloads.size} file(s) in Downloads",
                onBack = onBack,
                onRefresh = { viewModel.loadDownloads() },
                viewMode = viewMode,
                onSelectViewMode = { viewModel.setDefaultViewMode(it) }
            )

            if (downloads.isEmpty()) {
                NexaEmptyState(
                    icon = Icons.Outlined.Download,
                    title = "No Downloads Found",
                    subtitle = "Files in your phone Downloads folder and offline cloud downloads appear here."
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(if (viewMode == ViewMode.COMPACT) 8.dp else 10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(downloads, key = { it.path }) { item ->
                        DeviceToolFileCard(
                            item = item,
                            viewMode = viewMode,
                            showFileExtensions = prefs.showFileExtensions,
                            isFavorite = item.path in favorites,
                            onClick = {
                                scope.launch {
                                    val path = resolveReadableItemPath(context, item) ?: return@launch
                                    if (item.category == FileCategory.IMAGES) {
                                        onOpenImageViewer(path, item.name, "")
                                    } else {
                                        onOpenInAppFileViewer(path, item.name, item.mimeType, "")
                                    }
                                }
                            },
                            onToggleFavorite = { viewModel.toggleDeviceFavorite(item.path) },
                            onDelete = {
                                if (prefs.confirmBeforeDeleting) {
                                    deleteTarget = item
                                } else {
                                    viewModel.moveDeviceFileToRecycleBin(item.path) { viewModel.loadDownloads() }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { item ->
        ConfirmDeleteDialog(
            title = if (prefs.useRecycleBin) "Move to Recycle Bin?" else "Delete download?",
            message = "Remove \"${item.name}\"?",
            confirmLabel = if (prefs.useRecycleBin) "Move to Bin" else "Delete",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                viewModel.moveDeviceFileToRecycleBin(item.path) { viewModel.loadDownloads() }
            }
        )
    }
}

@Composable
private fun DeviceToolFileCard(
    item: DeviceFileItem,
    viewMode: ViewMode,
    showFileExtensions: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val displayTitle = remember(item.name, showFileExtensions) {
        formatDeviceDisplayName(item.name, showFileExtensions)
    }
    val thumbFile = remember(item.path) {
        if (item.category == FileCategory.IMAGES) File(item.path).takeIf { it.exists() } else null
    }

    when (viewMode) {
        ViewMode.GRID -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onClick() },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    if (thumbFile != null) {
                        Image(
                            painter = rememberAsyncImagePainter(model = thumbFile),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            FileTypeBadge(mimeType = item.mimeType, fileName = item.name, size = 46.dp)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable { onToggleFavorite() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) Color(0xFFFACC15) else Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    if (onDelete != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .clickable { onDelete() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(displayTitle, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text(FileUtils.formatBytes(item.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ViewMode.COMPACT -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onClick() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (thumbFile != null) {
                        Image(
                            painter = rememberAsyncImagePainter(model = thumbFile),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        FileTypeBadge(mimeType = item.mimeType, fileName = item.name, size = 30.dp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(displayTitle, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(FileUtils.formatBytes(item.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(32.dp)) {
                        Icon(if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline, contentDescription = "Favorite", tint = if (isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = NexaError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        else -> {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onClick() }
            ) {
                val thumbSize = if (viewMode == ViewMode.DETAILS) 56.dp else 44.dp
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (thumbFile != null) {
                        Image(
                            painter = rememberAsyncImagePainter(model = thumbFile),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(thumbSize).clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        FileTypeBadge(mimeType = item.mimeType, fileName = item.name, size = thumbSize)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(displayTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${FileUtils.formatBytes(item.sizeBytes)} • ${FileUtils.formatShortDate(item.lastModified)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (viewMode == ViewMode.DETAILS) {
                            Text(
                                text = item.path,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = NexaError)
                        }
                    }
                }
            }
        }
    }
}
