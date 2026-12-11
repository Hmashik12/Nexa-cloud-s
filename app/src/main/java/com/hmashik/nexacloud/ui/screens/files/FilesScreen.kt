package com.hmashik.nexacloud.ui.screens.files

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.domain.model.DeviceFileItem
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.SortOrder
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.ui.components.AppIconSlot
import com.hmashik.nexacloud.ui.components.appIcon
import com.hmashik.nexacloud.ui.components.ConfirmDeleteDialog
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.FilesScreenSkeleton
import com.hmashik.nexacloud.ui.components.Nexa3DFolderIcon
import com.hmashik.nexacloud.ui.components.NexaChiselIcons
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.RenameItemDialog
import com.hmashik.nexacloud.ui.components.TopBarTransferShortcutButton
import com.hmashik.nexacloud.ui.components.ViewModeSelectorButton
import com.hmashik.nexacloud.ui.components.nexaSurfaceBorder
import com.hmashik.nexacloud.ui.components.nexaThreeSecondHoldMenu
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.screens.telegram.CircleIconButton
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.theme.NexaPrimaryBlue
import com.hmashik.nexacloud.ui.theme.NexaWarning
import com.hmashik.nexacloud.utils.ApkInstallerHelper
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File

@Composable
fun FilesScreen(
    initialPath: String = "",
    onOpenSearch: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit,
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    onOpenTransfers: () -> Unit = {},
    viewModel: FilesViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val tokens = LocalAppStyleTokens.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rootStoragePath = remember {
        android.os.Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
    }
    val breadcrumbs = remember(state.currentDirectory.absolutePath, rootStoragePath, strings.storageBreadcrumb) {
        val current = state.currentDirectory.absolutePath.trimEnd('/')
        val nodes = mutableListOf(rootStoragePath to strings.storageBreadcrumb)
        if (current.startsWith(rootStoragePath) && current.length > rootStoragePath.length) {
            val relative = current.removePrefix(rootStoragePath).trim('/')
            var acc = rootStoragePath
            relative.split('/').filter { it.isNotBlank() }.forEach { segment ->
                acc = "$acc/$segment"
                nodes.add(acc to segment)
            }
        } else if (current != rootStoragePath && current.isNotBlank()) {
            var acc = ""
            current.split('/').filter { it.isNotBlank() }.forEach { segment ->
                acc = "$acc/$segment"
                nodes.add(acc to segment)
            }
        }
        nodes
    }

    LaunchedEffect(initialPath) {
        if (initialPath.isNotBlank()) {
            viewModel.openDirectory(initialPath)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshDirectory()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val inSelectionMode = state.selectedPaths.isNotEmpty()

    BackHandler(enabled = inSelectionMode || !state.isRootDirectory) {
        if (inSelectionMode) viewModel.clearSelection() else viewModel.navigateUp()
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.refreshDirectory() }

    var showSortMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DeviceFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<DeviceFileItem?>(null) }
    var confirmBatchDelete by remember { mutableStateOf(false) }

    val gridColumns = if (state.viewMode == ViewMode.GRID) 3 else 1

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(gridColumns),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 10.dp,
                bottom = if (inSelectionMode) 172.dp else 108.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (state.viewMode == ViewMode.COMPACT) 8.dp else 12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!state.isRootDirectory) {
                            CircleIconButton(
                                icon = appIcon(AppIconSlot.BACK),
                                contentDescription = "Up folder",
                                onClick = { viewModel.navigateUp() }
                            )
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.files.isNotEmpty()) {
                                CircleIconButton(
                                    icon = appIcon(AppIconSlot.SELECT_ALL),
                                    contentDescription = if (inSelectionMode) "Cancel multi-select" else "Select multiple files",
                                    onClick = {
                                        if (inSelectionMode) viewModel.clearSelection() else viewModel.selectAllFiles()
                                    }
                                )
                            }
                            CircleIconButton(
                                icon = appIcon(AppIconSlot.SEARCH),
                                contentDescription = "Search device files",
                                onClick = onOpenSearch
                            )
                            Box {
                                CircleIconButton(
                                    icon = appIcon(AppIconSlot.SORT),
                                    contentDescription = "Sort",
                                    onClick = { showSortMenu = true }
                                )
                                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                    SortField.entries.forEach { field ->
                                        DropdownMenuItem(
                                            text = { Text("Sort by ${field.label}") },
                                            onClick = {
                                                showSortMenu = false
                                                val nextOrder = if (state.sortField == field && state.sortOrder == SortOrder.ASCENDING) {
                                                    SortOrder.DESCENDING
                                                } else SortOrder.ASCENDING
                                                viewModel.setSort(field, nextOrder)
                                            }
                                        )
                                    }
                                }
                            }
                            ViewModeSelectorButton(
                                currentMode = state.viewMode,
                                onSelectMode = { viewModel.setViewMode(it) },
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.isRootDirectory) strings.internalStorage else state.currentDirectory.name,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        TopBarTransferShortcutButton(
                            activeCount = state.activeTransferCount,
                            onClick = onOpenTransfers
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("files_breadcrumbs"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        breadcrumbs.forEachIndexed { index, (path, label) ->
                            val isCurrent = index == breadcrumbs.lastIndex
                            Surface(
                                shape = CircleShape,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = if (isCurrent) null else nexaSurfaceBorder(),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(enabled = !isCurrent) { viewModel.openDirectory(path) }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                            if (!isCurrent) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

        if (!state.hasAllFilesAccess) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = nexaSurfaceBorder(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Device Storage Permission",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Grant All Files Access to browse every folder in Internal Storage, zip files, and inspect hidden dot-files.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        runCatching { context.startActivity(intent) }
                                    } else {
                                        mediaPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.READ_EXTERNAL_STORAGE,
                                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                                            )
                                        )
                                    }
                                },
                                shape = CircleShape
                            ) {
                                Text("Grant Full Access", fontWeight = FontWeight.Bold)
                            }
                            if (!state.hasMediaAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Button(
                                    onClick = {
                                        mediaPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.READ_MEDIA_IMAGES,
                                                Manifest.permission.READ_MEDIA_VIDEO,
                                                Manifest.permission.READ_MEDIA_AUDIO
                                            )
                                        )
                                    },
                                    shape = CircleShape
                                ) {
                                    Text("Media Only", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.isLoading && state.folders.isEmpty() && state.files.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                FilesScreenSkeleton()
            }
        } else if (state.folders.isEmpty() && state.files.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                NexaEmptyState(
                    icon = Icons.Outlined.FolderOpen,
                    title = if (state.hasAllFilesAccess || state.hasMediaAccess) "Empty Folder" else "Storage Access Needed",
                    subtitle = if (state.hasAllFilesAccess || state.hasMediaAccess) {
                        "No readable items in ${state.currentDirectory.name}."
                    } else {
                        "Tap Grant Full Access above to browse your device's internal folders and files."
                    }
                )
            }
        }

        items(state.folders, key = { "dfld_${it.path}" }) { folder ->
            when (state.viewMode) {
                ViewMode.GRID -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { viewModel.openDirectory(folder.path) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = nexaSurfaceBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.02f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Nexa3DFolderIcon(color = NexaPrimaryBlue, size = 88.dp)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                ViewMode.COMPACT -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = nexaSurfaceBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { viewModel.openDirectory(folder.path) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Nexa3DFolderIcon(color = NexaPrimaryBlue, size = 64.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${folder.childCount} items",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                            .clickable { viewModel.openDirectory(folder.path) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Nexa3DFolderIcon(color = NexaPrimaryBlue, size = 68.dp)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = if (state.viewMode == ViewMode.DETAILS) {
                                        "${folder.childCount} items • ${FileUtils.formatDateTime(folder.lastModified)}"
                                    } else {
                                        "${folder.childCount} items"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

            items(state.files, key = { "dfile_${it.path}" }) { item ->
                val isFav = item.path in state.favoritePaths
                val isSelected = item.path in state.selectedPaths
                DeviceFileCardOrRow(
                    item = item,
                    viewMode = state.viewMode,
                    showFileExtensions = state.showFileExtensions,
                    isFavorite = isFav,
                    isSelected = isSelected,
                    selectionMode = inSelectionMode,
                    useRecycleBin = state.useRecycleBin,
                    onClick = {
                        if (inSelectionMode) {
                            viewModel.toggleFileSelection(item.path)
                        } else {
                            viewModel.resolveLocalPathForViewing(item) { playablePath ->
                                if (ApkInstallerHelper.isApkFile(item.name, item.mimeType)) {
                                    viewModel.installDeviceApk(File(playablePath))
                                } else if (item.category == FileCategory.IMAGES) {
                                    onOpenImageViewer(playablePath, item.name, "")
                                } else {
                                    onOpenInAppFileViewer(playablePath, item.name, item.mimeType, "")
                                }
                            }
                        }
                    },
                    onLongClick = { viewModel.toggleFileSelection(item.path) },
                    onToggleFavorite = { viewModel.toggleDeviceFavorite(item.path) },
                    onUploadToCloud = { viewModel.uploadDeviceFileToCloud(item) },
                    onSaveToNexaCloud = { viewModel.saveDeviceFileToNexaCloud(item) },
                    onCompress = { viewModel.compressDeviceFile(item) },
                    onRename = { renameTarget = item },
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

        // Multi-Select Batch Action Bar
        AnimatedVisibility(
            visible = inSelectionMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 100.dp)
        ) {
            val isM3 = tokens.style == AppUiStyle.MATERIAL_3
            val barBg = if (isM3) {
                MaterialTheme.colorScheme.inverseSurface
            } else {
                Color(0xFF141B2B).copy(alpha = 0.94f)
            }
            val barFg = if (isM3) MaterialTheme.colorScheme.inverseOnSurface else Color.White
            val barBorder = if (isM3) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            } else {
                BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            }
            Surface(
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                color = barBg,
                border = barBorder,
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${state.selectedPaths.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = barFg
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Select All",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = barFg.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.selectAllFiles() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = barFg.copy(alpha = 0.72f),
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
                        DeviceBatchPill(appIcon(AppIconSlot.UPLOAD), "Upload", tint = barFg, pillBg = barFg.copy(alpha = 0.14f)) { viewModel.batchUploadSelected() }
                        DeviceBatchPill(appIcon(AppIconSlot.DOWNLOAD), "Save", tint = barFg, pillBg = barFg.copy(alpha = 0.14f)) { viewModel.batchSaveSelectedToNexaCloud() }
                        DeviceBatchPill(Icons.Outlined.Archive, "ZIP", tint = barFg, pillBg = barFg.copy(alpha = 0.14f)) { viewModel.batchCompressSelected() }
                        DeviceBatchPill(appIcon(AppIconSlot.TRASH), "Delete", tint = Color(0xFFFCA5A5), pillBg = Color(0xFFFCA5A5).copy(alpha = 0.16f)) {
                            if (state.confirmBeforeDeleting) confirmBatchDelete = true
                            else viewModel.batchDeleteSelected()
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { item ->
        RenameItemDialog(
            title = "Rename File",
            initialName = item.name,
            onDismiss = { renameTarget = null },
            onRename = { newName ->
                renameTarget = null
                viewModel.renameDeviceFile(item, newName)
            }
        )
    }

    deleteTarget?.let { item ->
        ConfirmDeleteDialog(
            title = if (state.useRecycleBin) "Move to Recycle Bin?" else "Delete file permanently?",
            message = if (state.useRecycleBin) {
                "Move \"${item.name}\" to the Recycle Bin?"
            } else {
                "Permanently delete \"${item.name}\"? This cannot be undone."
            },
            confirmLabel = if (state.useRecycleBin) "Move to Bin" else "Delete",
            onDismiss = { deleteTarget = null },
            onConfirm = { viewModel.deleteDeviceFile(item) }
        )
    }

    if (confirmBatchDelete) {
        ConfirmDeleteDialog(
            title = "Delete ${state.selectedPaths.size} file(s)?",
            message = if (state.useRecycleBin) "Move the selected file(s) to the Recycle Bin?" else "Permanently delete the selected file(s)?",
            confirmLabel = if (state.useRecycleBin) "Move to Bin" else "Delete",
            onDismiss = { confirmBatchDelete = false },
            onConfirm = { viewModel.batchDeleteSelected() }
        )
    }
}

@Composable
private fun DeviceBatchPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    pillBg: Color = Color.White.copy(alpha = 0.12f),
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = pillBg,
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

fun formatDeviceDisplayName(name: String, showExtension: Boolean): String {
    if (showExtension || !name.contains('.')) return name
    return name.substringBeforeLast('.').ifBlank { name }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DeviceFileCardOrRow(
    item: DeviceFileItem,
    viewMode: ViewMode = ViewMode.LIST,
    showFileExtensions: Boolean = true,
    isFavorite: Boolean,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    useRecycleBin: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onUploadToCloud: () -> Unit,
    onSaveToNexaCloud: () -> Unit = {},
    onCompress: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val displayTitle = remember(item.name, showFileExtensions) {
        formatDeviceDisplayName(item.name, showFileExtensions)
    }
    val imageModel = remember(item.path, item.contentUri) {
        if (item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS) {
            File(item.path).takeIf { it.exists() } ?: item.contentUri
        } else null
    }

    when (viewMode) {
        ViewMode.GRID -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .nexaThreeSecondHoldMenu(enabled = !selectionMode) { menuExpanded = true }
                    .combinedClickable(
                        onClick = { if (selectionMode && onLongClick != null) onLongClick() else onClick() },
                        onLongClick = onLongClick
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surface
                        )
                        .then(
                            if (isSelected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                            else Modifier.border(nexaSurfaceBorder(), RoundedCornerShape(18.dp))
                        )
                ) {
                    if (imageModel != null && item.category == FileCategory.IMAGES) {
                        Image(
                            painter = rememberAsyncImagePainter(model = imageModel),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            FileTypeBadge(mimeType = item.mimeType, fileName = item.name, size = 46.dp)
                        }
                    }
                    if (selectionMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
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
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.4f))
                                    .clickable { menuExpanded = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "Options", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                            DeviceItemContextMenu(
                                expanded = menuExpanded,
                                onDismiss = { menuExpanded = false },
                                isFavorite = isFavorite,
                                useRecycleBin = useRecycleBin,
                                onToggleFavorite = onToggleFavorite,
                                onUploadToCloud = onUploadToCloud,
                                onSaveToNexaCloud = onSaveToNexaCloud,
                                onCompress = onCompress,
                                onRename = onRename,
                                onShare = onShare,
                                onDelete = onDelete
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = FileUtils.formatBytes(item.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        ViewMode.COMPACT -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else nexaSurfaceBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .nexaThreeSecondHoldMenu(enabled = !selectionMode) { menuExpanded = true }
                    .combinedClickable(
                        onClick = { if (selectionMode && onLongClick != null) onLongClick() else onClick() },
                        onLongClick = onLongClick
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSelected) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    } else if (imageModel != null && item.category == FileCategory.IMAGES) {
                        Image(
                            painter = rememberAsyncImagePainter(model = imageModel),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        FileTypeBadge(mimeType = item.mimeType, fileName = item.name, size = 30.dp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = FileUtils.formatBytes(item.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!selectionMode) {
                        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "Options", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                            DeviceItemContextMenu(
                                expanded = menuExpanded,
                                onDismiss = { menuExpanded = false },
                                isFavorite = isFavorite,
                                useRecycleBin = useRecycleBin,
                                onToggleFavorite = onToggleFavorite,
                                onUploadToCloud = onUploadToCloud,
                                onSaveToNexaCloud = onSaveToNexaCloud,
                                onCompress = onCompress,
                                onRename = onRename,
                                onShare = onShare,
                                onDelete = onDelete
                            )
                        }
                    }
                }
            }
        }
        ViewMode.DETAILS -> {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else nexaSurfaceBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .nexaThreeSecondHoldMenu(enabled = !selectionMode) { menuExpanded = true }
                    .combinedClickable(
                        onClick = { if (selectionMode && onLongClick != null) onLongClick() else onClick() },
                        onLongClick = onLongClick
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    } else if (imageModel != null && item.category == FileCategory.IMAGES) {
                        Image(
                            painter = rememberAsyncImagePainter(model = imageModel),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        FileTypeBadge(mimeType = item.mimeType, fileName = item.name, size = 58.dp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.category.label} • ${FileUtils.formatBytes(item.sizeBytes)} • ${item.mimeType}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${FileUtils.formatDateTime(item.lastModified)} • ${item.path}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!selectionMode) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "Options")
                            }
                            DeviceItemContextMenu(
                                expanded = menuExpanded,
                                onDismiss = { menuExpanded = false },
                                isFavorite = isFavorite,
                                useRecycleBin = useRecycleBin,
                                onToggleFavorite = onToggleFavorite,
                                onUploadToCloud = onUploadToCloud,
                                onSaveToNexaCloud = onSaveToNexaCloud,
                                onCompress = onCompress,
                                onRename = onRename,
                                onShare = onShare,
                                onDelete = onDelete
                            )
                        }
                    }
                }
            }
        }
        ViewMode.LIST -> {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else nexaSurfaceBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .nexaThreeSecondHoldMenu(enabled = !selectionMode) { menuExpanded = true }
                    .combinedClickable(
                        onClick = { if (selectionMode && onLongClick != null) onLongClick() else onClick() },
                        onLongClick = onLongClick
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    } else if (imageModel != null && item.category == FileCategory.IMAGES) {
                        Image(
                            painter = rememberAsyncImagePainter(model = imageModel),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        FileTypeBadge(mimeType = item.mimeType, fileName = item.name, size = 46.dp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${FileUtils.formatBytes(item.sizeBytes)} • ${FileUtils.formatShortDate(item.lastModified)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!selectionMode) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "Options")
                            }
                            DeviceItemContextMenu(
                                expanded = menuExpanded,
                                onDismiss = { menuExpanded = false },
                                isFavorite = isFavorite,
                                useRecycleBin = useRecycleBin,
                                onToggleFavorite = onToggleFavorite,
                                onUploadToCloud = onUploadToCloud,
                                onSaveToNexaCloud = onSaveToNexaCloud,
                                onCompress = onCompress,
                                onRename = onRename,
                                onShare = onShare,
                                onDelete = onDelete
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceItemContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isFavorite: Boolean,
    useRecycleBin: Boolean,
    onToggleFavorite: () -> Unit,
    onUploadToCloud: () -> Unit,
    onSaveToNexaCloud: () -> Unit,
    onCompress: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Upload to Telegram Cloud") },
            leadingIcon = { Icon(Icons.Outlined.CloudUpload, contentDescription = null) },
            onClick = { onDismiss(); onUploadToCloud() }
        )
        DropdownMenuItem(
            text = { Text("Save to NexaCloud Folder") },
            leadingIcon = { Icon(Icons.Outlined.SaveAlt, contentDescription = null) },
            onClick = { onDismiss(); onSaveToNexaCloud() }
        )
        DropdownMenuItem(
            text = { Text(if (isFavorite) "Remove favorite" else "Favorite") },
            leadingIcon = { Icon(if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline, contentDescription = null) },
            onClick = { onDismiss(); onToggleFavorite() }
        )
        DropdownMenuItem(
            text = { Text("Compress to ZIP") },
            leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
            onClick = { onDismiss(); onCompress() }
        )
        DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
            onClick = { onDismiss(); onRename() }
        )
        DropdownMenuItem(
            text = { Text("Share") },
            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
            onClick = { onDismiss(); onShare() }
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(if (useRecycleBin) "Move to Recycle Bin" else "Delete permanently", color = NexaError) },
            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = NexaError) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}

fun shareDeviceFile(context: android.content.Context, item: DeviceFileItem) {
    runCatching {
        val f = File(item.path)
        val uri = if (f.exists()) {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        } else {
            Uri.parse(item.contentUri ?: item.path)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${item.name}"))
    }
}
