package com.hmashik.nexacloud.ui.screens.files

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.ui.components.AppIconSlot
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.MoveDestinationDialog
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.ViewModeSelectorButton
import com.hmashik.nexacloud.ui.components.appIcon
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaUploadBrowserScreen(
    targetFolderId: String = CloudFile.ROOT_FOLDER_ID,
    initialMode: String = "GALLERY",
    initialFilter: String = "ALL",
    onBack: () -> Unit,
    onUploadsQueued: () -> Unit = onBack,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit = { _, _, _ -> },
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: MediaUploadBrowserViewModel = hiltViewModel()
) {
    LaunchedEffect(targetFolderId, initialMode, initialFilter) {
        viewModel.applyLaunchArgs(targetFolderId, initialMode, initialFilter)
    }

    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDestinationPicker by remember { mutableStateOf(false) }
    var showAlbumPicker by remember { mutableStateOf(false) }

    BackHandler(enabled = state.browserMode == UploadBrowserMode.FILE_MANAGER && state.canNavigateUpFileManager) {
        viewModel.navigateUpFileManager()
    }

    val mediaPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.refresh() }

    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { viewModel.refresh() }

    val launchAllFilesSettings: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = runCatching {
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            }.getOrElse {
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            }
            runCatching { allFilesAccessLauncher.launch(intent) }
                .onFailure {
                    runCatching {
                        allFilesAccessLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                    }
                }
        } else {
            mediaPermissionsLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
        }
    }

    val permissionsToRequest = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    val targetFolderName = remember(state.folders, state.targetFolderId) {
        if (state.targetFolderId == CloudFile.ROOT_FOLDER_ID) "Cloud Root"
        else state.folders.firstOrNull { it.id == state.targetFolderId }?.name ?: "Cloud Root"
    }

    val groupedByDate = remember(state.visibleItems) {
        groupMediaByDateLabel(state.visibleItems)
    }

    val selectedCount = state.activeSelectionCount

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (selectedCount > 0) {
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$selectedCount selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "To: $targetFolderName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { showDestinationPicker = true }
                            )
                        }
                        TextButton(onClick = { viewModel.clearSelection() }) {
                            Text("Clear", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { viewModel.uploadSelected(onEnqueued = onUploadsQueued) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("gallery_upload_selected_btn")
                        ) {
                            Icon(appIcon(AppIconSlot.UPLOAD), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload ($selectedCount)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Top bar: Back + Album selector (Gallery) or Category / Current Folder + Hide Uploaded + View Mode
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
                        .clickable {
                            if (state.browserMode == UploadBrowserMode.FILE_MANAGER && state.canNavigateUpFileManager) {
                                viewModel.navigateUpFileManager()
                            } else {
                                onBack()
                            }
                        }
                        .testTag("upload_browser_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(appIcon(AppIconSlot.BACK), contentDescription = "Back")
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    if (state.browserMode == UploadBrowserMode.GALLERY) {
                        if (state.isVisualMediaFilter) {
                            val activeAlbumLabel = if (state.selectedBucket == "All") "All Albums" else state.selectedBucket
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showAlbumPicker = true }
                                    .padding(vertical = 2.dp)
                                    .testTag("gallery_album_dropdown_btn")
                            ) {
                                Text(
                                    text = activeAlbumLabel,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Select album",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Text(
                                text = state.filter.label,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${state.visibleItems.size} items • $targetFolderName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = state.fileManagerTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${state.visibleFileEntries.size} items • $targetFolderName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Hide Uploaded toggle pill (works in BOTH Gallery & File Manager)
                Surface(
                    shape = CircleShape,
                    color = if (state.hideUploaded) NexaSuccess.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                    border = if (state.hideUploaded) BorderStroke(1.dp, NexaSuccess) else null,
                    modifier = Modifier
                        .height(44.dp)
                        .clip(CircleShape)
                        .clickable { viewModel.toggleHideUploaded() }
                        .testTag("hide_uploaded_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (state.hideUploaded) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Hide already uploaded files",
                            tint = if (state.hideUploaded) NexaSuccess else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (state.hideUploaded) "Hidden" else "Hide uploaded",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (state.hideUploaded) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (state.hideUploaded) NexaSuccess else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
                ViewModeSelectorButton(
                    currentMode = state.viewMode,
                    onSelectMode = { viewModel.setViewMode(it) },
                    containerColor = MaterialTheme.colorScheme.surface
                )
            }

            // Dual-Mode Switcher Row (Gallery | File Manager) + Category Chips + Destination + Select All
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.height(40.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ModeTogglePill(
                            label = "Gallery",
                            icon = appIcon(AppIconSlot.GALLERY),
                            selected = state.browserMode == UploadBrowserMode.GALLERY,
                            testTag = "upload_mode_gallery",
                            onClick = { viewModel.setBrowserMode(UploadBrowserMode.GALLERY) }
                        )
                        ModeTogglePill(
                            label = "File Manager",
                            icon = appIcon(AppIconSlot.FILES),
                            selected = state.browserMode == UploadBrowserMode.FILE_MANAGER,
                            testTag = "upload_mode_file_manager",
                            onClick = { viewModel.setBrowserMode(UploadBrowserMode.FILE_MANAGER) }
                        )
                    }
                }

                if (state.browserMode == UploadBrowserMode.GALLERY) {
                    MediaBrowserFilter.entries.forEach { filter ->
                        val selected = state.filter == filter
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.setFilter(filter) }
                                .testTag("gallery_filter_${filter.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .clickable { showDestinationPicker = true }
                        .testTag("upload_target_folder_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp), tint = NexaTelegramBlue)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(targetFolderName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .clickable { viewModel.selectAllVisible() }
                        .testTag("upload_select_all_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Select all", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }

                if (state.browserMode == UploadBrowserMode.FILE_MANAGER) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .clickable { viewModel.selectAllInCurrentView() }
                            .testTag("fm_select_all_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Select All", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .clickable { viewModel.clearSelection() }
                            .testTag("fm_clear_sel_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Unselect All", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .clickable { viewModel.selectFilesOnlyInFileManager() }
                            .testTag("fm_files_only_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Files Only", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (state.browserMode == UploadBrowserMode.FILE_MANAGER) {
                if (!state.hasPermission && !state.hasAllFilesAccess) {
                    NexaEmptyState(
                        icon = Icons.Outlined.FolderOpen,
                        title = "Allow Storage Access",
                        subtitle = "Grant storage permission to browse all folders and files on your phone.",
                        actionLabel = "Grant Access",
                        onAction = { launchAllFilesSettings() }
                    )
                } else {
                    UploadFileManagerContent(
                        state = state,
                        onOpenFolder = { viewModel.openFileManagerFolder(it) },
                        onToggleSelectEntry = { viewModel.toggleSelectFileManagerEntry(it) },
                        onNavigateBreadcrumb = { viewModel.navigateToBreadcrumb(it) },
                        onNavigateUp = { viewModel.navigateUpFileManager() },
                        onRequestAllFilesAccess = launchAllFilesSettings,
                        onPreviewFile = { entry ->
                            val target = entry.path.takeIf { it.isNotBlank() && File(it).exists() }
                            if (target != null) {
                                if (entry.category == FileCategory.IMAGES) {
                                    onOpenImageViewer(target, entry.name, "")
                                } else {
                                    onOpenInAppFileViewer(target, entry.name, entry.mimeType, "")
                                }
                            }
                        }
                    )
                }
            } else {
                when {
                    state.isActiveCategoryLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    state.isVisualMediaFilter && !state.hasPermission -> {
                        NexaEmptyState(
                            icon = Icons.Outlined.PermMedia,
                            title = "Allow Photos & Videos Access",
                            subtitle = "Grant media access so NexaCloud can list your device photos, videos, and albums for cloud backup.",
                            actionLabel = "Grant Access",
                            onAction = { mediaPermissionsLauncher.launch(permissionsToRequest) }
                        )
                    }
                    !state.isVisualMediaFilter && state.filter == MediaBrowserFilter.AUDIOS && !state.hasPermission && state.visibleItems.isEmpty() -> {
                        NexaEmptyState(
                            icon = Icons.Outlined.PermMedia,
                            title = "Allow Audio Access",
                            subtitle = "Grant media permission to browse audio files and songs on your phone.",
                            actionLabel = "Grant Access",
                            onAction = { mediaPermissionsLauncher.launch(permissionsToRequest) }
                        )
                    }
                    state.visibleItems.isEmpty() -> {
                        NexaEmptyState(
                            icon = Icons.Outlined.CloudDone,
                            title = if (state.hideUploaded) "Everything Uploaded" else "No ${state.filter.label} Found",
                            subtitle = if (state.hideUploaded) {
                                "All matching items are already backed up to your Telegram Cloud."
                            } else {
                                "No files matched the current category or album filter."
                            }
                        )
                    }
                    else -> {
                        val columns = if (state.viewMode == ViewMode.GRID) 3 else 1
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            groupedByDate.forEach { (dateLabel, groupItems) ->
                                item(span = { GridItemSpan(maxLineSpan) }, key = "hdr_$dateLabel") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp, bottom = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = dateLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${groupItems.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                items(groupItems, key = { it.id }) { item ->
                                    val isSelected = item.id in state.selectedIds
                                    val isUploaded = state.isItemUploaded(item)
                                    val openPreview = {
                                        val target = item.path.takeIf { it.isNotBlank() && File(it).exists() }
                                        if (target != null) {
                                            if (item.mimeType.startsWith("image/")) {
                                                onOpenImageViewer(target, item.displayName, "")
                                            } else {
                                                onOpenInAppFileViewer(target, item.displayName, item.mimeType, "")
                                            }
                                        }
                                    }
                                    if (state.viewMode == ViewMode.GRID) {
                                        GalleryGridTile(
                                            item = item,
                                            isSelected = isSelected,
                                            isUploaded = isUploaded,
                                            onClick = { viewModel.toggleSelect(item.id) },
                                            onLongClick = openPreview
                                        )
                                    } else {
                                        GalleryListTile(
                                            item = item,
                                            isSelected = isSelected,
                                            isUploaded = isUploaded,
                                            compact = state.viewMode == ViewMode.COMPACT,
                                            showDetails = state.viewMode == ViewMode.DETAILS,
                                            onClick = { viewModel.toggleSelect(item.id) },
                                            onLongClick = openPreview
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

    if (showAlbumPicker) {
        GalleryAlbumPickerSheet(
            albums = state.albums,
            selectedBucket = state.selectedBucket,
            onSelectBucket = { bucket ->
                viewModel.setBucket(bucket)
                showAlbumPicker = false
            },
            onDismiss = { showAlbumPicker = false }
        )
    }

    if (showDestinationPicker) {
        MoveDestinationDialog(
            title = "Select destination cloud folder",
            folders = state.folders,
            onDismiss = { showDestinationPicker = false },
            onSelectFolder = { folderId ->
                showDestinationPicker = false
                viewModel.setTargetFolder(folderId)
            }
        )
    }
}

@Composable
private fun ModeTogglePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryGridTile(
    item: DeviceGalleryMediaItem,
    isSelected: Boolean,
    isUploaded: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val isVisualMedia = item.mimeType.startsWith("image/") || item.isVideo
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .then(
                if (isSelected) Modifier.border(3.dp, NexaTelegramBlue, RoundedCornerShape(14.dp))
                else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("gallery_media_${item.id}")
    ) {
        if (isVisualMedia) {
            Image(
                painter = rememberAsyncImagePainter(model = item.contentUri),
                contentDescription = item.displayName,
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
                FileTypeBadge(
                    mimeType = item.mimeType,
                    fileName = item.displayName,
                    size = 42.dp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = FileUtils.formatBytes(item.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        if (item.isVideo) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    if (item.durationMs > 0L) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(formatMediaDuration(item.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
        }
        if (isUploaded) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(NexaSuccess),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.CloudDone, contentDescription = "Already uploaded", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(if (isSelected) NexaTelegramBlue else Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryListTile(
    item: DeviceGalleryMediaItem,
    isSelected: Boolean,
    isUploaded: Boolean,
    compact: Boolean,
    showDetails: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val isVisualMedia = item.mimeType.startsWith("image/") || item.isVideo
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        border = if (isSelected) BorderStroke(1.5.dp, NexaTelegramBlue) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (compact) 7.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val thumbSize = if (compact) 36.dp else 52.dp
            if (isVisualMedia) {
                Box(modifier = Modifier.size(thumbSize).clip(RoundedCornerShape(10.dp))) {
                    Image(
                        painter = rememberAsyncImagePainter(model = item.contentUri),
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                FileTypeBadge(
                    mimeType = item.mimeType,
                    fileName = item.displayName,
                    size = thumbSize
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = if (showDetails) {
                    "${FileUtils.formatBytes(item.sizeBytes)} • ${item.bucketName} • ${FileUtils.formatDateTime(item.modifiedMillis)}"
                } else {
                    "${FileUtils.formatBytes(item.sizeBytes)} • ${item.bucketName}"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isUploaded) {
                Icon(
                    imageVector = Icons.Outlined.CloudDone,
                    contentDescription = "Already uploaded",
                    tint = NexaSuccess,
                    modifier = Modifier.size(18.dp).padding(end = 4.dp)
                )
            }
            if (isSelected) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = NexaTelegramBlue)
            }
        }
    }
}

private fun groupMediaByDateLabel(items: List<DeviceGalleryMediaItem>): List<Pair<String, List<DeviceGalleryMediaItem>>> {
    val todayCal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStart = todayCal.timeInMillis
    val yesterdayStart = todayStart - 86_400_000L

    return items.groupBy { item ->
        when {
            item.modifiedMillis >= todayStart -> "Today"
            item.modifiedMillis >= yesterdayStart -> "Yesterday"
            else -> FileUtils.formatMonthYear(item.modifiedMillis)
        }
    }.entries.map { it.key to it.value }
}

private fun formatMediaDuration(durationMs: Long): String {
    val sec = (durationMs / 1000L).coerceAtLeast(0L)
    val m = sec / 60L
    val s = sec % 60L
    return "%d:%02d".format(m, s)
}
