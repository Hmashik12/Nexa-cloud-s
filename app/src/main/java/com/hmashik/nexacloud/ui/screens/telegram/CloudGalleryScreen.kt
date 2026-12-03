package com.hmashik.nexacloud.ui.screens.telegram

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.ui.components.CloudFileCompactRow
import com.hmashik.nexacloud.ui.components.CloudFileDetailsRow
import com.hmashik.nexacloud.ui.components.CloudFileListRow
import com.hmashik.nexacloud.ui.components.CloudGallerySearchBar
import com.hmashik.nexacloud.ui.components.CloudGallerySkeleton
import com.hmashik.nexacloud.ui.components.CloudSortMenuButton
import com.hmashik.nexacloud.ui.components.ConfirmDeleteDialog
import com.hmashik.nexacloud.ui.components.DownloadToViewDialog
import com.hmashik.nexacloud.ui.components.FileContextMenu
import com.hmashik.nexacloud.ui.components.FileDetailsDialog
import com.hmashik.nexacloud.ui.components.FilePreviewDialog
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.MoveDestinationDialog
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.RenameItemDialog
import com.hmashik.nexacloud.ui.components.StorageCleanupSuggestionCard
import com.hmashik.nexacloud.ui.components.StorageQuotaDashboardWidget
import com.hmashik.nexacloud.ui.components.ViewModeSelectorButton
import com.hmashik.nexacloud.ui.components.nexaSurfaceBorder
import com.hmashik.nexacloud.ui.components.nexaThreeSecondHoldMenu
import com.hmashik.nexacloud.ui.screens.tools.shareLocalFile
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import com.hmashik.nexacloud.utils.ApkInstallerHelper
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File

private enum class GalleryFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    DOCS("Docs"),
    OTHER("Other")
}

@Composable
fun CloudGalleryScreen(
    onBack: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit,
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: TelegramViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(GalleryFilter.ALL) }
    var downloadPromptFile by remember { mutableStateOf<CloudFile?>(null) }
    var previewFile by remember { mutableStateOf<CloudFile?>(null) }
    var detailsFile by remember { mutableStateOf<CloudFile?>(null) }
    var renameTarget by remember { mutableStateOf<CloudFile?>(null) }
    var moveTarget by remember { mutableStateOf<CloudFile?>(null) }
    var showBatchMoveDialog by remember { mutableStateOf(false) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var confirmSingleDelete by remember { mutableStateOf<CloudFile?>(null) }
    var confirmCleanupAction by remember { mutableStateOf<String?>(null) }

    val inSelectionMode = state.selectedFileIds.isNotEmpty()

    BackHandler(enabled = inSelectionMode) {
        viewModel.clearSelection()
    }

    val displayedFiles = remember(state.filteredCloudFiles, filter) {
        state.filteredCloudFiles.filter { file ->
            when (filter) {
                GalleryFilter.ALL -> true
                GalleryFilter.PHOTOS -> file.category == FileCategory.IMAGES
                GalleryFilter.VIDEOS -> file.category == FileCategory.VIDEOS
                GalleryFilter.DOCS -> file.category == FileCategory.DOCUMENTS
                GalleryFilter.OTHER -> file.category in setOf(
                    FileCategory.AUDIO,
                    FileCategory.ARCHIVES,
                    FileCategory.APKS,
                    FileCategory.OTHER
                )
            }
        }
    }

    val groupedByMonth = remember(displayedFiles, state.sortField) {
        if (state.sortField == SortField.DATE) {
            displayedFiles.groupBy { FileUtils.formatMonthYear(it.uploadedAt) }
        } else {
            emptyMap()
        }
    }

    val columnCount = if (state.viewMode == ViewMode.GRID) 3 else 1

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top bar with Back, Sort Menu, View Mode Selector, and Sync Refresh
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = nexaSurfaceBorder(),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { onBack() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CloudSortMenuButton(
                            currentField = state.sortField,
                            currentOrder = state.sortOrder,
                            onSelectSort = { field, order -> viewModel.setSort(field, order) },
                            showLabelChip = true
                        )
                        ViewModeSelectorButton(
                            currentMode = state.viewMode,
                            onSelectMode = { viewModel.setViewMode(it) },
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = nexaSurfaceBorder(),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.syncCloudNow() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh cloud gallery")
                            }
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columnCount),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = if (inSelectionMode) 110.dp else 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Header + Real-time Firebase Search Bar + Circular Storage Dashboard Widget + Filter Chips
                    item(span = { GridItemSpan(columnCount) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column {
                                Text(
                                    text = "Cloud gallery",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (state.searchQuery.isBlank()) {
                                        "${displayedFiles.size} items in Telegram Cloud"
                                    } else {
                                        "${displayedFiles.size} matching \"${state.searchQuery.trim()}\""
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            CloudGallerySearchBar(
                                query = state.searchQuery,
                                onQueryChange = { viewModel.setSearchQuery(it) },
                                placeholder = "Search cloud files by name or type…"
                            )

                            StorageQuotaDashboardWidget(
                                usedBytes = state.cloudUsedBytes,
                                quotaBytes = state.cloudQuotaBytes,
                                fileCount = state.allCloudFiles.size,
                                offlineCachedCount = state.offlineCachedCount,
                                onUpdateQuotaGb = { gb -> viewModel.setCloudQuotaGb(gb) }
                            )

                            state.cleanupSuggestion?.let { suggestion ->
                                if (suggestion.shouldSuggestCleanup) {
                                    StorageCleanupSuggestionCard(
                                        suggestion = suggestion,
                                        onCleanDuplicates = {
                                            if (state.confirmBeforeDeleting) confirmCleanupAction = "duplicates"
                                            else viewModel.cleanDuplicateCloudFiles()
                                        },
                                        onClearLargeOfflineCache = {
                                            if (state.confirmBeforeDeleting) confirmCleanupAction = "cache"
                                            else viewModel.clearLargeOfflineCache()
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GalleryFilter.entries.forEach { entry ->
                                    val selected = filter == entry
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        border = if (selected) null else nexaSurfaceBorder(),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { filter = entry }
                                    ) {
                                        Text(
                                            text = entry.label,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if ((state.isInitialLoading || state.isSyncing) && displayedFiles.isEmpty()) {
                        item(span = { GridItemSpan(columnCount) }) {
                            CloudGallerySkeleton()
                        }
                    } else if (displayedFiles.isEmpty()) {
                        item(span = { GridItemSpan(columnCount) }) {
                            NexaEmptyState(
                                icon = Icons.Outlined.PhotoLibrary,
                                title = if (state.searchQuery.isNotBlank()) "No Matching Cloud Files" else "No Cloud Files Yet",
                                subtitle = if (state.searchQuery.isNotBlank()) {
                                    "Try searching by another file name, extension (e.g. pdf, jpg), or type."
                                } else {
                                    "Upload photos, videos, or documents to your Telegram Cloud to browse them here."
                                }
                            )
                        }
                    } else {
                        val renderItem: @Composable (CloudFile) -> Unit = { file ->
                            val isSelected = file.uuid in state.selectedFileIds
                            val onTapItem: () -> Unit = {
                                if (inSelectionMode) {
                                    viewModel.toggleFileSelection(file.uuid)
                                } else {
                                    val cachedFile = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                                    val isApk = ApkInstallerHelper.isApkFile(file.displayName, file.mimeType)
                                    if (cachedFile != null) {
                                        if (isApk) {
                                            ApkInstallerHelper.installApkWithFeedback(context, cachedFile)
                                        } else if (file.category == FileCategory.IMAGES) {
                                            onOpenImageViewer(cachedFile.absolutePath, file.displayName, file.uuid)
                                        } else {
                                            onOpenInAppFileViewer(cachedFile.absolutePath, file.displayName, file.mimeType, file.uuid)
                                        }
                                    } else if (file.category == FileCategory.IMAGES || isApk) {
                                        downloadPromptFile = file
                                    } else {
                                        previewFile = file
                                    }
                                }
                            }
                            val onLongTapItem = { viewModel.toggleFileSelection(file.uuid) }
                            val onShareItem: () -> Unit = {
                                val cachedFile = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                                if (cachedFile != null) {
                                    shareLocalFile(context, cachedFile, file.mimeType)
                                } else {
                                    downloadPromptFile = file
                                }
                            }
                            val onPreviewItem = {
                                val cachedFile = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                                if (cachedFile != null) {
                                    if (file.category == FileCategory.IMAGES) {
                                        onOpenImageViewer(cachedFile.absolutePath, file.displayName, file.uuid)
                                    } else {
                                        onOpenInAppFileViewer(cachedFile.absolutePath, file.displayName, file.mimeType, file.uuid)
                                    }
                                } else {
                                    previewFile = file
                                }
                            }
                            val onDeleteItem = {
                                if (state.confirmBeforeDeleting) confirmSingleDelete = file
                                else viewModel.deleteFile(file)
                            }

                            when (state.viewMode) {
                                ViewMode.GRID -> GalleryGridTile(
                                    file = file,
                                    isSelected = isSelected,
                                    selectionMode = inSelectionMode,
                                    onToggleFavorite = { viewModel.toggleFavorite(file) },
                                    onTap = onTapItem,
                                    onLongPress = onLongTapItem,
                                    onPreview = onPreviewItem,
                                    onDetails = { detailsFile = file },
                                    onRename = { renameTarget = file },
                                    onMove = { moveTarget = file },
                                    onDownload = { viewModel.downloadFile(file) },
                                    onShare = onShareItem,
                                    onToggleHidden = { viewModel.toggleHidden(file) },
                                    onDelete = onDeleteItem
                                )
                                ViewMode.COMPACT -> CloudFileCompactRow(
                                    file = file,
                                    isSelected = isSelected,
                                    selectionMode = inSelectionMode,
                                    onClick = onTapItem,
                                    onLongClick = onLongTapItem,
                                    onToggleFavorite = { viewModel.toggleFavorite(file) },
                                    onPreview = onPreviewItem,
                                    onDetails = { detailsFile = file },
                                    onRename = { renameTarget = file },
                                    onMove = { moveTarget = file },
                                    onDownload = { viewModel.downloadFile(file) },
                                    onShare = onShareItem,
                                    onToggleHidden = { viewModel.toggleHidden(file) },
                                    onDelete = onDeleteItem
                                )
                                ViewMode.DETAILS -> CloudFileDetailsRow(
                                    file = file,
                                    isSelected = isSelected,
                                    selectionMode = inSelectionMode,
                                    onClick = onTapItem,
                                    onLongClick = onLongTapItem,
                                    onPreview = onPreviewItem,
                                    onDetails = { detailsFile = file },
                                    onRename = { renameTarget = file },
                                    onMove = { moveTarget = file },
                                    onDownload = { viewModel.downloadFile(file) },
                                    onShare = onShareItem,
                                    onToggleFavorite = { viewModel.toggleFavorite(file) },
                                    onToggleHidden = { viewModel.toggleHidden(file) },
                                    onDelete = onDeleteItem
                                )
                                ViewMode.LIST -> CloudFileListRow(
                                    file = file,
                                    isSelected = isSelected,
                                    selectionMode = inSelectionMode,
                                    onClick = onTapItem,
                                    onLongClick = onLongTapItem,
                                    onPreview = onPreviewItem,
                                    onDetails = { detailsFile = file },
                                    onRename = { renameTarget = file },
                                    onMove = { moveTarget = file },
                                    onDownload = { viewModel.downloadFile(file) },
                                    onShare = onShareItem,
                                    onToggleFavorite = { viewModel.toggleFavorite(file) },
                                    onToggleHidden = { viewModel.toggleHidden(file) },
                                    onDelete = onDeleteItem
                                )
                            }
                        }

                        if (state.sortField == SortField.DATE) {
                            groupedByMonth.forEach { (monthTitle, filesInMonth) ->
                                item(span = { GridItemSpan(columnCount) }) {
                                    Text(
                                        text = monthTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                    )
                                }
                                items(filesInMonth, key = { it.uuid }) { file ->
                                    renderItem(file)
                                }
                            }
                        } else {
                            item(span = { GridItemSpan(columnCount) }) {
                                Text(
                                    text = "Sorted by ${state.sortField.label}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                )
                            }
                            items(displayedFiles, key = { it.uuid }) { file ->
                                renderItem(file)
                            }
                        }
                    }
                }
            }

            // Multi-select batch bar
            AnimatedVisibility(
                visible = inSelectionMode,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF14171F).copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    tonalElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${state.selectedFileIds.size} selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Select All",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { viewModel.selectAll(displayedFiles.map { it.uuid }) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { viewModel.clearSelection() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GalleryBatchPill(Icons.Outlined.Download, "Download") { viewModel.batchDownloadSelected() }
                            GalleryBatchPill(Icons.Outlined.SaveAlt, "Save to Phone") { viewModel.batchSaveToDevice(context) }
                            GalleryBatchPill(Icons.Outlined.Star, "Favorite") { viewModel.batchToggleFavoriteSelected() }
                            GalleryBatchPill(Icons.Outlined.DriveFileMove, "Move") { showBatchMoveDialog = true }
                            GalleryBatchPill(Icons.Outlined.VisibilityOff, "Vault") { viewModel.batchHideSelectedToVault() }
                            GalleryBatchPill(Icons.Outlined.Delete, "Delete", tint = Color(0xFFFCA5A5)) {
                                if (state.confirmBeforeDeleting) confirmBatchDelete = true
                                else viewModel.batchDeleteSelected()
                            }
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
            onDownload = { viewModel.downloadFile(file) }
        )
    }

    previewFile?.let { file ->
        val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
        FilePreviewDialog(
            file = file,
            onDismiss = { previewFile = null },
            onDownload = { viewModel.downloadFile(file) },
            onOpenInAppViewer = cached?.let { local ->
                {
                    if (file.category == FileCategory.IMAGES) {
                        onOpenImageViewer(local.absolutePath, file.displayName, file.uuid)
                    } else {
                        onOpenInAppFileViewer(local.absolutePath, file.displayName, file.mimeType, file.uuid)
                    }
                }
            }
        )
    }

    detailsFile?.let { file ->
        val folderName = state.allFolders.find { it.id == file.folderId }?.name ?: "Root"
        FileDetailsDialog(
            file = file,
            folderName = folderName,
            onDismiss = { detailsFile = null },
            onDownload = { viewModel.downloadFile(file) }
        )
    }

    renameTarget?.let { file ->
        RenameItemDialog(
            title = "Rename File",
            initialName = file.displayName,
            onDismiss = { renameTarget = null },
            onRename = { newName ->
                renameTarget = null
                viewModel.renameFile(file, newName)
            }
        )
    }

    moveTarget?.let { file ->
        MoveDestinationDialog(
            title = "Move File",
            folders = state.allFolders,
            onDismiss = { moveTarget = null },
            onSelectFolder = { targetId ->
                moveTarget = null
                viewModel.moveFile(file, targetId)
            }
        )
    }

    if (showBatchMoveDialog) {
        MoveDestinationDialog(
            title = "Move ${state.selectedFileIds.size} File(s)",
            folders = state.allFolders,
            onDismiss = { showBatchMoveDialog = false },
            onSelectFolder = { targetId ->
                showBatchMoveDialog = false
                viewModel.batchMoveSelected(targetId)
            }
        )
    }

    confirmSingleDelete?.let { file ->
        ConfirmDeleteDialog(
            title = "Delete file?",
            message = "Remove \"${file.displayName}\" from NexaCloud?",
            onDismiss = { confirmSingleDelete = null },
            onConfirm = { viewModel.deleteFile(file) }
        )
    }

    if (confirmBatchDelete) {
        ConfirmDeleteDialog(
            title = "Delete ${state.selectedFileIds.size} file(s)?",
            message = "Remove the selected cloud file(s) from NexaCloud?",
            onDismiss = { confirmBatchDelete = false },
            onConfirm = { viewModel.batchDeleteSelected() }
        )
    }

    confirmCleanupAction?.let { action ->
        val suggestion = state.cleanupSuggestion
        val title = if (action == "duplicates") "Remove duplicate cloud files?" else "Clear large offline cache?"
        val msg = if (action == "duplicates") {
            "Move ${suggestion?.duplicateExtraCount ?: 0} duplicate cloud file(s) (${FileUtils.formatBytes(suggestion?.duplicateReclaimableBytes ?: 0L)}) to Recycle Bin?"
        } else {
            "Remove ${suggestion?.largeCachedFiles?.size ?: 0} large offline cached copy(ies) (${FileUtils.formatBytes(suggestion?.largeCachedReclaimableBytes ?: 0L)}) from phone storage?"
        }
        ConfirmDeleteDialog(
            title = title,
            message = msg,
            confirmLabel = if (action == "duplicates") "Clean Duplicates" else "Clear Cache",
            onDismiss = { confirmCleanupAction = null },
            onConfirm = {
                if (action == "duplicates") viewModel.cleanDuplicateCloudFiles()
                else viewModel.clearLargeOfflineCache()
            }
        )
    }
}

@Composable
private fun GalleryBatchPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.12f),
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryGridTile(
    file: CloudFile,
    isSelected: Boolean,
    selectionMode: Boolean,
    onToggleFavorite: () -> Unit,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onPreview: () -> Unit,
    onDetails: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onToggleHidden: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val cachedFile = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
    val thumbFile = cachedFile ?: file.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .then(
                if (isSelected) Modifier.border(3.dp, NexaTelegramBlue, RoundedCornerShape(14.dp))
                else Modifier.border(nexaSurfaceBorder(), RoundedCornerShape(14.dp))
            )
            .nexaThreeSecondHoldMenu(enabled = !selectionMode) { menuExpanded = true }
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
    ) {
        if (thumbFile != null && (file.category == FileCategory.IMAGES || file.category == FileCategory.VIDEOS)) {
            Image(
                painter = rememberAsyncImagePainter(model = thumbFile),
                contentDescription = file.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                FileTypeBadge(mimeType = file.mimeType, fileName = file.displayName, size = 40.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = FileUtils.formatBytes(file.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        if (selectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) NexaTelegramBlue else Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (file.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                    contentDescription = "Favorite",
                    tint = if (file.isFavorite) Color(0xFFFACC15) else Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        if (file.category == FileCategory.VIDEOS) {
            Icon(
                imageVector = Icons.Outlined.Videocam,
                contentDescription = "Video",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(18.dp)
            )
        }
        if (cachedFile != null) {
            Icon(
                imageVector = Icons.Outlined.OfflinePin,
                contentDescription = "Offline ready",
                tint = Color(0xFF4ADE80),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .size(16.dp)
            )
        }
        FileContextMenu(
            expanded = menuExpanded,
            file = file,
            onDismiss = { menuExpanded = false },
            onPreview = onPreview,
            onDetails = onDetails,
            onRename = onRename,
            onMove = onMove,
            onDownload = onDownload,
            onShare = onShare,
            onToggleFavorite = onToggleFavorite,
            onToggleHidden = onToggleHidden,
            onDelete = onDelete
        )
    }
}
